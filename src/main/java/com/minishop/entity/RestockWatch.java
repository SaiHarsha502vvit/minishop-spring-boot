package com.minishop.entity;

import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.*;

@Entity
@Table(name = "restock_watches", uniqueConstraints = @UniqueConstraint(
        name = "uk_restock_watch_user_product", columnNames = {"user_id", "product_id"}),
        indexes = @Index(name = "ix_restock_watch_product", columnList = "product_id"))
public class RestockWatch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private ShopUser user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;
    @Column(nullable = false, updatable = false)
    private Instant watchedAt;
    private Instant notifiedAt;
    @Column(nullable = false)
    private boolean unread;

    protected RestockWatch() {}

    public RestockWatch(ShopUser user, Product product) {
        this.user = user;
        this.product = product;
        this.watchedAt = Instant.now();
    }

    public void markRead(Instant alertTime) {
        if (Objects.equals(notifiedAt, alertTime)) {
            unread = false;
        }
    }

    public Product getProduct() { return product; }
    public Instant getWatchedAt() { return watchedAt; }
    public Instant getNotifiedAt() { return notifiedAt; }
    public boolean isUnread() { return unread; }
}
