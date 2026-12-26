package com.minishop.entity;

import java.time.Instant;

import com.minishop.entity.ShopOrder.Status;
import com.minishop.entity.ShopUser.Role;
import jakarta.persistence.*;

@Entity
@Table(name = "order_status_entries", uniqueConstraints = @UniqueConstraint(
        name = "uk_order_status_entry", columnNames = {"order_id", "status"}))
public class OrderStatusEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private ShopOrder order;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private Status status;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private Role actor;
    @Column(nullable = false, updatable = false)
    private Instant occurredAt;

    protected OrderStatusEntry() {}

    public OrderStatusEntry(ShopOrder order, Status status, Role actor) {
        this.order = order;
        this.status = status;
        this.actor = actor;
        this.occurredAt = Instant.now();
    }

    public ShopOrder getOrder() { return order; }
    public Status getStatus() { return status; }
    public Role getActor() { return actor; }
    public Instant getOccurredAt() { return occurredAt; }
}
