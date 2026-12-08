import { useEffect, useState } from 'react';
import { Alert, Button, Card, Col, Empty, Input, Pagination, Row, Select, Spin, Tag } from 'antd';
import { ArrowLeftOutlined, ClockCircleOutlined, EnvironmentOutlined, PhoneOutlined, ShopOutlined, StarFilled } from '@ant-design/icons';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useAuth } from '../../auth/AuthProvider';
import { storeApi } from '../../services/storeApi';
import { catalogApi } from '../../services/catalogApi';
import StoreReviews from '../store/StoreReviews';
import { confirmDialog, toast } from '../../components/feedback';
import { money } from '../../demo/data';
import { resolveImageUrl } from '../../utils/imageUrl';
import '../store/storePages.css';

function pickupLabel(batch, store) {
  const start = batch.pickupStart;
  const end = batch.pickupEnd;
  if (!start || !end) return 'Xem chi tiết giờ nhận';
  const startDate = start.slice(0, 10);
  const endDate = end.slice(0, 10);
  if (startDate === endDate) {
    return `${startDate} ${start.slice(11, 16)}–${end.slice(11, 16)}`;
  }
  const hours = store?.openTime && store?.closeTime
    ? ` (${store.openTime.slice(0, 5)}–${store.closeTime.slice(0, 5)})`
    : '';
  return `${startDate} → ${endDate}${hours}`;
}

