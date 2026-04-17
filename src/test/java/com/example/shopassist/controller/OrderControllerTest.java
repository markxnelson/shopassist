package com.example.shopassist.controller;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.repository.CustomerOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderControllerTest {

    private MockMvc mockMvc;
    private CustomerOrderRepository customerOrderRepository;

    @BeforeEach
    void setUp() {
        customerOrderRepository = mock(CustomerOrderRepository.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new OrderController(customerOrderRepository))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void getOrdersReturnsMappedOrderResponses() throws Exception {
        when(customerOrderRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(new CustomerOrder(
                        "ORD-1001",
                        "Wireless Earbuds",
                        1,
                        new BigDecimal("129.99"),
                        OrderStatus.DELIVERED,
                        LocalDate.of(2026, 4, 3),
                        "1847 Willow Creek Lane, Columbus, OH 43215"
                )));

        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].orderId").value("ORD-1001"))
                .andExpect(jsonPath("$[0].status").value("DELIVERED"))
                .andExpect(jsonPath("$[0].shippingAddress").value("1847 Willow Creek Lane, Columbus, OH 43215"));
    }
}
