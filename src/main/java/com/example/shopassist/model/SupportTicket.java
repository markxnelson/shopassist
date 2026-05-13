package com.example.shopassist.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "SUPPORT_TICKET")
public class SupportTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "support_ticket_seq")
    @SequenceGenerator(name = "support_ticket_seq", sequenceName = "SUPPORT_TICKET_SEQ", allocationSize = 1)
    @Column(name = "TICKET_ID", nullable = false, updatable = false)
    private Long ticketId;

    @Column(name = "ORDER_ID", nullable = false, length = 40)
    private String orderId;

    @Column(name = "ISSUE", nullable = false, length = 1000)
    private String issue;

    @Column(name = "PRIORITY", nullable = false, length = 20)
    private String priority;

    @Column(name = "STATUS", nullable = false, length = 20)
    private String status;

    @Column(name = "CREATED_AT", nullable = false)
    private LocalDateTime createdAt;

    protected SupportTicket() {
    }

    public SupportTicket(String orderId, String issue, String priority, String status, LocalDateTime createdAt) {
        this.orderId = orderId;
        this.issue = issue;
        this.priority = priority;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getTicketId() {
        return ticketId;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getIssue() {
        return issue;
    }

    public String getPriority() {
        return priority;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