export default function StoresPage() {
  const { user, loading: authLoading } = useAuth();
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const [keywordInput, setKeywordInput] = useState('');
  const [filters, setFilters] = useState(null);
  const [radiusKm, setRadiusKm] = useState(null);
  const [data, setData] = useState({ content: [], totalElements: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  useEffect(() => {
    if (authLoading) return;
    const latitude = Number(user?.latitude);
    const longitude = Number(user?.longitude);
    const hasLocation = user?.latitude != null && user?.longitude != null
      && Number.isFinite(latitude) && Number.isFinite(longitude);
    setFilters((current) => current || (hasLocation
      ? { lat: latitude, lon: longitude }
      : {}));
  }, [authLoading, user]);
  useEffect(() => {
    if (!filters) return undefined;
    let active = true;
    setLoading(true); setError('');
    storeApi.stores({ ...filters, page, size: 12 })
      .then((result) => { if (active) setData(result); })
      .catch((failure) => { if (active) setError(failure.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [filters, page]);

  useEffect(() => {
    if (!filters) return undefined;
    const timer = window.setTimeout(() => {
      const nextKeyword = keywordInput.trim();
      if (nextKeyword === (filters.keyword || '')) return;
      setFilters(current => ({ ...current, keyword: nextKeyword || undefined }));
      setPage(0);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [filters, keywordInput]);

  function search(name = keywordInput) {
    if (!filters) return;
    setFilters((current) => ({ ...current, keyword: name.trim() || undefined,
      ...(current?.lat != null && radiusKm != null ? { radiusKm } : {}) }));
    setPage(0);
  }

  function selectStoreRadius(value) {
    if (value !== 'ALL' && !user?.address?.trim()) {
      confirmDialog({
        title: 'Cần địa chỉ để lọc theo khoảng cách',
        content: 'Hãy nhập địa chỉ và vị trí trong hồ sơ để tìm các cửa hàng gần bạn.',
        okText: 'Nhập địa chỉ', cancelText: 'Để sau', tone: 'info',
        onOk: () => navigate('/me/address'),
      });
      return;
    }
    if (value !== 'ALL' && (user.latitude == null || user.longitude == null
      || !Number.isFinite(Number(user.latitude)) || !Number.isFinite(Number(user.longitude)))) {
      if (!navigator.geolocation) {
        toast.warning('Địa chỉ đã có nhưng chưa có tọa độ. Hãy bổ sung vị trí tại trang địa chỉ.');
        return;
      }
      navigator.geolocation.getCurrentPosition(({ coords }) => {
        setRadiusKm(value);
        setFilters(current => ({ ...current, lat: coords.latitude, lon: coords.longitude, radiusKm: value }));
        setPage(0);
      }, () => toast.warning('Không lấy được vị trí hiện tại. Hãy bổ sung tọa độ trong trang địa chỉ.'));
      return;
    }
    const allStores = value === 'ALL';
    setRadiusKm(allStores ? null : value);
    setFilters(current => {
      if (!current) return current;
      const next = { ...current };
      if (allStores) delete next.radiusKm;
      else { next.lat = Number(user.latitude); next.lon = Number(user.longitude); next.radiusKm = value; }
      return next;
    });
    setPage(0);
  }

  return <main className="store-page"><div className="store-page-heading"><span>ĐỐI TÁC FOODRESCUE</span><h1>Cửa hàng quanh bạn</h1><p>Khám phá các cửa hàng đã được duyệt và đang tham gia giải cứu thực phẩm.</p></div>
    <div className="store-filters"><Input.Search className="store-name-search" placeholder="Tìm theo tên cửa hàng" value={keywordInput} onChange={(event) => setKeywordInput(event.target.value)} onSearch={search} enterButton="Tìm kiếm" /><label className="store-radius-filter"><span>Phạm vi tìm kiếm</span><Select aria-label="Phạm vi tìm kiếm" value={radiusKm ?? 'ALL'} onChange={selectStoreRadius} options={[{ value: 'ALL', label: 'Tất cả cửa hàng' }, ...[1, 3, 5, 10].map(value => ({ value, label: `Trong ${value} km` }))]} /></label><Button onClick={() => { setKeywordInput(''); setRadiusKm(null); if (filters) setFilters({ ...(user?.latitude != null && user?.longitude != null ? { lat: Number(user.latitude), lon: Number(user.longitude) } : {}) }); setPage(0); }}>Xóa lọc</Button></div>
    {error && <Alert type="error" showIcon message={error} style={{ marginBottom: 16 }} />}
    {authLoading || !filters ? <div className="store-center"><Spin size="large" /></div> : loading ? <div className="store-center"><Spin size="large" /></div> : !data.content.length ? <Empty description="Chưa có cửa hàng phù hợp" /> : <><Row gutter={[20, 20]}>{data.content.map((store) => <Col xs={24} sm={12} lg={8} key={store.id}><Link to={`/stores/${store.id}`} className="store-list-link"><Card hoverable className="store-list-card" cover={store.imageUrl ? <img src={resolveImageUrl(store.imageUrl)} alt={store.name} /> : <div className="store-list-placeholder"><ShopOutlined /></div>}><h2>{store.name}</h2><p><EnvironmentOutlined /> {store.address}</p><div><Tag color="gold"><StarFilled /> {store.rating ?? 0}</Tag><span>{store.reviewCount} đánh giá</span>{store.distanceKm != null && <span> · {store.distanceKm.toFixed(1)} km</span>}</div></Card></Link></Col>)}</Row><Pagination style={{ marginTop: 24, textAlign: 'center' }} current={page + 1} pageSize={12} total={data.totalElements} showSizeChanger={false} onChange={(current) => setPage(current - 1)} /></>}
  </main>;
}

export function StoreDetailPage() {
  const { id } = useParams();
  const [searchParams] = useSearchParams();
  const reviewOrderParam = searchParams.get('reviewOrderId');
  const reviewOrderId = /^\d+$/.test(reviewOrderParam || '') && Number(reviewOrderParam) > 0
    ? Number(reviewOrderParam) : undefined;
  const [store, setStore] = useState(null);
  const [categories, setCategories] = useState([]);
  const [batches, setBatches] = useState([]);
  const [catalogLoading, setCatalogLoading] = useState(true);
  const [catalogError, setCatalogError] = useState('');
  const [error, setError] = useState('');
  const [categoryId, setCategoryId] = useState(null);
  const storeId = Number(id);
  const visibleBatches = categoryId == null ? batches : batches.filter(batch => batch.categoryId === categoryId);

  useEffect(() => {
    let active = true;
    setStore(null); setError(''); setCategoryId(null);
    setCategories([]); setBatches([]); setCatalogLoading(true); setCatalogError('');
    storeApi.store(id)
      .then((result) => {
        if (!active) return;
        setStore(result);
        Promise.all([
          catalogApi.publicCategories(storeId).catch(() => []),
          catalogApi.publicBatches({ storeId, page: 0, size: 100, sort: 'newest' })
            .then(res => (res.content || []).filter(batch => batch.status === 'AVAILABLE' && batch.remainingQuantity > 0)),
        ]).then(([categoryRows, batchRows]) => {
          if (!active) return;
          setCategories(categoryRows);
          setBatches(batchRows);
        }).catch((failure) => {
          if (active) setCatalogError(failure.message || 'Không tải được danh sách túi của cửa hàng');
        }).finally(() => {
          if (active) setCatalogLoading(false);
        });
      })
      .catch((failure) => {
        if (!active) return;
        setCatalogLoading(false);
        setError(failure.status === 404 ? 'Không tìm thấy cửa hàng đã được duyệt' : failure.message);
      });
    return () => { active = false; };
  }, [id, storeId]);

  useEffect(() => {
    if (store && reviewOrderId) {
      document.getElementById('store-reviews')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }, [store, reviewOrderId]);

  return <main className="store-page store-detail-page"><Link className="store-back-link" to="/stores"><ArrowLeftOutlined /> Tất cả cửa hàng</Link>
    {error ? <Alert style={{ marginTop: 20 }} type="error" showIcon message={error} /> : !store ? <div className="store-center"><Spin size="large" /></div> : <>
      <section className="store-overview">
        {store.imageUrl ? <img className="store-overview-image" src={resolveImageUrl(store.imageUrl)} alt={store.name} /> : <div className="store-overview-placeholder"><ShopOutlined /></div>}
        <div className="store-overview-content"><span className="store-eyebrow">CỬA HÀNG ĐỐI TÁC</span><h1>{store.name}</h1>
          <p className="store-overview-description">{store.description || 'Cửa hàng đối tác FoodRescue'}</p>
          <div className="store-overview-meta"><span><EnvironmentOutlined /> {store.address}</span><span><ClockCircleOutlined /> {store.openTime?.slice(0, 5)} – {store.closeTime?.slice(0, 5)}</span>
            <span><PhoneOutlined /> {store.phone}</span><span><StarFilled /> {store.rating ?? 0} · {store.reviewCount} đánh giá</span></div>
        </div>
      </section>
      <section className="store-catalog-section"><div className="store-section-heading"><h2>Túi giải cứu của cửa hàng</h2><span>{batches.length} túi đang bán</span></div>
        {catalogError && <Alert type="warning" showIcon message={catalogError} style={{ marginBottom: 16 }} />}
        {catalogLoading ? <div className="store-center"><Spin /></div> : <div className="store-catalog-layout"><aside className="store-category-sidebar"><h3>Danh mục</h3>
          <button className={categoryId == null ? 'active' : ''} onClick={() => setCategoryId(null)}>Tất cả <span>{batches.length}</span></button>
          {categories.map(category => <button key={category.id} className={categoryId === category.id ? 'active' : ''} onClick={() => setCategoryId(category.id)}>
            <img src={resolveImageUrl(category.imageUrl || '/category-meal.svg')} alt="" /><span>{category.name}</span><small>{batches.filter(batch => batch.categoryId === category.id).length}</small>
          </button>)}
        </aside><div className="store-product-grid">{visibleBatches.length ? visibleBatches.map(batch => {
          const category = batch.category || categories.find(item => item.id === batch.categoryId);
          return <Link className="store-product-card" to={`/batches/${batch.id}`} key={batch.id}>
            <div className="store-product-image"><img src={resolveImageUrl(batch.imageUrl || category?.imageUrl || '/category-meal.svg')} alt={batch.title} /><span>{Math.round((1 - batch.rescuePrice / batch.originalPrice) * 100)}% giảm</span></div>
            <div className="store-product-info"><small>{category?.name || 'Túi giải cứu'}</small><h3>{batch.title}</h3><p><ClockCircleOutlined /> Nhận {pickupLabel(batch, store)} · Còn {batch.remainingQuantity} túi</p>
              <strong>{money(batch.rescuePrice)}</strong><del>{money(batch.originalPrice)}</del></div>
          </Link>;
        }) : <Empty description="Chưa có túi trong danh mục này" />}</div></div>}
      </section>
      <StoreReviews key={reviewOrderId || 'store-reviews'} storeId={store.id} allowCreate compact
        initialOrderId={reviewOrderId} />
    </>}
  </main>;
}
