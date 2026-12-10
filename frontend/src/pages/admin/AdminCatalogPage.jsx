import { useCallback, useEffect, useRef, useState } from 'react';
import { Alert, Button, Form, Image, Input, InputNumber, Modal, Select, Space, Table, Tabs, Tag, message } from 'antd';
import { DeleteOutlined, EditOutlined, PlusOutlined, UndoOutlined } from '@ant-design/icons';
import { catalogApi } from '../../services/catalogApi';
import { storeApi } from '../../services/storeApi';
import CatalogImageUpload from '../../components/CatalogImageUpload';
import { resolveImageUrl } from '../../utils/imageUrl';

export default function AdminCatalogPage() {
  const [stores, setStores] = useState([]);
  const [storeId, setStoreId] = useState(null);
  const [categories, setCategories] = useState([]);
  const [batches, setBatches] = useState({ content: [], totalElements: 0 });
  const [tab, setTab] = useState('categories');
  const [page, setPage] = useState(0);
  const [batchSearchInput, setBatchSearchInput] = useState('');
  const [batchKeyword, setBatchKeyword] = useState('');
  const [batchStatus, setBatchStatus] = useState();
  const [storesLoading, setStoresLoading] = useState(true);
  const [storesError, setStoresError] = useState('');
  const [loading, setLoading] = useState(true);
  const [catalogError, setCatalogError] = useState('');
  const [editing, setEditing] = useState(null);
  const [editorOpen, setEditorOpen] = useState(false);
  const [cancelBatch, setCancelBatch] = useState(null);
  const [busy, setBusy] = useState(false);
  const [form] = Form.useForm();
  const [cancelForm] = Form.useForm();
  const catalogRequest = useRef(0);

  const loadStores = useCallback(async () => {
    setStoresLoading(true);
    setStoresError('');
    try {
      const allStores = [];
      let page = 0;
      let totalPages = 1;
      do {
        const result = await storeApi.adminStores({ page, size: 100 });
        if (!Array.isArray(result.content) || !Number.isInteger(result.totalPages)
          || result.totalPages < 0 || result.totalPages > 1000) {
          throw new Error('Dữ liệu phân trang cửa hàng không hợp lệ');
        }
        allStores.push(...result.content);
        totalPages = result.totalPages;
        page += 1;
      } while (page < totalPages);
      setStores(allStores);
      if (allStores.length) setStoreId((current) => current || allStores[0].id);
    } catch (failure) { setStoresError(failure.message || 'Không tải được danh sách cửa hàng'); }
    finally { setStoresLoading(false); }
  }, []);

  const loadCatalog = useCallback(async () => {
    const requestId = ++catalogRequest.current;
    setLoading(true);
    setCatalogError('');
    try {
      const [categoryRows, batchRows] = await Promise.all([
        storeId ? catalogApi.adminCategories(storeId) : Promise.resolve([]),
        catalogApi.adminBatches({
          ...(storeId ? { storeId } : {}),
          ...(batchStatus ? { status: batchStatus } : {}),
          ...(batchKeyword ? { keyword: batchKeyword } : {}),
          page,
          size: 50,
        }),
      ]);
      if (requestId !== catalogRequest.current) return;
      setCategories(categoryRows);
      setBatches(batchRows);
    } catch (failure) {
      if (requestId === catalogRequest.current) setCatalogError(failure.message || 'Không tải được dữ liệu catalog');
    } finally {
      if (requestId === catalogRequest.current) setLoading(false);
    }
  }, [storeId, page, batchKeyword, batchStatus]);

  useEffect(() => { loadStores(); }, [loadStores]);
  useEffect(() => {
    if (!storesLoading) loadCatalog();
  }, [loadCatalog, storesLoading]);

  function showEditor(category = null) {
    setEditing(category);
    form.setFieldsValue(category || { name: '', description: '', imageUrl: '', sortOrder: 0 });
    setEditorOpen(true);
  }

  async function saveCategory(values) {
    setBusy(true);
    try {
      const body = { ...values, name: values.name.trim(),
        description: values.description?.trim() || null, imageUrl: values.imageUrl?.trim() || null };
      if (editing) await catalogApi.updateAdminCategory(storeId, editing.id, body);
      else await catalogApi.createAdminCategory(storeId, body);
      setEditorOpen(false);
      await loadCatalog();
      message.success('Đã lưu danh mục');
    } catch (failure) { message.error(failure.message || 'Không lưu được danh mục'); }
    finally { setBusy(false); }
  }

  async function archiveCategory(category) {
    setBusy(true);
    try {
      await catalogApi.archiveAdminCategory(storeId, category.id);
      await loadCatalog();
      message.success('Đã ẩn danh mục; batch và sổ kho được giữ lại');
    } catch (failure) { message.error(failure.message || 'Không thể ẩn danh mục'); }
    finally { setBusy(false); }
  }

  async function restoreCategory(category) {
    setBusy(true);
    try {
      await catalogApi.restoreAdminCategory(storeId, category.id);
      await loadCatalog();
      message.success('Đã mở lại danh mục');
    } catch (failure) { message.error(failure.message || 'Không thể mở lại danh mục'); }
    finally { setBusy(false); }
  }

  async function doSoftDeleteBatch(values) {
    setBusy(true);
    try {
      await catalogApi.softDeleteAdminBatch(cancelBatch.id, values.reason.trim());
      setCancelBatch(null);
      cancelForm.resetFields();
      await loadCatalog();
      message.success('Đã xóa mềm túi và ghi sổ kho');
    } catch (failure) { message.error(failure.message || 'Không xóa mềm được túi'); }
    finally { setBusy(false); }
  }

  const categoryColumns = [
    { title: 'Ảnh', dataIndex: 'imageUrl', render: (value) => value
      ? <Image src={resolveImageUrl(value)} alt="" width={56} height={42} style={{ objectFit: 'cover' }} />
      : '—' },
    { title: 'Tên danh mục', dataIndex: 'name' },
    { title: 'Mô tả', dataIndex: 'description', ellipsis: true },
    { title: 'Trạng thái', render: (_, row) => <Tag color={row.active ? 'green' : 'default'}>{row.active ? 'Đang dùng' : 'Đã ẩn'}</Tag> },
    { title: 'Thao tác', render: (_, row) => row.active
      ? <Space>
        <Button icon={<EditOutlined />} disabled={busy} onClick={() => showEditor(row)}>Sửa</Button>
        <Button danger icon={<DeleteOutlined />} disabled={busy} onClick={() => Modal.confirm({
          title: `Ẩn danh mục "${row.name}"?`,
          content: 'Batch đang tham chiếu và lịch sử kho vẫn được giữ nguyên.',
          okText: 'Ẩn', cancelText: 'Hủy', okButtonProps: { danger: true },
          onOk: () => archiveCategory(row),
        })}>Ẩn</Button>
      </Space>
      : <Button icon={<UndoOutlined />} disabled={busy} onClick={() => Modal.confirm({
        title: `Mở lại danh mục "${row.name}"?`,
        content: 'Danh mục sẽ xuất hiện lại cho khách và có thể được chọn khi tạo túi mới.',
        okText: 'Mở lại', cancelText: 'Hủy',
        onOk: () => restoreCategory(row),
      })}>Mở lại</Button> },
  ];

  const batchColumns = [
    { title: 'ID', dataIndex: 'id' },
    { title: 'Tên túi', dataIndex: 'title' },
    { title: 'Danh mục', render: (_, row) => {
      const category = categories.find((item) => item.id === row.categoryId);
      return category?.name || (storeId ? 'Đã ẩn' : `Danh mục #${row.categoryId}`);
    } },
    { title: 'Cửa hàng', dataIndex: 'storeId' },
    { title: 'Tồn', render: (_, row) => `${row.remainingQuantity} / ${row.quantity}` },
    { title: 'Trạng thái', dataIndex: 'status', render: (value, row) => row.deleted
      ? <Tag>Đã xóa mềm</Tag>
      : <Tag color={value === 'AVAILABLE' ? 'green' : value === 'CANCELLED' ? 'red' : 'default'}>{value}</Tag> },
    { title: 'Thao tác', render: (_, row) => !row.deleted && ['AVAILABLE', 'SOLD_OUT'].includes(row.status) && <Button danger
      onClick={() => { setCancelBatch(row); cancelForm.resetFields(); }}>Xóa mềm</Button> },
  ];

  function clearBatchFilters() {
    setBatchSearchInput('');
    setBatchKeyword('');
    setBatchStatus(undefined);
    setPage(0);
  }

  return <main className="admin-content-page" style={{ maxWidth: 1280, margin: '0 auto', padding: 24 }}>
    <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }}>
      <div><h1>Quản lý danh mục và túi</h1><p>Thao tác được lưu trong Catalog; xóa danh mục là ẩn mềm.</p></div>
      <Select allowClear showSearch optionFilterProp="label" placeholder="Tất cả cửa hàng"
        loading={storesLoading}
        value={storeId} style={{ width: 300 }} onChange={(value) => { setStoreId(value || null); setPage(0); }}
        options={stores.map((store) => ({ value: store.id, label: `${store.name} (#${store.id})` }))} />
    </Space>
    {storesError && <Alert type="error" showIcon message={storesError} style={{ marginBottom: 16 }} />}
    {catalogError && <Alert type="error" showIcon message={catalogError} style={{ marginBottom: 16 }} />}
    {!storeId && !storesLoading && tab === 'categories' && <Alert type="info" showIcon
      message={stores.length ? 'Chọn một cửa hàng để xem danh mục; danh sách túi vẫn có thể xem ở chế độ tất cả cửa hàng.' : 'Chưa có cửa hàng để quản lý danh mục.'}
      style={{ marginBottom: 16 }} />}
    <Tabs activeKey={tab} onChange={setTab} items={[
      { key: 'categories', label: 'Danh mục', children: <>
        <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 12 }}>
          <Button type="primary" icon={<PlusOutlined />} disabled={!storeId} onClick={() => showEditor()}>Tạo danh mục</Button>
        </div>
        <Table rowKey="id" loading={loading} dataSource={categories} columns={categoryColumns}
          locale={{ emptyText: storeId ? 'Cửa hàng này chưa có danh mục.' : 'Chọn một cửa hàng để xem danh mục.' }} />
      </> },
      { key: 'batches', label: 'Túi giải cứu', children: <>
        <Space wrap style={{ marginBottom: 16 }}>
          <Input.Search allowClear placeholder="Tìm theo tên túi" value={batchSearchInput}
            onChange={(event) => {
              const value = event.target.value;
              setBatchSearchInput(value);
              if (!value) {
                setBatchKeyword('');
                setPage(0);
              }
            }}
            onSearch={(value) => { setBatchKeyword(value.trim()); setPage(0); }}
            style={{ width: 280 }} />
          <Select allowClear placeholder="Trạng thái túi" value={batchStatus} style={{ width: 180 }}
            options={[
              { value: 'AVAILABLE', label: 'Đang bán' },
              { value: 'SOLD_OUT', label: 'Hết hàng' },
              { value: 'CANCELLED', label: 'Đã hủy (xóa mềm)' },
              { value: 'EXPIRED', label: 'Hết hạn' },
            ]}
            onChange={(value) => { setBatchStatus(value); setPage(0); }} />
          <Button onClick={clearBatchFilters}>Xóa lọc</Button>
        </Space>
        <Table rowKey="id" loading={loading} dataSource={batches.content} pagination={{
          current: page + 1, pageSize: 50, total: batches.totalElements,
          showSizeChanger: false, onChange: (current) => setPage(current - 1),
        }} columns={batchColumns} scroll={{ x: 900 }} />
      </> },
    ]} />
    <Modal title={editing ? 'Sửa danh mục' : 'Tạo danh mục'} open={editorOpen} onCancel={() => setEditorOpen(false)}
      onOk={() => form.submit()} confirmLoading={busy} destroyOnClose>
      <Form form={form} layout="vertical" onFinish={saveCategory}>
        <Form.Item name="name" label="Tên danh mục" rules={[{ required: true, whitespace: true }, { max: 100 }]}><Input maxLength={100} /></Form.Item>
        <Form.Item name="description" label="Mô tả" rules={[{ max: 1000 }]}><Input.TextArea rows={3} maxLength={1000} /></Form.Item>
        <Form.Item name="imageUrl" label="Ảnh"><CatalogImageUpload /></Form.Item>
        <Form.Item name="sortOrder" label="Thứ tự"><InputNumber min={0} max={9999} style={{ width: '100%' }} /></Form.Item>
      </Form>
    </Modal>
    <Modal title={`Xóa mềm túi "${cancelBatch?.title || ''}"?`} open={Boolean(cancelBatch)} onCancel={() => setCancelBatch(null)}
      onOk={() => cancelForm.submit()} confirmLoading={busy} destroyOnClose>
      <p>Túi sẽ được ẩn khỏi danh sách bán. Tồn còn lại được ghi vào sổ kho; thông tin và lịch sử vẫn được giữ.</p>
      <Form form={cancelForm} layout="vertical" onFinish={doSoftDeleteBatch}>
        <Form.Item name="reason" label="Lý do xóa mềm" rules={[{ required: true, whitespace: true }, { max: 255 }]}>
          <Input.TextArea maxLength={255} rows={3} />
        </Form.Item>
      </Form>
    </Modal>
  </main>;
}
