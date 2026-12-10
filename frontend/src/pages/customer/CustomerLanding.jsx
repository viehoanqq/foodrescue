import { useEffect, useState } from 'react';
import { Button, Empty, Input, Space, Spin, Typography } from 'antd';
import { ArrowRightOutlined, ClockCircleOutlined, EnvironmentOutlined, GiftOutlined, HeartOutlined, SearchOutlined, ShopOutlined, ShoppingOutlined } from '@ant-design/icons';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../auth/AuthProvider';
import { catalogApi } from '../../services/catalogApi';
import { money } from '../../demo/data';
import { resolveImageUrl } from '../../utils/imageUrl';
import { getPickupWindow } from '../../utils/pickupWindow';
import './customerLanding.css';

const { Title, Paragraph, Text } = Typography;
const productPath = '/batches';

function formatPickupWindow(batch) {
  const window = getPickupWindow(batch.pickupStart, batch.pickupEnd);
  if (!window) return 'Chưa cập nhật giờ nhận';
  return window.sameDay
    ? `${window.startDate} ${window.startTime}–${window.endTime}`
    : `${window.start} – ${window.end}`;
}

function ProductCard({ batch, compact = false }) {
  const store = batch.store;
  const imageUrl = resolveImageUrl(batch.imageUrl || batch.category?.imageUrl);
  return <Link className={`home-product ${compact ? 'home-product-compact' : ''}`} to={`/batches/${batch.id}`}>
    <div className="home-product-media">
      {imageUrl ? <img src={imageUrl} alt={batch.title} /> : <GiftOutlined />}
      <span>{batch.originalPrice > 0 ? Math.round((1 - batch.rescuePrice / batch.originalPrice) * 100) : 0}% giảm</span>
    </div>
    <div className="home-product-copy">
      <Text className="home-product-store">{store?.name || `Cửa hàng #${batch.storeId}`}</Text>
      <h3>{batch.title}</h3>
      <p className="home-product-address"><EnvironmentOutlined /> {store?.address || 'Nhận tại cửa hàng'}</p>
      <div className="home-product-details">
        <span><ClockCircleOutlined /> {formatPickupWindow(batch)}</span>
        <span>Còn {batch.remainingQuantity ?? batch.quantity ?? 0} túi</span>
      </div>
      <div className="home-product-bottom"><strong>{money(batch.rescuePrice)}</strong><del>{money(batch.originalPrice)}</del></div>
    </div>
  </Link>;
}

