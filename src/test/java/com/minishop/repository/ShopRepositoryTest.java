package com.minishop.repository;

import java.math.BigDecimal;

import com.minishop.entity.Category;
import com.minishop.entity.Product;
import com.minishop.entity.ShopUser;
import com.minishop.entity.ShopUser.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class ShopRepositoryTest {
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired ShopUserRepository users;

    @Test
    void searchRespectsDescriptionCategoryAndActiveFlag() {
        var desk = categories.save(new Category("Desk"));
        var kitchen = categories.save(new Category("Kitchen"));
        var found = products.save(new Product(desk, "Pen", "Green grip", new BigDecimal("20.00"), 2, true, "/images/desk.svg"));
        products.save(new Product(desk, "Green Paper", "Matte", new BigDecimal("15.00"), 1, false, "/images/desk.svg"));
        products.save(new Product(kitchen, "Green Cup", "Glazed", new BigDecimal("40.00"), 1, true, "/images/kitchen.svg"));

        products.save(new Product(desk, "Green Pencil", "Matte", new BigDecimal("12.00"), 0, true, "/images/desk.svg"));
        var page = products.search(false, desk.getId(), true, "%green%", PageRequest.of(0, 10));
        assertThat(page.getContent()).extracting(Product::getId).containsExactly(found.getId());
        assertThat(page.getContent().getFirst().getCategory().getName()).isEqualTo("Desk");
        assertThat(products.search(true, desk.getId(), false, "%green%", PageRequest.of(0, 10)).getTotalElements()).isEqualTo(3);
    }

    @Test
    void databaseRejectsDuplicateEmail() {
        users.saveAndFlush(new ShopUser("First", "same@example.test", "hash", Role.CUSTOMER));
        assertThatThrownBy(() -> users.saveAndFlush(new ShopUser("Second", "same@example.test", "hash", Role.CUSTOMER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsNegativeStock() {
        var category = categories.save(new Category("Desk"));
        var product = new Product(category, "Pen", "Brass pen", new BigDecimal("20.00"), -1, true, "/images/desk.svg");
        assertThatThrownBy(() -> products.saveAndFlush(product)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
