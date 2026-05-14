package com.example.shopassist.seed;

import com.example.shopassist.model.CustomerOrder;
import com.example.shopassist.model.OrderStatus;
import com.example.shopassist.repository.CustomerOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;
import jakarta.jms.Message;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataSeeder.class);

    private final CustomerOrderRepository customerOrderRepository;
    private final VectorStore vectorStore;
    private final JmsTemplate jmsTemplate;
    private final String queueName;

    public DataSeeder(
            CustomerOrderRepository customerOrderRepository,
            VectorStore vectorStore,
            JmsTemplate jmsTemplate,
            @Value("${app.workflow.queue-name}") String queueName
    ) {
        this.customerOrderRepository = customerOrderRepository;
        this.vectorStore = vectorStore;
        this.jmsTemplate = jmsTemplate;
        this.queueName = queueName;
    }

    @Override
    public void run(ApplicationArguments args) {
        drainWorkflowQueue();
        int seededOrders = seedOrders();
        int seededPolicies = seedPolicies();

        logger.info(
                "Seed data ready: ordersSeeded={}, policyDocuments={}",
                seededOrders,
                seededPolicies
        );
    }

    private void drainWorkflowQueue() {
        Message message;
        while ((message = jmsTemplate.receive(queueName)) != null) {
            logger.info("Drained stale workflow event from {} on startup", queueName);
        }
    }

    private int seedOrders() {
        List<CustomerOrder> orders = seededOrders();
        for (CustomerOrder order : orders) {
            customerOrderRepository.save(order);
        }

        return orders.size();
    }

    private int seedPolicies() {
        List<Document> policyDocuments = seededPolicies();
        vectorStore.add(policyDocuments);
        return policyDocuments.size();
    }

    private List<CustomerOrder> seededOrders() {
        LocalDate today = LocalDate.now();
        return List.of(
                new CustomerOrder(
                        "ORD-1001",
                        "Wireless Earbuds",
                        1,
                        new BigDecimal("129.99"),
                        OrderStatus.DELIVERED,
                        today.minusDays(10),
                        "1847 Willow Creek Lane, Columbus, OH 43215"
                ),
                new CustomerOrder(
                        "ORD-1002",
                        "Mechanical Keyboard",
                        1,
                        new BigDecimal("149.99"),
                        OrderStatus.SHIPPED,
                        today.minusDays(5),
                        "92 Harbor Point Drive, Boston, MA 02110"
                ),
                new CustomerOrder(
                        "ORD-1003",
                        "USB-C Dock",
                        1,
                        new BigDecimal("89.99"),
                        OrderStatus.DELIVERED,
                        today.minusDays(45),
                        "711 Pine Meadow Court, Denver, CO 80205"
                ),
                new CustomerOrder(
                        "ORD-1004",
                        "4K Monitor",
                        1,
                        new BigDecimal("399.99"),
                        OrderStatus.PROCESSING,
                        today.minusDays(2),
                        "2556 North Maple Street, Raleigh, NC 27603"
                )
        );
    }

    private List<Document> seededPolicies() {
        return List.of(
                policyDocument(
                        "POL-RETURN-30",
                        """
                                POL-RETURN-30: Standard returns are accepted within 30 calendar days of the recorded delivery date. Items should be returned in the original packaging with the major accessories, cables, inserts, and manuals whenever possible so the warehouse team can complete inspection without delay. Returns may be refused if the product shows obvious misuse, accidental damage, liquid exposure, or missing core components that prevent resale or verification. After the returned item is received, ShopAssist support should wait for warehouse inspection before confirming approval. Customers should be told that approval is based on the condition of the returned item when it arrives back at the warehouse.
                                """
                ),
                policyDocument(
                        "POL-DAMAGE-01",
                        """
                                POL-DAMAGE-01: Items that arrive damaged should be reported within 7 calendar days of delivery. The customer should provide the order number, a brief description of the issue, and photos of the product and shipping box when available so support can verify shipping damage quickly. Verified shipping damage qualifies for a replacement or refund at no additional cost to the customer. If replacement inventory is unavailable, support should offer a refund instead of leaving the customer waiting without a resolution path.
                                """
                ),
                policyDocument(
                        "POL-SHIP-DELAY",
                        """
                                POL-SHIP-DELAY: If an order remains in transit after the latest estimated delivery date, the customer may contact support for a delivery-status review. Support should first confirm the shipping address and carrier tracking details before opening a lost-package or carrier-delay case. Orders marked delivered by the carrier but not received by the customer should be escalated for manual review and potential carrier investigation. Replacements or refunds should not be promised until the carrier review is complete and support has verified the next approved resolution step.
                                """
                ),
                policyDocument(
                        "POL-REFUND-ETA",
                        """
                                POL-REFUND-ETA: Refunds are typically processed within 5 to 7 business days after the returned item is received and passes inspection. Refunds are issued back to the original payment method used for the order, and bank or card-provider posting times can add additional business days before the customer sees the funds. If more than 10 business days have passed since refund approval, support should review the refund status, payment reference details, and any processor notes before promising further action.
                                """
                )
        );
    }

    private Document policyDocument(String code, String text) {
        return Document.builder()
                .text(text.strip())
                .metadata(Map.of(
                        "type", "policy",
                        "code", code
                ))
                .build();
    }
}
