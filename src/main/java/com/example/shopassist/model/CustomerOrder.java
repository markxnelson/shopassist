package com.example.shopassist.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "CUSTOMER_ORDER")
public class CustomerOrder {

    @Id
    @Column(name = "ORDER_ID", nullable = false, updatable = false, length = 40)
    private String orderId;

    @Column(name = "PRODUCT_NAME", nullable = false, length = 200)
    private String productName;

    @Column(name = "QUANTITY", nullable = false)
    private Integer quantity;

    @Column(name = "TOTAL_AMOUNT", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "PURCHASE_DATE", nullable = false)
    private LocalDate purchaseDate;

    @Column(name = "SHIPPING_ADDRESS", nullable = false, length = 500)
    private String shippingAddress;

    protected CustomerOrder() {
    }

    public CustomerOrder(
            String orderId,
            String productName,
            Integer quantity,
            BigDecimal totalAmount,
            OrderStatus status,
            LocalDate purchaseDate,
            String shippingAddress
    ) {
        this.orderId = orderId;
        this.productName = productName;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.status = status;
        this.purchaseDate = purchaseDate;
        this.shippingAddress = shippingAddress;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getProductName() {
        return productName;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void markPreparingReturn() {
        this.status = OrderStatus.PREPARING_RETURN;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }
}
