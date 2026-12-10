import { useCallback, useEffect, useRef, useState } from 'react';
import { Alert, Button, Form, Image, Input, InputNumber, Modal, Pagination, Select, Space, Table, Tag, message } from 'antd';
import { CopyOutlined, HistoryOutlined, PlusOutlined } from '@ant-design/icons';
import { useAuth } from '../../auth/AuthProvider';
import { catalogApi } from '../../services/catalogApi';
import CatalogImageUpload from '../../components/CatalogImageUpload';
import { resolveImageUrl } from '../../utils/imageUrl';

const states = { AVAILABLE: 'Đang bán', SOLD_OUT: 'Hết hàng', CANCELLED: 'Đã hủy', EXPIRED: 'Hết hạn' };
const localInput = (value) => value ? value.slice(0, 16) : '';
const localDateTime = (value) => value && value.length === 16 ? `${value}:00` : value;
const formatPickupDateTime = (value) => {
  if (!value) return 'Chưa có';
  const [date, time = ''] = value.replace('T', ' ').split(' ');
  const [year, month, day] = date.split('-');
  return year && month && day ? `${day}/${month}/${year} ${time.slice(0, 5)}` : value;
};
const vietnamDateTime = (date, withSeconds = false) => {
  const parts = Object.fromEntries(new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Ho_Chi_Minh',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    ...(withSeconds ? { second: '2-digit' } : {}),
    hourCycle: 'h23',
  }).formatToParts(date).map(({ type, value }) => [type, value]));
  return `${parts.year}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}${withSeconds ? `:${parts.second}` : ''}`;
};
const defaultPickupWindow = () => ({
  pickupStart: vietnamDateTime(new Date(Date.now() + 60 * 60 * 1000)),
  pickupEnd: vietnamDateTime(new Date(Date.now() + 3 * 60 * 60 * 1000)),
});

