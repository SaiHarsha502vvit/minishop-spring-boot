package com.minishop.service;

import java.math.BigDecimal;

import com.minishop.entity.Category;
import com.minishop.entity.Product;
import com.minishop.exception.ShopException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class PricingTest {
    @Test
    void lineTotalUsesExactDecimalArithmeticAndTwoPlaces() {
        assertThat(Pricing.line(new BigDecimal("19.90"), 3)).isEqualTo(new BigDecimal("59.70"));
        assertThat(Pricing.line(new BigDecimal("0.10"), 3)).isEqualTo(new BigDecimal("0.30"));
    }

    @Test
    void validatesCartUsingCurrentAvailability() {
        var product = new Product(new Category("Desk"), "Pen", "Brass pen", new BigDecimal("49.50"),
                2, true, "/images/desk.svg");
        Pricing.requireAvailable(product, 2);
        assertThatThrownBy(() -> Pricing.requireAvailable(product, 3))
                .isInstanceOfSatisfying(ShopException.class, error -> assertThat(error.code()).isEqualTo("STOCK_UNAVAILABLE"));
        assertThatThrownBy(() -> Pricing.requireAvailable(product, 0)).isInstanceOf(ShopException.class);
        product.deactivate();
        assertThatThrownBy(() -> Pricing.requireAvailable(product, 1)).isInstanceOf(ShopException.class);
    }

    @Test
    void rejectsAnOrderTotalThatCannotFitInTheDatabase() {
        Pricing.requireOrderTotal(new BigDecimal("9999999999.99"));
        assertThatThrownBy(() -> Pricing.requireOrderTotal(new BigDecimal("10000000000.00")))
                .isInstanceOfSatisfying(ShopException.class, error -> assertThat(error.code()).isEqualTo("ORDER_TOTAL_LIMIT"));
    }
}
