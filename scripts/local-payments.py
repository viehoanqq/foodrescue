#!/usr/bin/env python3
"""Run the local stack with the account's fixed ngrok dev domain."""
import argparse
import json
import os
from pathlib import Path
import shutil
import signal
import socket
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parent.parent
RUNTIME = ROOT / 'scripts' / '.runtime' / 'payments'
STATE = RUNTIME / 'state.json'
COMPOSE = ['docker', 'compose', '--env-file', str(ROOT / '.env'),
           '--profile', 'services', '--profile', 'gateway']
PORT = 5174


def read_state():
  try:
    return json.loads(STATE.read_text())
  except (OSError, ValueError):
    return {}


def managed_process(pid):
  if not isinstance(pid, int) or pid <= 1:
    return False
  result = subprocess.run(['ps', '-p', str(pid), '-o', 'command='],
                          capture_output=True, text=True)
  return result.returncode == 0 and str(Path(__file__).resolve()) + ' serve' in result.stdout


def write_state(**values):
  tmp = STATE.with_suffix('.tmp')
  tmp.write_text(json.dumps({'pid': os.getpid(), **values}, ensure_ascii=False))
  tmp.replace(STATE)


def json_get(url):
  with urllib.request.urlopen(url, timeout=5) as response:
    return json.load(response)


def port_busy(port):
  with socket.socket() as connection:
    return connection.connect_ex(('127.0.0.1', port)) == 0


def update_return_url(url):
  path = ROOT / '.env'
  lines = path.read_text().splitlines()
  key = 'VNPAY_RETURN_URL'
  value = url + '/payment/result'
  found = False
  for index, line in enumerate(lines):
    if '=' in line and line.split('=', 1)[0].strip() == key:
      lines[index] = key + '=' + value
      found = True
  if not found:
    lines.append(key + '=' + value)
  path.write_text('\n'.join(lines) + '\n')


def serve():
  children = []
  stop = threading.Event()
  signal.signal(signal.SIGTERM, lambda *_: stop.set())
  signal.signal(signal.SIGINT, lambda *_: stop.set())

  def wait_for(check, seconds, message):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
      if stop.is_set():
        raise RuntimeError('Đã dừng.')
      if any(child.poll() is not None for child in children):
        ngrok_log = RUNTIME / 'ngrok.log'
        if ngrok_log.exists() and 'ERR_NGROK_107' in ngrok_log.read_text():
          raise RuntimeError('Ngrok từ chối Authtoken (ERR_NGROK_107). '
                             'Copy token hiện tại từ https://dashboard.ngrok.com/get-started/your-authtoken '
                             'rồi chạy ngrok config add-authtoken TOKEN_CUA_BAN.')
        raise RuntimeError('Frontend hoặc ngrok đã thoát; xem log trong ' + str(RUNTIME))
      try:
        result = check()
        if result:
          return result
      except (OSError, ValueError, urllib.error.URLError):
        pass
      stop.wait(1)
    raise RuntimeError(message)

  def spawn(args, log_name, **kwargs):
    with (RUNTIME / log_name).open('w') as output:
      child = subprocess.Popen(args, stdout=output, stderr=subprocess.STDOUT, **kwargs)
    children.append(child)
    return child

  try:
    write_state(phase='starting')
    for port in (PORT, 4040):
      if port_busy(port):
        raise RuntimeError(f'Cổng {port} đang được dùng. Dừng tiến trình dùng cổng này rồi chạy lại.')
    spawn(['ngrok', 'http', str(PORT), '--log=stdout', '--log-format=json'], 'ngrok.log', cwd=ROOT)

    def tunnel_url():
      tunnels = json_get('http://127.0.0.1:4040/api/tunnels').get('tunnels', [])
      return next((item['public_url'].rstrip('/') for item in tunnels
                   if item.get('proto') == 'https'), None)

    url = wait_for(tunnel_url, 45, 'Ngrok chưa cấp URL. Kiểm tra tài khoản/token và ngrok.log.')
    write_state(phase='starting', url=url)
    update_return_url(url)
    # Do not load .env into frontend's environment: it contains backend secrets.
    env = os.environ.copy()
    env['__VITE_ADDITIONAL_SERVER_ALLOWED_HOSTS'] = urllib.parse.urlsplit(url).hostname
    env['FOODRESCUE_API_GATEWAY'] = 'http://localhost:8080'
    if not (ROOT / 'frontend' / 'node_modules').exists():
      subprocess.run(['npm', 'ci'], cwd=ROOT / 'frontend', check=True)
    spawn(['node', 'node_modules/vite/bin/vite.js', '--host', '127.0.0.1',
           '--port', str(PORT), '--strictPort'], 'frontend.log', cwd=ROOT / 'frontend', env=env)
    # Compose starts databases and backend in dependency order. Existing volumes are preserved.
    subprocess.run(COMPOSE + ['up', '-d', '--build'], cwd=ROOT, check=True)
    wait_for(lambda: json_get('http://127.0.0.1:8080/api/health').get('status') == 'UP',
             180, 'Backend chưa sẵn sàng; kiểm tra docker compose logs.')
    result = wait_for(lambda: json_get(url + '/api/payments/vnpay/ipn'), 45,
                      'Không truy cập được IPN qua ngrok; kiểm tra frontend.log và ngrok.log.')
    if result.get('RspCode') != '97':
      raise RuntimeError('IPN chưa phản hồi như dự kiến. Kiểm tra cấu hình VNPay của Finance.')
    write_state(phase='running', url=url)
    print('Website: ' + url, flush=True)
    print('IPN URL: ' + url + '/api/payments/vnpay/ipn', flush=True)
    while not stop.wait(2):
      if any(child.poll() is not None for child in children):
        raise RuntimeError('Frontend hoặc ngrok đã dừng; xem log.')
  except Exception as error:
    write_state(phase='error', message=str(error))
    print(str(error), file=sys.stderr, flush=True)
  finally:
    for child in reversed(children):
      if child.poll() is None:
        child.terminate()
        try:
          child.wait(timeout=10)
        except subprocess.TimeoutExpired:
          child.kill()
          child.wait()
    current = read_state()
    if current.get('phase') != 'error':
      write_state(phase='stopped', url=current.get('url'))


