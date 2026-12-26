package com.minishop.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("shop")
public record ShopProperties(int lowStockThreshold, String demoCustomerPassword, String demoAdminPassword) {
}
