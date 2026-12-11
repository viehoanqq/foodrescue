import { useEffect, useMemo, useState } from 'react';
import { Alert, Button, Empty, Input, InputNumber, Pagination, Rate, Select, Slider, Space, Spin, Tag } from 'antd';
import { ArrowLeftOutlined, ClockCircleOutlined, EnvironmentOutlined, ShopOutlined, StarFilled } from '@ant-design/icons';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useAuth } from '../../auth/AuthProvider';
import { catalogApi } from '../../services/catalogApi';
import { storeApi } from '../../services/storeApi';
import { orderApi, notifyCartChanged } from '../../services/orderApi';
import { confirmDialog, toast } from '../../components/feedback';
import { money } from '../../demo/data';
import { formatReviewDateTime } from '../../utils/format';
import { resolveImageUrl } from '../../utils/imageUrl';
import { getPickupWindow } from '../../utils/pickupWindow';
import './batchCatalog.css';

function imageFor(batch, category) {
  return resolveImageUrl(batch.imageUrl || category?.imageUrl || '/category-meal.svg');
}

function discount(batch) {
  return batch.originalPrice > 0 ? Math.round((1 - batch.rescuePrice / batch.originalPrice) * 100) : 0;
}

function pickupInfo(batch) {
  const window = getPickupWindow(batch.pickupStart, batch.pickupEnd);
  if (!window) return 'Thời gian nhận hàng chưa được cập nhật';
  if (window.sameDay) return `Nhận ngày ${window.startDate}, ${window.startTime}–${window.endTime}`;
  return `Nhận từ ${window.start} đến ${window.end}`;
}

function PickupBadge({ batch }) {
  const window = getPickupWindow(batch.pickupStart, batch.pickupEnd);
  if (!window) return <span className="batch-pickup-badge">Chưa cập nhật khung giờ nhận</span>;
  return <span className="batch-pickup-badge">
    <strong>{window.sameDay
      ? `${window.startTime} – ${window.endTime}`
      : `${window.start} – ${window.end}`}</strong>
    {window.sameDay && <small>{window.startDate}</small>}
  </span>;
}

function formatStoreDistance(store) {
  const value = store?.distanceKm;
  if (value == null) return null;
  const distance = value < 1 ? `${Math.round(value * 1000)} m` : `${value.toFixed(1)} km`;
  const mode = store.distanceSource === 'OSRM' ? 'đường đi' : 'đường thẳng';
  const eta = store.travelMinutes == null ? '' : ` · khoảng ${Math.round(store.travelMinutes)} phút`;
  return `${distance} ${mode}${eta}`;
}

function BatchCard({ batch }) {
  const category = batch.category;
  const store = batch.store;
  const distance = formatStoreDistance(store);
  const soldOut = batch.status === 'SOLD_OUT' || batch.remainingQuantity < 1;
  return <article className={`batch-card${soldOut ? ' batch-card-sold-out' : ''}`}>
    <Link className="batch-card-image" to={`/batches/${batch.id}`}><img src={imageFor(batch, category)} alt={batch.title} />
      <span>Giảm {discount(batch)}%</span>{soldOut && <Tag color="red">Đã hết</Tag>}</Link>
    <div className="batch-card-body"><small>{category?.name || 'Túi giải cứu'}</small><Link to={`/batches/${batch.id}`}><h3>{batch.title}</h3></Link>
      <p><ShopOutlined /> {store?.name || `Cửa hàng #${batch.storeId}`}{distance && <span className="batch-card-distance"> · {distance}</span>}</p>
      <p><ClockCircleOutlined /> {pickupInfo(batch)}</p>
      <div className="batch-card-bottom"><span><strong>{money(batch.rescuePrice)}</strong><del>{money(batch.originalPrice)}</del></span>
        <Link className="batch-card-details" to={`/batches/${batch.id}`}>Xem túi</Link></div>
    </div>
  </article>;
}

