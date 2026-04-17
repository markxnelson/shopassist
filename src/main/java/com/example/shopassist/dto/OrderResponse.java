package com.example.shopassist.dto;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OrderResponse(
        String orderId,
        String productName,
        Integer quantity,
        BigDecimal totalAmount,
        OrderStatus status,
        LocalDate purchaseDate,
        String shippingAddress
) {

    public static OrderResponse from(CustomerOrder order) {
        return new OrderResponse(
                order.getOrderId(),
                order.getProductName(),
                order.getQuantity(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getPurchaseDate(),
                order.getShippingAddress()
        );
    }
}
