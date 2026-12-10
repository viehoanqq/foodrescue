#!/usr/bin/env bash
set -Eeuo pipefail

readonly DEFAULT_API_DOMAIN="api.hoangnv.id.vn"
readonly APP_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
readonly ENV_FILE="${APP_DIR}/.env"
readonly COMPOSE_ARGS=(--env-file "${ENV_FILE}" --profile services --profile gateway)
INITIAL_ADMIN_PASSWORD=""
INITIAL_OWNER_PASSWORD=""

log() {sudo apt update
sudo apt install -y git
sudo git clone https://github.com/viehoanqq/foodrescue.git /opt/foodrescue
cd /opt/foodrescue
sudo bash scripts/setup-vps.sh
  printf '[foodrescue-vps] %s\n' "$*"
}

fail() {
  printf '[foodrescue-vps] ERROR: %s\n' "$*" >&2
  exit 1
}

prompt_default() {
  local prompt="$1"
  local default="$2"
  local answer
  read -r -p "${prompt} [${default}]: " answer
  printf '%s' "${answer:-$default}"
}

set_env_value() {
  local key="$1"
  local value="$2"

  ENV_KEY="${key}" ENV_VALUE="${value}" python3 - "${ENV_FILE}" <<'PY'
from pathlib import Path
import os
import sys

path = Path(sys.argv[1])
key, value = os.environ["ENV_KEY"], os.environ["ENV_VALUE"]
value = "'" + value.replace("'", "\\'") + "'"
lines = path.read_text().splitlines()
updated = False
result = []

for line in lines:
    if line.partition("=")[0] == key:
        if not updated:
            result.append(f"{key}={value}")
            updated = True
    else:
        result.append(line)

if not updated:
    result.append(f"{key}={value}")

path.write_text("\n".join(result) + "\n")
PY
}

install_docker() {
  if docker compose version >/dev/null 2>&1; then
    log "Docker Compose plugin already installed."
  else
    log "Installing Docker Engine and Compose plugin from Docker's Ubuntu repository."
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
      -o /etc/apt/keyrings/docker.asc
    chmod a+r /etc/apt/keyrings/docker.asc

    . /etc/os-release
    local codename="${UBUNTU_CODENAME:-${VERSION_CODENAME:-}}"
    [[ -n "${codename}" ]] || fail "Could not determine Ubuntu release codename."

    printf 'deb [arch=%s signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu %s stable\n' \
      "$(dpkg --print-architecture)" "${codename}" \
      > /etc/apt/sources.list.d/docker.list

    apt-get update
    apt-get install -y docker-ce docker-ce-cli containerd.io \
      docker-buildx-plugin docker-compose-plugin
  fi

  systemctl enable --now docker
  docker compose version >/dev/null
}

