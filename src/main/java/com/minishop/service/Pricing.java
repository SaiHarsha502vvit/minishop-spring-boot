package com.minishop.service;

import java.math.BigDecimal;

import com.minishop.entity.Product;
import com.minishop.exception.ShopException;

final class Pricing {
    static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal MAX_ORDER_TOTAL = new BigDecimal("9999999999.99");

    private Pricing() {}

    static BigDecimal line(BigDecimal price, int quantity) {
        return price.multiply(BigDecimal.valueOf(quantity)).setScale(2);
    }

    static void requireOrderTotal(BigDecimal total) {
        if (total.compareTo(MAX_ORDER_TOTAL) > 0) {
            throw ShopException.conflict("ORDER_TOTAL_LIMIT", "Reduce the cart total before checking out.");
        }
    }

    static void requireAvailable(Product product, long quantity) {
        if (quantity < 1) {
            throw ShopException.invalid("Quantity must be positive.");
        }
        if (!product.isActive() || quantity > product.getStockQuantity()) {
            throw ShopException.conflict("STOCK_UNAVAILABLE",
                    "The requested quantity is unavailable for " + product.getName() + ".");
        }
    }
}
