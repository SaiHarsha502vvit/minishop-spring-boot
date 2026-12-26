package com.minishop.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

import org.hibernate.annotations.Check;
@Entity
@Table(name = "products",
        uniqueConstraints = @UniqueConstraint(name = "uk_products_demo_key", columnNames = "demo_key"), indexes = {
        @Index(name = "ix_products_category", columnList = "category_id"),
        @Index(name = "ix_products_active", columnList = "active")
})
@Check(constraints = "stock_quantity >= 0 and price > 0")
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, length = 2000)
    private String description;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;
    @Column(nullable = false)
    private int stockQuantity;
    @Column(nullable = false)
    private boolean active;
    @Column(nullable = false, length = 80)
    private String imagePath;
    @Column(length = 80)
    private String demoKey;
    @Version
    private long version;

    protected Product() {}

    public Product(Category category, String name, String description, BigDecimal price,
                   int stockQuantity, boolean active, String imagePath) {
        update(category, name, description, price, stockQuantity, active, imagePath);
    }

    public void update(Category category, String name, String description, BigDecimal price,
                       int stockQuantity, boolean active, String imagePath) {
        this.category = category;
        this.name = name;
        this.description = description;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.active = active;
        this.imagePath = imagePath;
    }

    public void deactivate() { active = false; }

    public void identifyDemoProduct(String demoKey, String imagePath) {
        this.demoKey = demoKey;
        this.imagePath = imagePath;
    }

    public void deductStock(int quantity) { stockQuantity -= quantity; }
    public void restoreStock(int quantity) { stockQuantity = Math.addExact(stockQuantity, quantity); }

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public int getStockQuantity() { return stockQuantity; }
    public boolean isActive() { return active; }
    public boolean isAvailable() { return active && stockQuantity > 0; }
    public String getImagePath() { return imagePath; }
    public long getVersion() { return version; }
}