create_environment() {
  local frontend_url admin_email owner_email google_client_id
  local configure_vnpay vnpay_tmn_code vnpay_hash_secret
  local vnpay_payment_url vnpay_query_url vnpay_query_ip
  local configure_smtp smtp_host smtp_port smtp_username smtp_password
  local gemini_api_key

  if [[ -f "${ENV_FILE}" ]]; then
    log "Keeping existing .env; it will not be overwritten."
    return
  fi

  if docker volume ls --format '{{.Name}}' 2>/dev/null \
    | grep -q '^foodrescue-microservices_'; then
    fail "Compose data volumes exist but .env is missing. Restore the original .env instead of generating new database credentials."
  fi

  cp "${APP_DIR}/.env.example" "${ENV_FILE}"
  chmod 600 "${ENV_FILE}"

  read -r -p "Frontend origin (e.g. https://your-app.vercel.app): " frontend_url
  [[ "${frontend_url}" == https://* ]] \
    || fail "Enter the HTTPS origin of the deployed frontend."
  frontend_url="${frontend_url%/}"

  admin_email="$(prompt_default "Initial admin email" "admin@hoangnv.id.vn")"
  owner_email="$(prompt_default "Initial store-owner email" "owner@hoangnv.id.vn")"
  read -r -p "Google OAuth Client ID (leave blank to disable Google sign-in): " google_client_id

  read -r -p "Configure VNPay credentials now? [y/N]: " configure_vnpay
  if [[ "${configure_vnpay}" =~ ^[Yy]$ ]]; then
    read -r -p "VNPay merchant code: " vnpay_tmn_code
    read -r -s -p "VNPay hash secret: " vnpay_hash_secret
    printf '\n'
    [[ -n "${vnpay_tmn_code}" && -n "${vnpay_hash_secret}" ]] \
      || fail "Both VNPay merchant code and hash secret are required when enabling VNPay."
    vnpay_payment_url="$(prompt_default "VNPay payment URL" "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html")"
    vnpay_query_url="$(prompt_default "VNPay QueryDR URL" "https://sandbox.vnpayment.vn/merchant_webapi/api/transaction")"
    read -r -p "VNPay QueryDR source IP (leave blank if not configured): " vnpay_query_ip
  else
    vnpay_tmn_code=""
    vnpay_hash_secret=""
    vnpay_payment_url="https://sandbox.vnpayment.vn/paymentv2/vpcpay.html"
    vnpay_query_url="https://sandbox.vnpayment.vn/merchant_webapi/api/transaction"
    vnpay_query_ip=""
  fi

  read -r -p "Configure SMTP for email OTP now? [y/N]: " configure_smtp
  if [[ "${configure_smtp}" =~ ^[Yy]$ ]]; then
    read -r -p "SMTP host: " smtp_host
    [[ -n "${smtp_host}" ]] || fail "SMTP host cannot be empty when configuring SMTP."
    smtp_port="$(prompt_default "SMTP port" "465")"
    read -r -p "SMTP username: " smtp_username
    read -r -s -p "SMTP password: " smtp_password
    printf '\n'
    [[ -n "${smtp_username}" && -n "${smtp_password}" ]] \
      || fail "SMTP username and password are required when enabling SMTP."
  else
    smtp_host="localhost"
    smtp_port="465"
    smtp_username=""
    smtp_password=""
  fi

  read -r -s -p "Gemini API key (leave blank to disable AI chat): " gemini_api_key
  printf '\n'

  INITIAL_ADMIN_PASSWORD="$(openssl rand -hex 16)"
  INITIAL_OWNER_PASSWORD="$(openssl rand -hex 16)"

  local key
  for key in \
    MYSQL_ROOT_PASSWORD POSTGRES_PASSWORD IDENTITY_DB_PASSWORD \
    STORE_DB_PASSWORD CATALOG_DB_PASSWORD ORDER_DB_PASSWORD \
    FINANCE_DB_PASSWORD RABBITMQ_PASSWORD MONGO_ROOT_PASSWORD \
    JWT_SECRET INTERNAL_API_KEY FINANCE_STORE_API_KEY OTP_SECRET; do
    set_env_value "${key}" "$(openssl rand -hex 32)"
  done

  set_env_value DEV_AUTH_ENABLED false
  set_env_value FRONTEND_URL "${frontend_url}"
  set_env_value VNPAY_RETURN_URL "${frontend_url}/payment/result"
  set_env_value VNPAY_TMN_CODE "${vnpay_tmn_code}"
  set_env_value VNPAY_HASH_SECRET "${vnpay_hash_secret}"
  set_env_value VNPAY_PAYMENT_URL "${vnpay_payment_url}"
  set_env_value VNPAY_QUERY_URL "${vnpay_query_url}"
  set_env_value VNPAY_QUERY_IP "${vnpay_query_ip}"
  set_env_value VNPAY_RETURN_CONFIRMS_PAYMENT false
  set_env_value PAYMENT_SIMULATION_ENABLED false
  set_env_value PAYMENT_RECONCILIATION_ENABLED false
  set_env_value SMTP_HOST "${smtp_host}"
  set_env_value SMTP_PORT "${smtp_port}"
  set_env_value SMTP_USERNAME "${smtp_username}"
  set_env_value SMTP_PASSWORD "${smtp_password}"
  set_env_value GEMINI_API_KEY "${gemini_api_key}"
  set_env_value GEMINI_MODEL "gemini-3.5-flash-lite"
  set_env_value GEMINI_FALLBACK_MODEL "gemini-3.1-flash-lite,gemini-flash-lite-latest"
  set_env_value SEED_ACCOUNTS_ENABLED true
  set_env_value SEED_ADMIN_EMAIL "${admin_email}"
  set_env_value SEED_ADMIN_PASSWORD "${INITIAL_ADMIN_PASSWORD}"
  set_env_value SEED_OWNER_EMAIL "${owner_email}"
  set_env_value SEED_OWNER_PASSWORD "${INITIAL_OWNER_PASSWORD}"
  set_env_value GOOGLE_CLIENT_ID "${google_client_id}"

  log "Created .env with generated secrets; payment simulation and return-based payment confirmation are disabled."
}

validate_environment() {
  [[ -f "${ENV_FILE}" ]] || fail ".env was not created."
  chmod 600 "${ENV_FILE}"

  grep -Fxq 'PAYMENT_SIMULATION_ENABLED=false' "${ENV_FILE}" \
    || fail "Set PAYMENT_SIMULATION_ENABLED=false in .env before production deployment."
  grep -Fxq 'VNPAY_RETURN_CONFIRMS_PAYMENT=false' "${ENV_FILE}" \
    || fail "Set VNPAY_RETURN_CONFIRMS_PAYMENT=false in .env before production deployment."

  if grep -Eq \
    '^(MYSQL_ROOT_PASSWORD|POSTGRES_PASSWORD|IDENTITY_DB_PASSWORD|STORE_DB_PASSWORD|CATALOG_DB_PASSWORD|ORDER_DB_PASSWORD|FINANCE_DB_PASSWORD|RABBITMQ_PASSWORD)=local_.*change_me$|^JWT_SECRET=3qCTqWep|^INTERNAL_API_KEY=z9AphlDP|^FINANCE_STORE_API_KEY=replace_with_distinct|^SEED_(ADMIN|OWNER)_PASSWORD=12345678$|^GOOGLE_CLIENT_ID=nhap gg o day$' \
    "${ENV_FILE}"; then
    fail ".env still contains sample credentials. Replace them before deployment."
  fi
}

install_caddy() {
  local api_domain="$1"
  local caddyfile="/etc/caddy/Caddyfile"

  if ! command -v caddy >/dev/null 2>&1; then
    log "Installing Caddy."
    apt-get install -y debian-keyring debian-archive-keyring apt-transport-https
    install -m 0755 -d /usr/share/keyrings
    curl -fsSL https://dl.cloudsmith.io/public/caddy/stable/gpg.key \
      | gpg --dearmor --yes -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
    curl -fsSL https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt \
      -o /etc/apt/sources.list.d/caddy-stable.list
    apt-get update
    apt-get install -y caddy
  fi

  if grep -Fq "${api_domain}" "${caddyfile}" 2>/dev/null; then
    if ! grep -Fq "reverse_proxy 127.0.0.1:8080" "${caddyfile}"; then
      fail "Caddyfile already mentions ${api_domain}; inspect it and configure the upstream manually."
    fi
    log "Caddy already has a site for ${api_domain}."
  else
    cat >> "${caddyfile}" <<EOF

${api_domain} {
    reverse_proxy 127.0.0.1:8080
}
EOF
  fi

  caddy validate --config "${caddyfile}" --adapter caddyfile
  systemctl enable --now caddy
  systemctl reload caddy

  if command -v ufw >/dev/null 2>&1 && ufw status | grep -q 'Status: active'; then
    ufw allow 80/tcp
    ufw allow 443/tcp
  fi
}

[[ "${EUID}" -eq 0 ]] || fail "Run with sudo: sudo bash scripts/setup-vps.sh"
[[ -f "${APP_DIR}/docker-compose.yml" ]] || fail "Run this script from a cloned FoodRescue repository."
[[ -f /etc/os-release ]] || fail "This script requires Ubuntu."
. /etc/os-release
[[ "${ID:-}" == ubuntu ]] || fail "This script supports Ubuntu only."

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y ca-certificates curl gnupg git openssl python3

install_docker
create_environment
validate_environment

cd "${APP_DIR}"
log "Building and starting FoodRescue services."
docker compose "${COMPOSE_ARGS[@]}" up -d --build

log "Waiting for the API Gateway health check."
healthy=false
for _ in $(seq 1 60); do
  if curl --silent --show-error --fail \
    http://127.0.0.1:8080/api/health >/dev/null 2>&1; then
    healthy=true
    break
  fi
  sleep 5
done

if [[ "${healthy}" != true ]]; then
  docker compose "${COMPOSE_ARGS[@]}" ps
  fail "Health check did not pass. Inspect logs with: docker compose --env-file .env --profile services --profile gateway logs"
fi

log "API Gateway health check passed at http://127.0.0.1:8080/api/health"

if [[ -t 0 ]]; then
  read -r -p "Configure Caddy HTTPS reverse proxy now? [Y/n]: " configure_caddy
  if [[ ! "${configure_caddy}" =~ ^[Nn]$ ]]; then
    api_domain="$(prompt_default "API domain" "${DEFAULT_API_DOMAIN}")"
    [[ "${api_domain}" =~ ^[A-Za-z0-9.-]+$ ]] \
      || fail "Invalid API domain: ${api_domain}"
    install_caddy "${api_domain}"
    log "Public API URL: https://${api_domain}/api"
    log "Set Vercel VITE_API_URL=https://${api_domain}/api, then redeploy."
    log "For Cloudflare, use Full (strict); ensure DNS points here and ports 80/443 reach this VPS."
  else
    log "Skipped Caddy. The gateway is bound to localhost port 8080."
  fi
fi

if [[ -n "${INITIAL_ADMIN_PASSWORD}" ]]; then
  printf '\nInitial admin: %s\n' "$(grep '^SEED_ADMIN_EMAIL=' "${ENV_FILE}" | cut -d= -f2-)"
  printf 'Initial admin password: %s\n' "${INITIAL_ADMIN_PASSWORD}"
  printf 'Initial owner: %s\n' "$(grep '^SEED_OWNER_EMAIL=' "${ENV_FILE}" | cut -d= -f2-)"
  printf 'Initial owner password: %s\n' "${INITIAL_OWNER_PASSWORD}"
  log "Save these credentials securely. After confirming the accounts work, set SEED_ACCOUNTS_ENABLED=false in .env."
fi

log "Done. Database volumes were left intact; never use 'docker compose down -v' for routine deployments."