export default function CustomerLanding() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [newest, setNewest] = useState([]);
  const [popular, setPopular] = useState([]);
  const [loading, setLoading] = useState(true);
  const catalog = productPath;

  useEffect(() => {
    let active = true;
    Promise.all([
      catalogApi.publicBatches({ page: 0, size: 3, sort: 'newest' })
        .then(res => (res.content || []).filter(b => b.status === 'AVAILABLE' && b.remainingQuantity > 0))
        .catch(() => []),
      catalogApi.publicBatches({ page: 0, size: 3, sort: 'discount_desc' })
        .then(res => (res.content || []).filter(b => b.status === 'AVAILABLE' && b.remainingQuantity > 0))
        .catch(() => []),
    ]).then(([newestRows, discountRows]) => {
      if (!active) return;
      setNewest(newestRows);
      setPopular(discountRows);
      setLoading(false);
    });
    return () => { active = false; };
  }, []);

  return <div>
    <div className="home-wrap">
      <section className="home-hero"><div className="home-hero-copy"><span className="home-eyebrow">THỰC PHẨM NGON, GIÁ TỐT MỖI NGÀY</span><Title>Giải cứu bữa ngon<br/><em>ngay gần bạn.</em></Title><Paragraph>Chọn những túi thực phẩm cuối ngày từ cửa hàng địa phương, tiết kiệm chi phí và cùng giảm lãng phí thực phẩm.</Paragraph><Space wrap><Button type="primary" size="large" icon={<ShoppingOutlined />} onClick={() => navigate(catalog)}>Khám phá túi giải cứu</Button><Button size="large" onClick={() => document.getElementById('how-it-works')?.scrollIntoView({ behavior: 'smooth' })}>Cách hoạt động</Button></Space><div className="home-hero-meta"><span><ShopOutlined /> Cửa hàng địa phương</span><span><HeartOutlined /> Tiết kiệm đến 60%</span></div></div><div className="home-hero-art" aria-hidden="true"><div className="home-art-circle"><GiftOutlined /></div><div className="home-art-note">Túi ngon cuối ngày<br/><strong>từ 30.000 đ</strong></div></div></section>
      <section className="home-search"><div><strong>Hôm nay bạn muốn ăn gì?</strong><p>Tìm túi phù hợp trong danh sách cửa hàng đang bán.</p></div><Input.Search placeholder="Tìm bánh mì, bánh ngọt, bữa tối..." prefix={<SearchOutlined />} size="large" onSearch={value => navigate(value ? `${catalog}?q=${encodeURIComponent(value)}` : catalog)} enterButton="Tìm túi" /></section>
      <section className="home-section"><div className="home-section-heading"><div><span className="home-eyebrow">VỪA LÊN KỆ</span><h2>Túi mới đăng</h2><p>Những lựa chọn mới từ cửa hàng gần bạn.</p></div><Link to={catalog}>Xem tất cả <ArrowRightOutlined /></Link></div>{loading ? <Spin /> : newest.length ? <div className="home-product-grid">{newest.map(b => <ProductCard key={b.id} batch={b} />)}</div> : <Empty description="Chưa có túi mới đăng" />}</section>
      <section className="home-promo"><div><span className="home-eyebrow">CÙNG GIẢM LÃNG PHÍ</span><h2>Một túi nhỏ, nhiều điều tốt.</h2><p>Thực phẩm còn ngon được đưa đến đúng người cần, với mức giá dễ tiếp cận hơn.</p><Link to={catalog}>Chọn túi hôm nay <ArrowRightOutlined /></Link></div><div className="home-promo-mark"><HeartOutlined /></div></section>
      <section className="home-section"><div className="home-section-heading"><div><span className="home-eyebrow">ƯU ĐÃI NỔI BẬT</span><h2>Túi giảm nhiều nhất</h2><p>Những túi có mức tiết kiệm hấp dẫn hôm nay.</p></div><Link to={catalog}>Khám phá thêm <ArrowRightOutlined /></Link></div>{loading ? <Spin /> : popular.length ? <div className="home-product-grid">{popular.map(b => <ProductCard key={b.id} batch={b} compact />)}</div> : <Empty description="Chưa có túi ưu đãi" />}</section>
      <section className="home-steps" id="how-it-works"><div className="home-section-heading"><div><span className="home-eyebrow">ĐƠN GIẢN TRONG BA BƯỚC</span><h2>Cách FoodRescue hoạt động</h2></div></div><div className="home-step-grid"><div><ShoppingOutlined /><b>01. Chọn túi</b><p>Xem giá, số lượng và khung giờ nhận trước khi đặt.</p></div><div><GiftOutlined /><b>02. Đặt và thanh toán</b><p>Giữ túi bạn thích, nhận mã lấy hàng khi thanh toán.</p></div><div><EnvironmentOutlined /><b>03. Đến nhận</b><p>Đưa mã cho cửa hàng trong thời gian đã chọn.</p></div></div></section>
      <section className="home-partner"><div><span className="home-eyebrow">DÀNH CHO CỬA HÀNG</span><h2>Bán tốt hơn phần thực phẩm cuối ngày</h2><p>Đăng túi, quản lý đơn và theo dõi doanh thu trong một nơi.</p></div><Link to={!user ? '/register' : user.role === 'CUSTOMER' ? '/store/register' : user.role === 'ADMIN' ? '/admin/stores' : '/store/orders'}><Button size="large">{user?.role === 'STORE_OWNER' ? 'Quản trị cửa hàng' : 'Trở thành đối tác'} <ArrowRightOutlined /></Button></Link></section>
    </div>
  </div>;
}