export default function StoreCatalogPage() {
  const { user } = useAuth();
  const owner = user?.role === 'STORE_OWNER';
  const [categories, setCategories] = useState([]);
  const [rows, setRows] = useState([]);
  const [batchStatus, setBatchStatus] = useState('ALL');
  const [batchSearchInput, setBatchSearchInput] = useState('');
  const [batchKeyword, setBatchKeyword] = useState('');
  const [batchPage, setBatchPage] = useState(0);
  const [batchTotal, setBatchTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState(null);
  const [pickupWindowBatch, setPickupWindowBatch] = useState(null);
  const [cloneSource, setCloneSource] = useState(null);
  const [editorOpen, setEditorOpen] = useState(false);
  const [stockBatch, setStockBatch] = useState(null);
  const [cancelBatch, setCancelBatch] = useState(null);
  const [ledgerBatch, setLedgerBatch] = useState(null);
  const [ledger, setLedger] = useState({ content: [], totalElements: 0 });
  const [ledgerPage, setLedgerPage] = useState(0);
  const [busy, setBusy] = useState(false);
  const [form] = Form.useForm();
  const [stockForm] = Form.useForm();
  const [cancelForm] = Form.useForm();
  const loadSequence = useRef(0);

  const load = useCallback(async () => {
    const sequence = ++loadSequence.current;
    setLoading(true);
    setError('');
    try {
      const [categoryRows, batchPageResult] = await Promise.all([
        catalogApi.storeCategories(),
        catalogApi.storeBatches({
          page: batchPage,
          size: 20,
          status: batchStatus === 'ALL' ? undefined : batchStatus,
          keyword: batchKeyword || undefined,
        }),
      ]);
      if (sequence === loadSequence.current) {
        setCategories(categoryRows.filter((category) => category.active));
        setRows(batchPageResult.content || []);
        setBatchTotal(batchPageResult.totalElements || 0);
      }
    } catch (failure) {
      if (sequence === loadSequence.current) setError(failure.message || 'Không tải được túi và danh mục');
    } finally {
      if (sequence === loadSequence.current) setLoading(false);
    }
  }, [batchKeyword, batchPage, batchStatus]);

  useEffect(() => { load(); }, [load]);
  useEffect(() => {
    const timeout = setTimeout(() => {
      const nextKeyword = batchSearchInput.trim();
      if (nextKeyword !== batchKeyword) {
        setBatchKeyword(nextKeyword);
        setBatchPage(0);
      }
    }, 250);
    return () => clearTimeout(timeout);
  }, [batchSearchInput, batchKeyword]);

  function showEditor(batch = null) {
    setEditing(batch);
    setCloneSource(null);
    form.setFieldsValue(batch ? { ...batch, pickupStart: localInput(batch.pickupStart), pickupEnd: localInput(batch.pickupEnd) } : {
      categoryId: categories[0]?.id, title: '', description: '', imageUrl: '',
      originalPrice: 80000, rescuePrice: 40000, quantity: 1, ...defaultPickupWindow(),
    });
    setEditorOpen(true);
  }

  function showClone(batch) {
    setEditing(null);
    setCloneSource(batch);
    form.setFieldsValue({
      categoryId: batch.categoryId,
      title: batch.title,
      description: batch.description,
      imageUrl: batch.imageUrl,
      originalPrice: batch.originalPrice,
      rescuePrice: batch.rescuePrice,
      quantity: batch.quantity,
      ...defaultPickupWindow(),
    });
    setEditorOpen(true);
  }

  async function save(values) {
    setBusy(true);
    try {
      const pickupStartChanged = !editing || values.pickupStart !== localInput(editing.pickupStart);
      const pickupEndChanged = !editing || values.pickupEnd !== localInput(editing.pickupEnd);
      const pickupStart = pickupStartChanged ? localDateTime(values.pickupStart) : editing.pickupStart;
      const pickupEnd = pickupEndChanged ? localDateTime(values.pickupEnd) : editing.pickupEnd;
      const pickupWindowChanged = pickupStartChanged || pickupEndChanged;
      const now = vietnamDateTime(new Date(), true);
      if (pickupEnd <= pickupStart || pickupEnd <= now || (pickupWindowChanged && pickupStart <= now)) {
        message.error('Khung giờ nhận không hợp lệ. Giờ bắt đầu cần ở tương lai và giờ kết thúc phải sau giờ bắt đầu.');
        return;
      }
      const request = { ...values, title: values.title.trim(), description: values.description?.trim() || null,
        imageUrl: values.imageUrl?.trim() || null, pickupStart, pickupEnd,
        quantity: editing ? editing.quantity : values.quantity };
      if (editing) await catalogApi.updateBatch(editing.id, request);
      else if (cloneSource) await catalogApi.cloneBatch(cloneSource.id, {
        quantity: values.quantity, pickupStart, pickupEnd,
      });
      else await catalogApi.createBatch(request);
      setEditorOpen(false);
      setCloneSource(null);
      await load();
      message.success(editing ? 'Đã cập nhật túi' : cloneSource
        ? 'Đã mở đợt mới và ghi sổ kho' : 'Đã tạo túi và ghi sổ kho');
    } catch (failure) { message.error(failure.message || 'Không lưu được túi'); }
    finally { setBusy(false); }
  }

  async function adjust(values) {
    setBusy(true);
    try {
      await catalogApi.adjustStock(stockBatch.id, values);
      setStockBatch(null);
      stockForm.resetFields();
      await load();
      message.success('Đã cập nhật tồn và ghi sổ kho');
    } catch (failure) { message.error(failure.message || 'Không điều chỉnh được tồn'); }
    finally { setBusy(false); }
  }

  async function softDelete(values) {
    setBusy(true);
    try {
      await catalogApi.softDeleteBatch(cancelBatch.id, values.reason.trim());
      setCancelBatch(null);
      cancelForm.resetFields();
      await load();
      message.success('Đã xóa mềm túi và ghi sổ kho');
    } catch (failure) { message.error(failure.message || 'Không xóa mềm được túi'); }
    finally { setBusy(false); }
  }

  async function showLedger(batch, page = 0) {
    setLedgerBatch(batch);
    setLedgerPage(page);
    try {
      setLedger(await catalogApi.stockMovements(batch.id, { page, size: 20 }));
    } catch (failure) {
      setLedgerBatch(null);
      message.error(failure.message || 'Không tải được sổ kho');
    }
  }

  const columns = [
    { title: 'Ảnh', dataIndex: 'imageUrl', render: (value) => value
      ? <Image src={resolveImageUrl(value)} alt="" width={56} height={42} style={{ objectFit: 'cover' }} />
      : '—' },
    { title: 'Túi', dataIndex: 'title' },
    { title: 'Danh mục', render: (_, row) => categories.find((category) => category.id === row.categoryId)?.name || 'Đã ẩn' },
    { title: 'Giá gốc / giá cứu', render: (_, row) => `${Number(row.originalPrice).toLocaleString('vi-VN')} / ${Number(row.rescuePrice).toLocaleString('vi-VN')} đ` },
    { title: 'Tồn', render: (_, row) => `${row.remainingQuantity} / ${row.quantity}` },
    { title: 'Giờ nhận', render: (_, row) => <Space size={4}>
      <span>{row.pickupStart?.replace('T', ' ').slice(0, 16)} – {row.pickupEnd?.replace('T', ' ').slice(11, 16)}</span>
      <Button type="link" style={{ padding: 0, color: '#d66d2c', fontWeight: 600 }}
        onClick={() => setPickupWindowBatch(row)}>Xem</Button>
    </Space> },
    { title: 'Trạng thái', dataIndex: 'status', render: (value, row) => row.deleted
      ? <Tag>Đã xóa mềm</Tag>
      : <Tag color={value === 'AVAILABLE' ? 'green' : value === 'CANCELLED' ? 'red' : 'default'}>{states[value] || value}</Tag> },
    { title: 'Thao tác', render: (_, row) => <Space wrap>
      <Button icon={<HistoryOutlined />} onClick={() => showLedger(row)}>Sổ kho</Button>
      {!row.deleted && ['AVAILABLE', 'SOLD_OUT'].includes(row.status)
        && <Button onClick={() => { stockForm.resetFields(); setStockBatch(row); }}>Chỉnh tồn</Button>}
      {owner && row.status === 'AVAILABLE' && <Button onClick={() => showEditor(row)}>Sửa</Button>}
      {owner && <Button icon={<CopyOutlined />} onClick={() => showClone(row)}>Mở đợt mới</Button>}
      {owner && !row.deleted && ['AVAILABLE', 'SOLD_OUT'].includes(row.status) && <Button danger onClick={() => Modal.confirm({
        title: `Xóa mềm túi "${row.title}"?`,
        content: 'Túi sẽ được ẩn khỏi danh sách bán. Tồn còn lại được ghi vào sổ kho; thông tin túi và lịch sử vẫn được giữ.',
        okText: 'Xóa mềm', cancelText: 'Giữ lại', okButtonProps: { danger: true },
        onOk: () => { setCancelBatch(row); cancelForm.resetFields(); },
      })}>Xóa mềm</Button>}
    </Space> },
  ];

  return <main className="admin-content-page" style={{ maxWidth: 1280, margin: '0 auto', padding: 24 }}>
    <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }}>
      <div><h1>Túi giải cứu của cửa hàng</h1></div>
      {owner && <Button type="primary" icon={<PlusOutlined />} disabled={!categories.length} onClick={() => showEditor()}>Tạo túi</Button>}
    </Space>
    {error && <Alert type="error" showIcon message={error} style={{ marginBottom: 16 }} />}
    <Space wrap style={{ marginBottom: 16 }}>
      <Input.Search allowClear placeholder="Tìm tên túi" value={batchSearchInput}
        onChange={(event) => setBatchSearchInput(event.target.value)}
        onSearch={(value) => { setBatchSearchInput(value); setBatchKeyword(value.trim()); setBatchPage(0); }} />
      <Select aria-label="Lọc trạng thái túi" value={batchStatus}
        onChange={(value) => { setBatchStatus(value); setBatchPage(0); }}
        options={[
          { value: 'ALL', label: 'Tất cả trạng thái' },
          ...Object.entries(states).map(([value, label]) => ({ value, label })),
        ]} />
    </Space>
    <Table rowKey="id" loading={loading} dataSource={rows} columns={columns} pagination={false} scroll={{ x: 1000 }} />
    <Pagination current={batchPage + 1} pageSize={20} total={batchTotal} showSizeChanger={false}
      onChange={(current) => setBatchPage(current - 1)} style={{ marginTop: 16, textAlign: 'right' }} />

    <Modal title={`Khung giờ nhận · ${pickupWindowBatch?.title || ''}`}
      open={Boolean(pickupWindowBatch)} onCancel={() => setPickupWindowBatch(null)}
      footer={<Button onClick={() => setPickupWindowBatch(null)}>Đóng</Button>}>
      <p><strong>Thời gian nhận:</strong></p>
      <p>{formatPickupDateTime(pickupWindowBatch?.pickupStart)} – {formatPickupDateTime(pickupWindowBatch?.pickupEnd)}</p>
    </Modal>

    <Modal title={editing ? 'Sửa túi' : cloneSource ? 'Mở đợt mới' : 'Tạo túi'}
      open={editorOpen} onCancel={() => { setEditorOpen(false); setCloneSource(null); }}
      onOk={() => form.submit()} confirmLoading={busy} destroyOnClose>
      <Form form={form} layout="vertical" onFinish={save}>
        <Form.Item name="categoryId" label="Danh mục" rules={[{ required: true }]}>
          <Select disabled={Boolean(cloneSource)}
            options={categories.map((category) => ({ value: category.id, label: category.name }))} />
        </Form.Item>
        <Form.Item name="title" label="Tên túi" rules={[{ required: true, whitespace: true }, { max: 150 }]}>
          <Input maxLength={150} disabled={Boolean(cloneSource)} />
        </Form.Item>
        <Form.Item name="description" label="Mô tả"><Input.TextArea rows={3} maxLength={2000} disabled={Boolean(cloneSource)} /></Form.Item>
        <Form.Item name="imageUrl" label="Ảnh">
          <CatalogImageUpload disabled={Boolean(cloneSource)} />
        </Form.Item>
        <Form.Item name="originalPrice" label="Giá gốc" rules={[{ required: true }]}>
          <InputNumber min={1} precision={0} disabled={Boolean(cloneSource)} style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="rescuePrice" label="Giá giải cứu (tối đa 60% giá gốc)" dependencies={['originalPrice']}
          rules={[
            { required: true },
            ({ getFieldValue }) => ({
              validator(_, value) {
                const originalPrice = getFieldValue('originalPrice');
                if (value == null || originalPrice == null || value <= originalPrice * 0.6) return Promise.resolve();
                return Promise.reject(new Error('Giá giải cứu không được vượt quá 60% giá gốc'));
              },
            }),
          ]}>
          <InputNumber min={1} precision={0} disabled={Boolean(cloneSource)} style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="quantity" label={cloneSource ? 'Số lượng đợt mới' : 'Số lượng ban đầu'}
          rules={[{ required: true }]} extra={editing ? 'Tồn kho chỉ đổi qua nút Chỉnh tồn.' : null}>
          <InputNumber min={1} max={100000} precision={0} disabled={Boolean(editing)} style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="pickupStart" label="Bắt đầu nhận (giờ Việt Nam)" rules={[{ required: true }]}>
          <Input type="datetime-local" />
        </Form.Item>
        <Form.Item name="pickupEnd" label="Kết thúc nhận (giờ Việt Nam)" rules={[{ required: true }]}>
          <Input type="datetime-local" />
        </Form.Item>
      </Form>
    </Modal>

    <Modal title={`Điều chỉnh tồn · ${stockBatch?.title || ''}`} open={Boolean(stockBatch)} onCancel={() => setStockBatch(null)}
      onOk={() => stockForm.submit()} confirmLoading={busy} destroyOnClose>
      <Form form={stockForm} layout="vertical" onFinish={adjust}>
        <Form.Item name="reason" label="Loại điều chỉnh" rules={[{ required: true }]}>
          <Select options={[{ value: 'ADDED', label: 'Thêm tồn' }, { value: 'REMOVED', label: 'Bớt tồn' }]} />
        </Form.Item>
        <Form.Item name="changeQty" label="Số lượng" rules={[{ required: true }]}>
          <InputNumber min={1} max={100000} precision={0} style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="note" label="Ghi chú"><Input maxLength={255} /></Form.Item>
      </Form>
    </Modal>

    <Modal title={`Lý do xóa mềm · ${cancelBatch?.title || ''}`} open={Boolean(cancelBatch)}
      onCancel={() => setCancelBatch(null)} onOk={() => cancelForm.submit()} confirmLoading={busy} destroyOnClose>
      <Form form={cancelForm} layout="vertical" onFinish={softDelete}>
        <Form.Item name="reason" label="Lý do xóa mềm" rules={[{ required: true, whitespace: true }, { max: 255 }]}>
          <Input.TextArea rows={3} maxLength={255} />
        </Form.Item>
      </Form>
    </Modal>

    <Modal title={`Sổ kho · ${ledgerBatch?.title || ''}`} open={Boolean(ledgerBatch)}
      onCancel={() => setLedgerBatch(null)} footer={null} width={900}>
      <Table rowKey="id" dataSource={ledger.content} pagination={{
        current: ledgerPage + 1, pageSize: 20, total: ledger.totalElements, showSizeChanger: false,
        onChange: (current) => showLedger(ledgerBatch, current - 1),
      }} columns={[
        { title: 'Thời gian', dataIndex: 'createdAt', render: (value) => value?.replace('T', ' ').slice(0, 19) },
        { title: 'Loại', dataIndex: 'reason' },
        { title: 'Thay đổi', dataIndex: 'changeQty', render: (value) => value > 0 ? `+${value}` : value },
        { title: 'Tồn sau', dataIndex: 'remainingAfter' },
        { title: 'Nhân viên', dataIndex: 'actorId', render: (value) => value ? `#${value}` : 'Hệ thống' },
        { title: 'Ghi chú', dataIndex: 'note', ellipsis: true },
      ]} />
    </Modal>
  </main>;
}
