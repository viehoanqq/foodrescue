package com.foodrescue.catalog.application.usecase;

import com.foodrescue.catalog.application.port.out.ICategoryRepository;
import com.foodrescue.catalog.application.port.out.IPublicBatchRepository;
import com.foodrescue.catalog.application.port.out.IRouteDistancePort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.CatalogStoreSummary;
import com.foodrescue.catalog.domain.model.Category;
import com.foodrescue.catalog.domain.model.RescueBatch;
import com.foodrescue.catalog.domain.model.RouteMetrics;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicBatchUseCase {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> SORTS = Set.of("newest", "price_asc", "price_desc",
            "ending_soon", "discount_desc", "distance");

    private final IPublicBatchRepository batches;
    private final ICategoryRepository categories;
    private final IStoreProjectionRepository projections;
    private final IRouteDistancePort routes;

    public PublicBatchUseCase(IPublicBatchRepository batches, ICategoryRepository categories,
            IStoreProjectionRepository projections, IRouteDistancePort routes) {
        this.batches = batches;
        this.categories = categories;
        this.projections = projections;
        this.routes = routes;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Page<PublicBatchView> search(PublicBatchFilter filter, Pageable pageable) {
        validate(filter, pageable);
        List<CatalogStoreSummary> approvedStores = projections.findApproved().stream()
                .filter(this::hasPublicProfile)
                .map(store -> toSummary(store, filter.latitude(), filter.longitude()))
                .filter(store -> filter.storeId() == null || filter.storeId().equals(store.id()))
                .filter(store -> filter.radiusKm() == null || store.distanceKm() != null
                        && BigDecimal.valueOf(store.distanceKm()).compareTo(filter.radiusKm()) <= 0)
                .toList();
        if (approvedStores.isEmpty()) return Page.empty(pageable);

        String keyword = cleanKeyword(filter.keyword());
        // sort=distance: thứ tự approvedStoreIds chính là thứ tự gần -> xa để adapter xếp túi theo cửa hàng.
        List<CatalogStoreSummary> rankedStores = "distance".equals(filter.sort())
                ? approvedStores.stream().sorted(Comparator
                        .comparing(CatalogStoreSummary::distanceKm, Comparator.nullsLast(Comparator.<Double>naturalOrder()))
                        .thenComparing(CatalogStoreSummary::id)).toList()
                : approvedStores;
        List<Long> approvedStoreIds = rankedStores.stream().map(CatalogStoreSummary::id).toList();
        List<Long> storeNameMatches = keyword == null ? List.of() : approvedStores.stream()
                .filter(store -> store.name().toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT)))
                .map(CatalogStoreSummary::id).toList();
        Page<RescueBatch> result = batches.search(approvedStoreIds, storeNameMatches, filter.storeId(),
                filter.categoryId(), keyword, filter.minPrice(), filter.maxPrice(),
                filter.pickupStartAfter(), filter.pickupEndBefore(), LocalDateTime.now(VIETNAM),
                filter.sort(), pageable);
        return mapPage(result, approvedStores, filter.latitude(), filter.longitude());
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public PublicBatchView get(Long batchId, BigDecimal latitude, BigDecimal longitude) {
        validateLocation(latitude, longitude, null);
        if (batchId == null || batchId < 1) throw invalid("batchId phải lớn hơn 0");
        LocalDateTime now = LocalDateTime.now(VIETNAM);
        RescueBatch batch = batches.findById(batchId).filter(row -> isPublic(row, now))
                .orElseThrow(this::notFound);
        CatalogStoreSummary store = projections.findByStoreId(batch.storeId())
                .filter(CatalogStore::approved).filter(this::hasPublicProfile)
                .map(value -> toSummary(value, latitude, longitude))
                .orElseThrow(this::notFound);
        Category category = categories.findAllByStore(batch.storeId()).stream()
                .filter(row -> row.id().equals(batch.categoryId())).findFirst().orElse(null);
        Map<Long, RouteMetrics> route = latitude == null ? Map.of()
                : routes.findRoutes(latitude, longitude, List.of(store));
        return new PublicBatchView(batch, category, store, route.get(store.id()));
    }

    private Page<PublicBatchView> mapPage(Page<RescueBatch> result, List<CatalogStoreSummary> approvedStores,
            BigDecimal latitude, BigDecimal longitude) {
        Map<Long, CatalogStoreSummary> storeById = approvedStores.stream().collect(
                Collectors.toMap(CatalogStoreSummary::id, Function.identity()));
        List<Long> storeIds = result.getContent().stream().map(RescueBatch::storeId).distinct().toList();
        Map<Long, Category> categoryById = categories.findAllByStores(storeIds).stream().collect(
                Collectors.toMap(Category::id, Function.identity()));
        List<CatalogStoreSummary> pageStores = storeIds.stream().map(storeById::get)
                .filter(java.util.Objects::nonNull).toList();
        Map<Long, RouteMetrics> routeByStore = latitude == null ? Map.of()
                : routes.findRoutes(latitude, longitude, pageStores);
        List<PublicBatchView> content = result.getContent().stream().map(batch ->
                new PublicBatchView(batch, categoryById.get(batch.categoryId()), storeById.get(batch.storeId()),
                        routeByStore.get(batch.storeId())))
                .toList();
        return new PageImpl<>(content, result.getPageable(), result.getTotalElements());
    }

    private void validate(PublicBatchFilter filter, Pageable pageable) {
        if (filter == null) throw invalid("Bộ lọc không hợp lệ");
        if (filter.storeId() != null && filter.storeId() < 1) throw invalid("storeId phải lớn hơn 0");
        if (filter.categoryId() != null && filter.categoryId() < 1) throw invalid("categoryId phải lớn hơn 0");
        if (filter.minPrice() != null && filter.minPrice().signum() < 0) throw invalid("minPrice không hợp lệ");
        if (filter.maxPrice() != null && filter.maxPrice().signum() < 0) throw invalid("maxPrice không hợp lệ");
        if (filter.minPrice() != null && filter.maxPrice() != null
                && filter.minPrice().compareTo(filter.maxPrice()) > 0) {
            throw invalid("minPrice không được lớn hơn maxPrice");
        }
        if (filter.pickupStartAfter() != null && filter.pickupEndBefore() != null
                && filter.pickupStartAfter().isAfter(filter.pickupEndBefore())) {
            throw invalid("Khoảng thời gian lọc không hợp lệ");
        }
        validateLocation(filter.latitude(), filter.longitude(), filter.radiusKm());
        if (pageable == null || pageable.getPageNumber() < 0 || pageable.getPageSize() < 1
                || pageable.getPageSize() > 100) throw invalid("Trang hoặc kích thước trang không hợp lệ");
        if (!SORTS.contains(filter.sort())) throw invalid("sort không được hỗ trợ");
        if ("distance".equals(filter.sort()) && filter.latitude() == null) {
            throw invalid("sort=distance cần truyền lat và lon");
        }
        cleanKeyword(filter.keyword());
    }

    private void validateLocation(BigDecimal latitude, BigDecimal longitude, BigDecimal radiusKm) {
        if ((latitude == null) != (longitude == null)) throw invalid("Cần truyền cả lat và lon");
        if (latitude != null && (latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(BigDecimal.valueOf(90)) > 0
                || longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(BigDecimal.valueOf(180)) > 0)) throw invalid("Tọa độ không hợp lệ");
        if (radiusKm != null && (latitude == null || radiusKm.signum() <= 0
                || radiusKm.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw invalid("Bán kính cần tọa độ và phải lớn hơn 0, không quá 100 km");
        }
    }

    private String cleanKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) return null;
        String value = keyword.trim();
        if (value.length() > 100) throw invalid("keyword tối đa 100 ký tự");
        return value;
    }

    private boolean isPublic(RescueBatch batch, LocalDateTime now) {
        return !batch.deleted() && batch.pickupEnd().isAfter(now)
                && batch.status() != null && batch.status().isPubliclyVisible(batch.remainingQuantity());
    }

    private Double distanceKm(BigDecimal latitude, BigDecimal longitude, BigDecimal storeLatitude,
            BigDecimal storeLongitude) {
        if (latitude == null || longitude == null || storeLatitude == null || storeLongitude == null) return null;
        double lat1 = Math.toRadians(latitude.doubleValue());
        double lat2 = Math.toRadians(storeLatitude.doubleValue());
        double deltaLat = lat2 - lat1;
        double deltaLon = Math.toRadians(storeLongitude.doubleValue() - longitude.doubleValue());
        double value = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
        double haversine = Math.max(0, Math.min(1, value));
        return 6371 * 2 * Math.atan2(Math.sqrt(haversine), Math.sqrt(1 - haversine));
    }

    private CatalogStoreSummary toSummary(CatalogStore store, BigDecimal latitude, BigDecimal longitude) {
        return new CatalogStoreSummary(store.storeId(), store.name(), store.description(), store.phone(),
                store.address(), store.imageUrl(), store.latitude(), store.longitude(), store.rating(),
                store.reviewCount(), distanceKm(latitude, longitude, store.latitude(), store.longitude()),
                store.openTime(), store.closeTime());
    }

    private boolean hasPublicProfile(CatalogStore store) {
        return store.name() != null && store.phone() != null && store.address() != null
                && store.latitude() != null && store.longitude() != null;
    }

    private CatalogException notFound() {
        return CatalogException.notFound("BATCH_NOT_FOUND", "Không tìm thấy túi đang bán");
    }

    private CatalogException invalid(String message) {
        return CatalogException.badRequest("VALIDATION_ERROR", message);
    }
}
