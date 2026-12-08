package com.foodrescue.order.application.port.out;

public interface IPaymentDirectoryPort {
    String findPaymentMethod(Long orderId);
}
