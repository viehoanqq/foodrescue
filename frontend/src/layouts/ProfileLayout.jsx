import { Button, Dropdown, Menu, Typography } from 'antd';
import { DownOutlined, EnvironmentOutlined, InboxOutlined, LockOutlined, LogoutOutlined, ShopOutlined, UserOutlined } from '@ant-design/icons';
import { useAuth } from '../auth/AuthProvider';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { loginForRole } from '../routes/paths';
import { confirmDialog } from '../components/feedback';
import './layout.css';

export default function ProfileLayout() {
  const navigate = useNavigate();
  const { user, logout } = useAuth();
  const location = useLocation();
  const selected = location.pathname.startsWith('/me/orders')
    ? '/me/orders'
    : location.pathname === '/me/address'
      ? '/me/address'
      : location.pathname === '/me/password'
        ? '/me/password'
        : location.pathname === '/me/store'
          ? '/me/store'
          : '/me';

  const visibleItems = [
    { key: '/me', icon: <UserOutlined />, label: 'Hồ sơ cá nhân' },
    ...(user.role === 'CUSTOMER' ? [{ key: '/me/address', icon: <EnvironmentOutlined />, label: 'Địa chỉ của tôi' }] : []),
    { key: '/me/password', icon: <LockOutlined />, label: 'Đổi mật khẩu' },
    ...(user.role === 'CUSTOMER' ? [{ key: '/me/orders', icon: <InboxOutlined />, label: 'Đơn của tôi' }] : []),
    ...(user.role === 'CUSTOMER' || user.role === 'STORE_OWNER'
      ? [{ key: '/me/store', icon: <ShopOutlined />, label: 'Cửa hàng của tôi' }]
      : []),
  ];
  function signOut() {
    confirmDialog({ title: 'Đăng xuất khỏi tài khoản?', content: 'Bạn sẽ cần đăng nhập lại để tiếp tục.',
      okText: 'Đăng xuất', cancelText: 'Ở lại', onOk: () => {
        logout();
        navigate(loginForRole(user?.role), { replace: true });
      } });
  }
  const mobileItems = [
    ...visibleItems.map(({ key, icon, label }) => ({ key, icon, label, onClick: () => navigate(key) })),
    { type: 'divider' },
    { key: 'logout', icon: <LogoutOutlined />, label: 'Đăng xuất', onClick: signOut },
  ];

  return (
    <div className="account-layout">
      <aside className="account-aside">
        <div className="account-aside-desktop">
          <Typography.Text type="secondary">TÀI KHOẢN CỦA TÔI</Typography.Text>
          <Menu mode="inline" selectedKeys={[selected]} items={visibleItems} onClick={({ key }) => navigate(key)} />
        </div>
        <div className="account-aside-mobile-dropdown">
          <Dropdown menu={{ items: mobileItems }} trigger={['click']} placement="bottomLeft">
            <Button className="account-aside-mobile" aria-label="Điều hướng tài khoản">
              {visibleItems.find((item) => item.key === selected)?.label || 'Tài khoản'}<DownOutlined />
            </Button>
          </Dropdown>
        </div>
      </aside>
      <section className="account-content"><Outlet /></section>
    </div>
  );
}
