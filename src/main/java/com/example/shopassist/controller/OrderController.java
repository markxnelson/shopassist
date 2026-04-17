package com.example.shopassist.controller;

import com.example.shopassist.dto.OrderResponse;
import com.example.shopassist.repository.CustomerOrderRepository;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final CustomerOrderRepository customerOrderRepository;

    public OrderController(CustomerOrderRepository customerOrderRepository) {
        this.customerOrderRepository = customerOrderRepository;
    }

    @GetMapping
    public List<OrderResponse> getOrders() {
        return customerOrderRepository.findAll(Sort.by("orderId"))
                .stream()
                .map(OrderResponse::from)
                .toList();
    }
}