def main():
  parser = argparse.ArgumentParser(description=__doc__)
  parser.add_argument('action', choices=['start', 'stop', 'status', 'serve'])
  args = parser.parse_args()
  RUNTIME.mkdir(parents=True, exist_ok=True, mode=0o700)
  state = read_state()
  running = managed_process(state.get('pid'))
  if args.action == 'serve':
    serve()
  elif args.action == 'status':
    print(json.dumps({**state, 'processRunning': running}, ensure_ascii=False, indent=2))
  elif args.action == 'stop':
    if running:
      os.kill(state['pid'], signal.SIGTERM)
      for _ in range(15):
        if not managed_process(state['pid']):
          break
        time.sleep(1)
    subprocess.run(COMPOSE + ['stop'], cwd=ROOT, check=True)
    print('Đã dừng frontend, ngrok và Docker của dự án. Dữ liệu được giữ lại.')
  else:
    if running:
      print('Đã chạy. Website: ' + state.get('url', 'đang khởi động'))
      return
    for tool in ('docker', 'ngrok', 'node', 'npm'):
      if not shutil.which(tool):
        raise SystemExit('Thiếu công cụ: ' + tool)
    if not (ROOT / '.env').exists():
      raise SystemExit('Cần tạo .env từ .env.example trước.')
    checked = subprocess.run(['ngrok', 'config', 'check'], capture_output=True)
    if checked.returncode:
      raise SystemExit('Chưa kết nối ngrok. Chạy: ngrok config add-authtoken TOKEN_CUA_BAN')
    subprocess.run(['docker', 'info'], stdout=subprocess.DEVNULL,
                   stderr=subprocess.DEVNULL, check=True)
    with (RUNTIME / 'launcher.log').open('w') as output:
      child = subprocess.Popen([sys.executable, str(Path(__file__).resolve()), 'serve'],
                               cwd=ROOT, stdout=output, stderr=subprocess.STDOUT,
                               start_new_session=True)
    # Surface early authentication failures before reporting background startup.
    for _ in range(100):
      state = read_state()
      if state.get('pid') == child.pid:
        if state.get('phase') == 'error':
          raise SystemExit(state.get('message', 'Khởi động thất bại; xem launcher.log.'))
        if state.get('url'):
          print('Ngrok đã kết nối: ' + state['url'])
          break
      if child.poll() is not None:
        raise SystemExit('Khởi động thất bại; xem ' + str(RUNTIME / 'launcher.log'))
      time.sleep(0.1)
    print('Đang khởi động trong nền. Xem trạng thái: python3 scripts/local-payments.py status')
    print('Log: ' + str(RUNTIME / 'launcher.log'))


if __name__ == '__main__':
  main()
