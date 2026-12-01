package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class JpaPublicBatchAdapterTest {
    @Test
    @SuppressWarnings("unchecked")
    void distanceRankIncludesEveryApprovedStoreBeyondTwoHundred() {
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Expression<Long> storeId = mock(Expression.class);
        CriteriaBuilder.SimpleCase<Long, Integer> rank = mock(CriteriaBuilder.SimpleCase.class);
        Expression<Integer> rankedExpression = mock(Expression.class);
        when(builder.<Long, Integer>selectCase(storeId)).thenReturn(rank);
        when(rank.when(any(Long.class), any(Integer.class))).thenReturn(rank);
        when(rank.otherwise(Integer.MAX_VALUE)).thenReturn(rankedExpression);
        List<Long> approvedStoreIds = LongStream.rangeClosed(1, 250).boxed().toList();

        Expression<Integer> result = JpaPublicBatchAdapter.distanceRank(builder, storeId, approvedStoreIds);

        assertSame(rankedExpression, result);
        verify(rank, times(250)).when(any(Long.class), any(Integer.class));
        verify(rank).when(250L, 249);
    }
}
