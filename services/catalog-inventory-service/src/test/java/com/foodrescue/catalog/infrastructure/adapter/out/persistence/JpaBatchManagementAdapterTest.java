package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.catalog.domain.model.RescueBatch;
import com.foodrescue.catalog.domain.model.enums.BatchStatus;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.RescueBatchEntity;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

class JpaBatchManagementAdapterTest {
    private final ISpringDataRescueBatchRepository batches = mock(ISpringDataRescueBatchRepository.class);
    private final ISpringDataCategoryRepository categories = mock(ISpringDataCategoryRepository.class);
    private final ISpringDataStockMovementRepository movements = mock(ISpringDataStockMovementRepository.class);
    private final ISpringDataStockReservationItemRepository reservationItems =
            mock(ISpringDataStockReservationItemRepository.class);
    private final JpaBatchManagementAdapter adapter =
            new JpaBatchManagementAdapter(batches, categories, movements, reservationItems);

    @Test
    @SuppressWarnings("unchecked")
    void findByStoreWithNullFiltersOmitsOptionalPredicatesAndSortsNewestFirst() {
        when(batches.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<RescueBatch> page = adapter.findByStore(7L, null, "   ", PageRequest.of(1, 20));
        assertEquals(0, page.getTotalElements());

        ArgumentCaptor<Specification<RescueBatchEntity>> specCaptor = ArgumentCaptor.forClass(Specification.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(batches).findAll(specCaptor.capture(), pageableCaptor.capture());

        Pageable sorted = pageableCaptor.getValue();
        assertEquals(1, sorted.getPageNumber());
        assertEquals(20, sorted.getPageSize());
        assertEquals(Sort.Direction.DESC, sorted.getSort().getOrderFor("createdAt").getDirection());
        assertEquals(Sort.Direction.DESC, sorted.getSort().getOrderFor("id").getDirection());

        Root<RescueBatchEntity> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Path<Object> storePath = mock(Path.class);
        Predicate storePredicate = mock(Predicate.class);
        when(root.get("storeId")).thenReturn(storePath);
        when(builder.equal(storePath, 7L)).thenReturn(storePredicate);
        when(builder.and(any(Predicate[].class))).thenReturn(storePredicate);

        specCaptor.getValue().toPredicate(root, query, builder);

        verify(builder).equal(storePath, 7L);
        verify(builder, never()).lower(any());
        verify(builder, never()).like(any(), any(String.class), eq('\\'));
        verify(root, never()).get("status");
    }

    @Test
    @SuppressWarnings("unchecked")
    void storeBatchSpecAppliesStatusAndEscapesLikeWildcards() {
        Root<RescueBatchEntity> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Path<Object> storePath = mock(Path.class);
        Path<Object> statusPath = mock(Path.class);
        Path<String> titlePath = mock(Path.class);
        Expression<String> loweredTitle = mock(Expression.class);
        Predicate p1 = mock(Predicate.class);
        Predicate p2 = mock(Predicate.class);
        Predicate p3 = mock(Predicate.class);

        when(root.get("storeId")).thenReturn(storePath);
        when(root.get("status")).thenReturn(statusPath);
        when(root.<String>get("title")).thenReturn(titlePath);
        when(builder.equal(storePath, 3L)).thenReturn(p1);
        when(builder.equal(statusPath, BatchStatus.AVAILABLE)).thenReturn(p2);
        when(builder.lower(titlePath)).thenReturn(loweredTitle);
        when(builder.like(loweredTitle, "%bánh\\_50\\%%", '\\')).thenReturn(p3);
        when(builder.and(any(Predicate[].class))).thenReturn(p1);

        JpaBatchManagementAdapter.storeBatchSpec(3L, BatchStatus.AVAILABLE, " Bánh_50% ")
                .toPredicate(root, query, builder);

        verify(builder).equal(storePath, 3L);
        verify(builder).equal(statusPath, BatchStatus.AVAILABLE);
        verify(builder).like(loweredTitle, "%bánh\\_50\\%%", '\\');
    }
}