export default function BatchCatalogPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [search, setSearch] = useState(params.get('q') || '');
  const [keyword, setKeyword] = useState(params.get('q') || '');
  const [categoryId, setCategoryId] = useState('ALL');
  const [sort, setSort] = useState('newest');
  const [categories, setCategories] = useState([]);
  const [categoryError, setCategoryError] = useState('');
  const [minPrice, setMinPrice] = useState(null);
  const [maxPrice, setMaxPrice] = useState(null);
  const [radiusKm, setRadiusKm] = useState('ALL');
  const [manualLocation, setManualLocation] = useState(null);
  const [page, setPage] = useState(0);
  const [resultState, setResultState] = useState({
    key: null, data: { content: [], totalElements: 0, totalPages: 0 }, error: '',
  });
  const profileLocation = useMemo(() => {
    if (user?.latitude == null || user?.longitude == null) return null;
    const lat = Number(user.latitude);
    const lon = Number(user.longitude);
    return Number.isFinite(lat) && Number.isFinite(lon) ? { lat, lon } : null;
  }, [user?.latitude, user?.longitude]);
  const location = manualLocation || profileLocation;

  const query = useMemo(() => {
    const value = { page, size: 12, sort };
    if (keyword) value.keyword = keyword;
    if (categoryId !== 'ALL') value.categoryId = categoryId;
    if (minPrice != null) value.minPrice = minPrice;
    if (maxPrice != null) value.maxPrice = maxPrice;
    if (location) {
      value.lat = location.lat;
      value.lon = location.lon;
      if (radiusKm !== 'ALL') value.radiusKm = radiusKm;
    }
    return value;
  }, [categoryId, keyword, location, maxPrice, minPrice, page, radiusKm, sort]);
  const queryKey = JSON.stringify(query);
  const result = resultState.data;
  const loading = resultState.key !== queryKey;
  const error = resultState.key === queryKey ? resultState.error : categoryError;

  useEffect(() => {
    let active = true;
    catalogApi.publicCategories()
      .then(data => { if (active) setCategories(data); })
      .catch(failure => { if (active) setCategoryError(failure.message); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    let active = true;
    catalogApi.publicBatches(query)
      .then(data => {
        if (active) setResultState({ key: queryKey, data, error: '' });
      })
      .catch(failure => {
        if (active) setResultState({
          key: queryKey, data: { content: [], totalElements: 0, totalPages: 0 }, error: failure.message,
        });
      });
    return () => { active = false; };
  }, [query, queryKey]);

  const rows = result.content || [];

  useEffect(() => {
    const timer = window.setTimeout(() => {
      const nextKeyword = search.trim();
      if (nextKeyword !== keyword) {
        setKeyword(nextKeyword);
        setPage(0);
      }
    }, 300);
    return () => window.clearTimeout(timer);
  }, [search, keyword]);

  function selectRadius(value) {
    if (value !== 'ALL' && !user?.address?.trim()) {
      confirmDialog({
        title: 'Cần địa chỉ để lọc theo khoảng cách',
        content: 'Hãy nhập địa chỉ và vị trí trong hồ sơ để tìm các cửa hàng gần bạn.',
        okText: 'Nhập địa chỉ', cancelText: 'Để sau', tone: 'info',
        onOk: () => navigate('/me/address'),
      });
      return;
    }
    if (value !== 'ALL' && !location) {
      if (!navigator.geolocation) {
        toast.warning('Địa chỉ đã có nhưng chưa có tọa độ. Hãy bổ sung vị trí tại trang địa chỉ.');
        return;
      }
      navigator.geolocation.getCurrentPosition(({ coords }) => {
        setManualLocation({ lat: coords.latitude, lon: coords.longitude });
        setRadiusKm(value);
        setPage(0);
      }, () => toast.warning('Không lấy được vị trí hiện tại. Hãy bổ sung tọa độ trong trang địa chỉ.'));
      return;
    }
    setRadiusKm(value);
    setPage(0);
  }

  return <main className="batch-page"><div className="batch-page-intro"><span>TÚI GIẢI CỨU</span><h1>Tìm món ngon gần bạn</h1><p>Thực phẩm còn tốt từ các cửa hàng đối tác, với giá dễ chịu hơn mỗi ngày.</p></div>
    <div className="batch-filters"><Input.Search className="batch-search-filter" placeholder="Tìm túi, cửa hàng hoặc danh mục" allowClear value={search}
        onChange={event => setSearch(event.target.value)} />
      <Select className="batch-category-filter" aria-label="Danh mục" value={categoryId} onChange={value => { setCategoryId(value); setPage(0); }}
        options={[{ value: 'ALL', label: 'Tất cả danh mục' }, ...categories.map(row => ({ value: row.id, label: row.name }))]} />
      <Select className="batch-sort-filter" aria-label="Sắp xếp" value={sort} onChange={value => { setSort(value); setPage(0); }} options={[
        { value: 'newest', label: 'Mới đăng' }, { value: 'price_asc', label: 'Giá thấp trước' },
        { value: 'price_desc', label: 'Giá cao trước' }, { value: 'discount_desc', label: 'Giảm nhiều nhất' },
        { value: 'ending_soon', label: 'Sắp hết giờ' },
        ...(location ? [{ value: 'distance', label: 'Gần tôi nhất' }] : [])]} />
      <Select className="batch-radius-filter" aria-label="Phạm vi tìm kiếm theo đường thẳng" value={radiusKm}
        onChange={selectRadius}
        options={[{ value: 'ALL', label: 'Mọi khoảng cách' }, ...[1, 3, 5, 10].map(value => ({ value, label: `${value} km (đường thẳng)` }))]} />
      <div className="batch-price-slider">
        <div className="batch-price-fields">
          <label>Giá từ<InputNumber min={0} max={500000} value={minPrice} placeholder="Thấp nhất" onChange={value => { setMinPrice(value); setPage(0); }} /></label>
          <label>Đến giá<InputNumber min={0} max={500000} value={maxPrice} placeholder="Cao nhất" onChange={value => { setMaxPrice(value); setPage(0); }} /></label>
        </div>
        <div className="batch-price-summary"><span>Khoảng giá</span><small>{money(minPrice ?? 0)} – {maxPrice == null ? 'Không giới hạn' : money(maxPrice)}</small></div>
        <Slider range min={0} max={500000} step={10000} value={[minPrice ?? 0, maxPrice ?? 500000]}
          onChange={([minimum, maximum]) => { setMinPrice(minimum || null); setMaxPrice(maximum === 500000 ? null : maximum); setPage(0); }} />
      </div>
    </div>
    <div className="batch-result"><span>{result.totalElements || 0} túi trong khu vực bán</span>
      {user && !location && <Link to="/me/address">Lưu địa chỉ để lọc theo khoảng cách</Link>}</div>
    {error && <Alert type="error" showIcon message={error} style={{ marginBottom: 16 }} />}
    {loading ? <div className="batch-loading"><Spin size="large" /></div>
      : rows.length ? <><div className="batch-grid">{rows.map(batch => <BatchCard key={batch.id} batch={batch} />)}</div>
          <div className="batch-pagination">
            <Pagination current={page + 1} pageSize={12} total={result.totalElements} showSizeChanger={false}
              onChange={current => setPage(current - 1)} />
          </div></>
        : <Empty description="Không tìm thấy túi phù hợp" />}
  </main>;
}

export function BatchDetailPage() {
  const navigate = useNavigate();
  const [adding, setAdding] = useState(false);
  const { batchId } = useParams();
  const { user } = useAuth();
  const [batchState, setBatchState] = useState({ id: null, batch: null, error: '' });
  const [extraState, setExtraState] = useState({
    batchId: null, reviews: [], reviewTotalElements: 0, related: [], error: '',
  });
  const [reviewExpansion, setReviewExpansion] = useState({
    batchId: null, loading: false, expanded: false, error: '',
  });
  const location = useMemo(() => {
    if (user?.latitude == null || user?.longitude == null) return {};
    const lat = Number(user.latitude);
    const lon = Number(user.longitude);
    return Number.isFinite(lat) && Number.isFinite(lon) ? { lat, lon } : {};
  }, [user?.latitude, user?.longitude]);
  const currentId = String(batchId);
  const batch = batchState.id === currentId ? batchState.batch : null;
  const loading = batchState.id !== currentId;
  const error = batchState.id === currentId ? batchState.error : '';
  const reviews = extraState.batchId === batch?.id ? extraState.reviews : [];
  const reviewTotalElements = extraState.batchId === batch?.id ? extraState.reviewTotalElements : 0;
  const currentReviewExpansion = reviewExpansion.batchId === batch?.id
    ? reviewExpansion
    : { loading: false, expanded: false, error: '' };
  const related = extraState.batchId === batch?.id ? extraState.related : [];
  const relatedError = extraState.batchId === batch?.id ? extraState.error : '';

  useEffect(() => {
    let active = true;
    catalogApi.publicBatch(batchId, location)
      .then(value => { if (active) setBatchState({ id: currentId, batch: value, error: '' }); })
      .catch(failure => { if (active) setBatchState({ id: currentId, batch: null, error: failure.message }); });
    return () => { active = false; };
  }, [batchId, currentId, location]);

  useEffect(() => {
    if (!batch) return undefined;
    let active = true;
    Promise.all([
      storeApi.reviews(batch.storeId, { page: 0, size: 4 })
        .then(value => ({
          content: value.content || [],
          totalElements: Number(value.totalElements) || 0,
          error: '',
        }))
        .catch(failure => ({ content: [], totalElements: 0, error: failure.message })),
      catalogApi.publicBatches({ storeId: batch.storeId, page: 0, size: 5, sort: 'newest' })
        .then(value => ({ content: (value.content || []).filter(row => row.id !== batch.id).slice(0, 4), error: '' }))
        .catch(failure => ({ content: [], error: failure.message })),
    ]).then(([reviewResult, batchResult]) => {
      if (!active) return;
      setExtraState({
        batchId: batch.id,
        reviews: reviewResult.content,
        reviewTotalElements: reviewResult.totalElements,
        related: batchResult.content,
        error: [reviewResult.error, batchResult.error].filter(Boolean).join('; '),
      });
    });
    return () => { active = false; };
  }, [batch]);

  async function showAllReviews() {
    if (!batch || currentReviewExpansion.loading) return;
    const targetBatchId = batch.id;
    setReviewExpansion({ batchId: targetBatchId, loading: true, expanded: false, error: '' });
    try {
      const firstPage = await storeApi.reviews(batch.storeId, { page: 0, size: 100 });
      const totalPages = Math.max(1, Number(firstPage.totalPages) || 1);
      const remainingPages = await Promise.all(
        Array.from({ length: totalPages - 1 }, (_, index) =>
          storeApi.reviews(batch.storeId, { page: index + 1, size: 100 })),
      );
      const allReviews = [firstPage, ...remainingPages].flatMap(page => page.content || []);
      setExtraState(state => state.batchId === targetBatchId
        ? { ...state, reviews: allReviews, reviewTotalElements: Number(firstPage.totalElements) || allReviews.length }
        : state);
      setReviewExpansion({ batchId: targetBatchId, loading: false, expanded: true, error: '' });
    } catch (failure) {
      setReviewExpansion({
        batchId: targetBatchId,
        loading: false,
        expanded: false,
        error: failure.message || 'Không thể tải đầy đủ đánh giá',
      });
    }
  }

  async function addToCart() {
    if (!user) { navigate('/login', { state: { from: { pathname: `/batches/${batchId}` } } }); return; }
    if (user.role !== 'CUSTOMER' || adding) return;
    setAdding(true);
    try {
      await orderApi.addItem(Number(batchId), 1);
      notifyCartChanged();
      toast.success('Đã thêm túi vào giỏ hàng');
    } catch (failure) { toast.error(failure.message); }
    finally { setAdding(false); }
  }

  async function buyNow() {
    if (!user) { navigate('/login', { state: { from: { pathname: `/batches/${batchId}` } } }); return; }
    if (user.role !== 'CUSTOMER' || adding) return;
    setAdding(true);
    try {
      await orderApi.addItem(Number(batchId), 1);
      notifyCartChanged();
      navigate('/customer/checkout');
    } catch (failure) { toast.error(failure.message); }
    finally { setAdding(false); }
  }

  if (loading) return <main className="batch-page"><div className="batch-loading"><Spin size="large" /></div></main>;
  if (error || !batch) return <main className="batch-page"><Alert type="error" showIcon message={error || 'Không tìm thấy túi đang bán'} />
    <Link to="/batches">Về danh sách túi</Link></main>;
  const store = batch.store;
  const category = batch.category;
  const rating = Number(store?.rating ?? 0).toFixed(1);
  const distance = formatStoreDistance(store);
  const soldOut = batch.status === 'SOLD_OUT' || batch.remainingQuantity < 1;

  return <main className="batch-page batch-detail-page"><Link className="batch-back" to="/batches"><ArrowLeftOutlined /> Tất cả túi giải cứu</Link>
    {relatedError && <Alert type="warning" showIcon message={`Một số thông tin cửa hàng chưa tải được: ${relatedError}`} style={{ marginBottom: 16 }} />}
    <section className="batch-detail-hero"><div className="batch-detail-gallery"><img src={imageFor(batch, category)} alt={batch.title} />
      <span>Giảm {discount(batch)}%</span></div>
      <div className="batch-detail-info"><div className="batch-detail-label"><Tag color={soldOut ? 'red' : 'green'}>{soldOut ? 'Đã hết' : category?.name || 'Đang bán'}</Tag></div>
        <h1>{batch.title}</h1><div className="batch-detail-store-line"><Link className="batch-detail-store" to={`/stores/${batch.storeId}`}><ShopOutlined /> {store?.name || `Cửa hàng #${batch.storeId}`}</Link></div>
        <div className="batch-detail-rating"><StarFilled /> <strong>{rating}</strong><span>{store?.reviewCount ?? reviews.length} đánh giá cửa hàng</span></div>
        <div className="batch-detail-price"><strong>{money(batch.rescuePrice)}</strong><del>{money(batch.originalPrice)}</del></div>
        <p className="batch-detail-description">{batch.description || `Túi ${category?.name?.toLocaleLowerCase('vi-VN') || 'thực phẩm'} còn tốt từ ${store?.name || 'cửa hàng'}. Nội dung túi có thể thay đổi theo thực phẩm trong ngày.`}</p>
        <div className="batch-detail-facts"><div><ClockCircleOutlined /><span><b>Khung giờ nhận</b><PickupBadge batch={batch} /></span></div>
          <div><EnvironmentOutlined /><span><b>Nhận tại cửa hàng</b>{store?.address || 'Xem địa chỉ cửa hàng'}{distance && <small className="batch-store-distance"><EnvironmentOutlined /> {distance} từ bạn</small>}</span></div>
          <div><ShopOutlined /><span><b>Số lượng còn</b>{batch.remainingQuantity} / {batch.quantity} túi</span></div></div>
        {soldOut && <p className="batch-unavailable">Túi đã hết, hiện không thể đặt thêm.</p>}
        {(!user || user.role === 'CUSTOMER') && <Space wrap className="batch-detail-actions">
          <Button className="batch-add-cart" size="large" loading={adding} disabled={soldOut || batch.status !== 'AVAILABLE'} onClick={addToCart}>
            {user ? 'Thêm vào giỏ hàng' : 'Đăng nhập để đặt túi'}
          </Button><Button type="primary" className="batch-buy-now" size="large" loading={adding} disabled={soldOut || batch.status !== 'AVAILABLE'} onClick={buyNow}>Mua ngay</Button>
        </Space>}
      </div></section>
    <section className="batch-detail-section"><div className="batch-section-head"><div><span>TRẢI NGHIỆM KHÁCH HÀNG</span><h2>Đánh giá cửa hàng</h2></div><Link to={`/stores/${batch.storeId}`}>Xem cửa hàng</Link></div>
      {reviews.length > 0 && <div className="batch-review-list">{reviews.map(review => <article key={review.id}>
        <div><Rate disabled value={review.rating} /><span>{review.createdAt ? formatReviewDateTime(review.createdAt) : `Đơn #${review.orderId}`}</span></div>
        <p>{review.comment || 'Khách hàng đã đánh giá cửa hàng.'}</p><small>Đơn #{review.orderId}</small>
      </article>)}</div>}
      {reviews.length === 0 && <Empty description="Cửa hàng chưa có đánh giá" />}
      {currentReviewExpansion.error && <Alert type="error" showIcon message={currentReviewExpansion.error} style={{ marginTop: 16 }} />}
      {!currentReviewExpansion.expanded && reviews.length < reviewTotalElements && <div className="batch-review-more">
        <Button loading={currentReviewExpansion.loading} onClick={showAllReviews}>Xem thêm</Button>
      </div>}
    </section>
    <section className="batch-detail-section"><div className="batch-section-head"><div><span>TỪ CÙNG CỬA HÀNG</span><h2>Túi khác của {store?.name || 'cửa hàng'}</h2></div><Link to={`/stores/${batch.storeId}`}>Xem cửa hàng</Link></div>
      {related.length > 0 && <div className="batch-grid">{related.map(row => <BatchCard key={row.id} batch={row} />)}</div>}
      {related.length === 0 && <Empty description="Chưa có túi khác đang bán" />}
    </section>
  </main>;
}
