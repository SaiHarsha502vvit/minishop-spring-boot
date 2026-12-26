package com.minishop.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
@Entity
@Table(name = "orders", uniqueConstraints = @UniqueConstraint(
        name = "uk_orders_user_checkout", columnNames = {"user_id", "checkout_key"}),
        indexes = {
                @Index(name = "ix_orders_user_date", columnList = "user_id, created_at"),
                @Index(name = "ix_orders_status_date", columnList = "status, created_at")
        })
public class ShopOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private ShopUser user;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private Status status = Status.PLACED;
    @Column(nullable = false, length = 500)
    private String shippingAddress;
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
    @Version
    private long version;
    @Column(nullable = false, updatable = false)
    private UUID checkoutKey;
    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    protected ShopOrder() {}

    public ShopOrder(ShopUser user, BigDecimal totalAmount, String shippingAddress, UUID checkoutKey) {
        this.user = user;
        this.totalAmount = totalAmount;
        this.shippingAddress = shippingAddress;
        this.checkoutKey = checkoutKey;
    }

    public void addItem(Product product, int quantity) {
        items.add(new OrderItem(this, product, quantity));
    }

    public void changeStatus(Status status) { this.status = status; }

    public Long getId() { return id; }
    public ShopUser getUser() { return user; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public Status getStatus() { return status; }
    public String getShippingAddress() { return shippingAddress; }
    public Instant getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
    public List<OrderItem> getItems() { return List.copyOf(items); }

    public enum Status { PLACED, CONFIRMED, SHIPPED, DELIVERED, CANCELLED }
}
