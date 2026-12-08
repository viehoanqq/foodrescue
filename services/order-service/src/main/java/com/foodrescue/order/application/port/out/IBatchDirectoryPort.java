package com.foodrescue.order.application.port.out;

import java.util.List;
import java.util.Map;

public interface IBatchDirectoryPort {
    Map<Long, BatchDetails> findDetails(List<Long> batchIds);

    record BatchDetails(String title, String imageUrl) {}
}
