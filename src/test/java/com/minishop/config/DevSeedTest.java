package com.minishop.config;

import java.math.BigDecimal;

import com.minishop.entity.Category;
import com.minishop.entity.Product;
import com.minishop.repository.CategoryRepository;
import com.minishop.repository.ProductRepository;
import com.minishop.repository.ShopUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class DevSeedTest {
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired ShopUserRepository users;

    @Test
    void expandsLegacyCatalogAndPreservesProductIdentityAndAdminEditsOnRepeat() {
        var desk = categories.save(new Category("Desk"));
        var notebook = products.save(new Product(desk, "Task Notebook", "Admin description",
                new BigDecimal("299.00"), 2, false, "/images/desk.svg"));
        var unrelated = products.save(new Product(desk, "A custom item", "Admin-created product",
                new BigDecimal("29.00"), 1, true, "/images/desk.svg"));
        var seeder = new DevSeed(categories, products, users, new BCryptPasswordEncoder(),
                new ShopProperties(5, "sample-customer", "sample-admin"));

        seeder.run(null);

        assertThat(categories.count()).isEqualTo(5);
        assertThat(products.count()).isEqualTo(31);
        assertThat(notebook.getId()).isNotEqualTo(unrelated.getId());
        assertThat(notebook.getStockQuantity()).isEqualTo(2);
        assertThat(notebook.getPrice()).isEqualByComparingTo("299.00");
        assertThat(notebook.isActive()).isFalse();
        assertThat(notebook.getImagePath()).isEqualTo("/images/products/task-notebook.webp");
        assertThat(unrelated.getImagePath()).isEqualTo("/images/desk.svg");

        desk.rename("Workspace");
        notebook.update(desk, "Renamed notebook", "Admin description", new BigDecimal("259.00"), 1,
                false, unrelated.getImagePath());
        seeder.run(null);

        assertThat(categories.count()).isEqualTo(5);
        assertThat(products.count()).isEqualTo(31);
        assertThat(notebook.getName()).isEqualTo("Renamed notebook");
        assertThat(notebook.getImagePath()).isEqualTo("/images/desk.svg");
        assertThat(notebook.getStockQuantity()).isEqualTo(1);
        assertThat(users.count()).isEqualTo(2);
    }

    @Test
    void freshCatalogHasThirtyProductsWithBundledPhotosAndSoldOutFixtures() {
        new DevSeed(categories, products, users, new BCryptPasswordEncoder(),
                new ShopProperties(5, "sample-customer", "sample-admin")).run(null);

        assertThat(categories.findAll()).extracting(Category::getName)
                .containsExactlyInAnyOrder("Desk", "Home", "Kitchen", "Outdoors", "Travel");
        var catalog = products.findAll();
        assertThat(catalog).hasSize(30).allSatisfy(product ->
                assertThat(new ClassPathResource("static" + product.getImagePath()).exists()).isTrue());
        assertThat(catalog.stream().filter(product -> product.getStockQuantity() == 0).count()).isEqualTo(2);
    }
}
