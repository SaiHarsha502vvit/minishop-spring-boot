package com.minishop.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "categories", uniqueConstraints = @UniqueConstraint(name = "uk_categories_name", columnNames = "name"))
public class Category {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 80)
    private String name;

    protected Category() {}
    public Category(String name) { rename(name); }
    public void rename(String name) { this.name = name; }

    public Long getId() { return id; }
    public String getName() { return name; }
}
