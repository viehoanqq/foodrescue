import { useCallback, useState } from 'react';
import { Alert, Button, Form, Input, Modal, Select, Space, Table, Tag } from 'antd';
import {
  DeleteOutlined, EditOutlined, LockOutlined, PlusOutlined, ReloadOutlined, UnlockOutlined,
} from '@ant-design/icons';
import { useApiResource } from '../../hooks/useApiResource';
import { storeApi } from '../../services/storeApi';
import { confirmDialog, toast } from '../../components/feedback';
import './storePages.css';

const statusOptions = [
  { value: 'ACTIVE', label: 'Hoạt động' },
  { value: 'LOCKED', label: 'Đã khóa' },
];

export default function StoreStaffPage() {
  const [form] = Form.useForm();
  const [draftKeyword, setDraftKeyword] = useState('');
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingStaff, setEditingStaff] = useState(null);
  const [saving, setSaving] = useState(false);
  const [password, setPassword] = useState('');
  const [busyId, setBusyId] = useState(null);

  const loadStaff = useCallback(() => storeApi.staff({
    ...(keyword ? { keyword } : {}),
    ...(statusFilter ? { status: statusFilter } : {}),
    page,
    size,
  }), [keyword, statusFilter, page, size]);

  const staff = useApiResource(loadStaff);

  function openCreate() {
    setEditingStaff(null);
    form.resetFields();
    setModalOpen(true);
  }

  function openEdit(row) {
    setEditingStaff(row);
    form.setFieldsValue({
      fullName: row.fullName,
      email: row.email,
      phone: row.phone,
    });
    setModalOpen(true);
  }

  function closeModal() {
    if (saving) return;
    setModalOpen(false);
    setEditingStaff(null);
    form.resetFields();
  }

  async function saveStaff(values) {
    if (saving) return;
    const payload = {
      fullName: values.fullName.trim(),
      email: values.email.trim(),
      phone: values.phone.trim(),
    };
    setSaving(true);
    try {
      if (editingStaff) {
        await storeApi.updateStaff(editingStaff.id, payload);
        toast.success('Đã cập nhật thông tin nhân viên');
        setModalOpen(false);
        setEditingStaff(null);
        form.resetFields();
        staff.reload();
      } else {
        const created = await storeApi.createStaff(payload);
        setModalOpen(false);
        form.resetFields();
        setPassword(created.temporaryPassword);
        toast.success('Đã tạo tài khoản nhân viên');
        if (page !== 0) setPage(0);
        else staff.reload();
      }
    } catch (failure) {
      toast.error(failure.message || (editingStaff ? 'Không cập nhật được nhân viên' : 'Không tạo được nhân viên'));
    } finally {
      setSaving(false);
    }
  }

  function changeStatus(row) {
    const locked = row.status === 'ACTIVE';
    confirmDialog({
      title: locked ? 'Khóa tài khoản nhân viên?' : 'Mở khóa tài khoản nhân viên?',
      content: `${row.fullName} (${row.email})`,
      okText: locked ? 'Khóa' : 'Mở khóa',
      danger: locked,
      tone: locked ? 'danger' : 'eco',
      cancelText: 'Hủy',
      async onOk() {
        setBusyId(row.id);
        try {
          await storeApi.setStaffLocked(row.id, locked);
          staff.reload();
          toast.success('Đã cập nhật trạng thái');
        } catch (failure) {
          toast.error(failure.message || 'Không cập nhật được trạng thái');
          throw failure;
        } finally {
          setBusyId(null);
        }
      },
    });
  }

  function removeStaff(row) {
    confirmDialog({
      title: 'Xóa nhân viên khỏi cửa hàng?',
      content: `Tài khoản ${row.fullName} (${row.email}) sẽ bị vô hiệu hóa mềm, thu hồi phiên đăng nhập và ẩn khỏi danh sách nhân viên. Nhật ký thao tác vẫn được giữ lại.`,
      okText: 'Xóa nhân viên',
      cancelText: 'Hủy',
      danger: true,
      tone: 'danger',
      async onOk() {
        setBusyId(row.id);
        try {
          await storeApi.deleteStaff(row.id);
          toast.success('Đã xóa mềm nhân viên');
          if ((staff.data?.content?.length || 0) <= 1 && page > 0) setPage(page - 1);
          else staff.reload();
        } catch (failure) {
          toast.error(failure.message || 'Không xóa được nhân viên');
          throw failure;
        } finally {
          setBusyId(null);
        }
      },
    });
  }

  function clearFilters() {
    setDraftKeyword('');
    setKeyword('');
    setStatusFilter(undefined);
    setPage(0);
  }

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>QUẢN LÝ CỬA HÀNG</span>
        <h1>Nhân viên</h1>
        <p>Tài khoản nhân viên thuộc cửa hàng của bạn.</p>
      </div>
      <Space wrap>
        <Button icon={<ReloadOutlined />} onClick={staff.reload}>Làm mới</Button>
        <Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>Thêm nhân viên</Button>
      </Space>
    </div>

    <div className="store-filters">
      <Input.Search
        allowClear
        placeholder="Tìm theo tên, SĐT hoặc email"
        style={{ width: 280 }}
        value={draftKeyword}
        onChange={(event) => {
          const next = event.target.value;
          setDraftKeyword(next);
          if (!next) {
            setKeyword('');
            setPage(0);
          }
        }}
        onSearch={(value) => {
          setKeyword(value.trim());
          setPage(0);
        }}
      />
      <Select
        allowClear
        placeholder="Trạng thái"
        style={{ minWidth: 170 }}
        value={statusFilter}
        options={statusOptions}
        onChange={(value) => {
          setStatusFilter(value);
          setPage(0);
        }}
      />
      <Button onClick={clearFilters}>Xóa lọc</Button>
    </div>

    {staff.error && <Alert type="error" showIcon message={staff.error} style={{ marginBottom: 16 }} />}

    <Table
      rowKey="id"
      loading={staff.loading}
      dataSource={staff.data?.content || []}
      scroll={{ x: 900 }}
      pagination={{
        current: page + 1,
        pageSize: size,
        total: staff.data?.totalElements || 0,
        showSizeChanger: true,
        pageSizeOptions: [10, 20, 50],
        onChange: (nextPage, nextSize) => {
          setPage(nextSize === size ? nextPage - 1 : 0);
          setSize(nextSize);
        },
      }}
      columns={[
        { title: 'Họ tên', dataIndex: 'fullName' },
        { title: 'Email', dataIndex: 'email' },
        { title: 'Số điện thoại', dataIndex: 'phone' },
        {
          title: 'Trạng thái',
          dataIndex: 'status',
          render: (status) => <Tag color={status === 'ACTIVE' ? 'green' : 'red'}>
            {status === 'ACTIVE' ? 'Hoạt động' : 'Đã khóa'}
          </Tag>,
        },
        {
          title: 'Thao tác',
          render: (_, row) => <Space wrap>
            <Button size="small" icon={<EditOutlined />} onClick={() => openEdit(row)}>
              Sửa
            </Button>
            <Button
              size="small"
              loading={busyId === row.id}
              danger={row.status === 'ACTIVE'}
              icon={row.status === 'ACTIVE' ? <LockOutlined /> : <UnlockOutlined />}
              onClick={() => changeStatus(row)}
            >
              {row.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa'}
            </Button>
            <Button
              size="small"
              danger
              loading={busyId === row.id}
              icon={<DeleteOutlined />}
              onClick={() => removeStaff(row)}
            >
              Xóa
            </Button>
          </Space>,
        },
      ]}
    />

    <Modal
      title={editingStaff ? 'Cập nhật thông tin nhân viên' : 'Thêm nhân viên'}
      open={modalOpen}
      onOk={() => form.submit()}
      okText={editingStaff ? 'Lưu thay đổi' : 'Tạo tài khoản'}
      cancelText="Hủy"
      okButtonProps={{ loading: saving }}
      onCancel={closeModal}
      destroyOnClose
    >
      <Form form={form} layout="vertical" onFinish={saveStaff}>
        <Form.Item name="fullName" label="Họ tên" rules={[{ required: true, whitespace: true }, { max: 100 }]}>
          <Input maxLength={100} />
        </Form.Item>
        <Form.Item name="email" label="Email" rules={[{ required: true, type: 'email' }, { max: 100 }]}>
          <Input maxLength={100} />
        </Form.Item>
        <Form.Item
          name="phone"
          label="Số điện thoại"
          rules={[{ required: true, pattern: /^0\d{9,10}$/, message: 'Nhập số điện thoại hợp lệ' }]}
        >
          <Input maxLength={20} />
        </Form.Item>
      </Form>
    </Modal>

    <Modal
      title="Mật khẩu tạm của nhân viên"
      open={Boolean(password)}
      onOk={() => setPassword('')}
      onCancel={() => setPassword('')}
      okText="Tôi đã lưu lại"
      cancelButtonProps={{ style: { display: 'none' } }}
      closable={false}
      maskClosable={false}
    >
      <Alert
        type="warning"
        showIcon
        message="Mật khẩu này chỉ hiển thị một lần. Hãy chuyển riêng cho nhân viên và yêu cầu đổi ngay sau khi đăng nhập."
      />
      <p className="store-temp-password">{password}</p>
      <Space>
        <Button onClick={() => { navigator.clipboard.writeText(password); toast.success('Đã sao chép'); }}>
          Sao chép mật khẩu
        </Button>
      </Space>
    </Modal>
  </main>;
}
