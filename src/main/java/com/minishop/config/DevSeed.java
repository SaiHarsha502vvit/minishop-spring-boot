package com.minishop.config;

import java.math.BigDecimal;
import java.util.List;

import com.minishop.entity.Category;
import com.minishop.entity.Product;
import com.minishop.entity.ShopUser;
import com.minishop.entity.ShopUser.Role;
import com.minishop.repository.CategoryRepository;
import com.minishop.repository.ProductRepository;
import com.minishop.repository.ShopUserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
public class DevSeed implements ApplicationRunner {
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final ShopUserRepository users;
    private final PasswordEncoder passwords;
    private final ShopProperties settings;

    public DevSeed(CategoryRepository categories, ProductRepository products, ShopUserRepository users,
                   PasswordEncoder passwords, ShopProperties settings) {
        this.categories = categories;
        this.products = products;
        this.users = users;
        this.passwords = passwords;
        this.settings = settings;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createUser("Demo Customer", "customer@minishop.test", settings.demoCustomerPassword(), Role.CUSTOMER);
        createUser("Demo Admin", "admin@minishop.test", settings.demoAdminPassword(), Role.ADMIN);
        if (products.count() > 0) {
            return;
        }
        seed("Desk", "desk", List.of(
                new Sample("Task Notebook", "Heavyweight dot-grid paper with a lay-flat binding.", "349.00", 24),
                new Sample("Brass Pen", "A balanced refillable pen for your daily notes.", "649.00", 14),
                new Sample("Desk Tray", "A compact catchall for clips, keys and small tools.", "599.00", 9),
                new Sample("Felt Desk Mat", "A soft writing surface with a charcoal felt finish.", "899.00", 16)));
        seed("Kitchen", "kitchen", List.of(
                new Sample("Ceramic Mug", "A glazed stoneware mug with a generous handle.", "429.00", 20),
                new Sample("Pour-over Set", "Ceramic dripper and glass carafe for slow mornings.", "1499.00", 5),
                new Sample("Cotton Tea Towel", "An absorbent woven towel for everyday cleanup.", "279.00", 25),
                new Sample("Glass Pantry Jar", "A clear jar with a sealed lid for dry ingredients.", "549.00", 8)));
        seed("Outdoors", "outdoors", List.of(
                new Sample("Canvas Tote", "A sturdy cotton tote with reinforced straps.", "699.00", 18),
                new Sample("Trail Bottle", "A stainless steel bottle with a leak-resistant cap.", "1099.00", 12),
                new Sample("Packable Picnic Mat", "A foldable mat with a water-resistant backing.", "1299.00", 0),
                new Sample("Field Pouch", "A zip pouch for chargers, keys and trail essentials.", "499.00", 3)));
    }

    private void createUser(String name, String email, String password, Role role) {
        if (!users.existsByEmail(email)) {
            users.save(new ShopUser(name, email, passwords.encode(password), role));
        }
    }

    private void seed(String categoryName, String image, List<Sample> samples) {
        Category category = categories.findByName(categoryName)
                .orElseGet(() -> categories.save(new Category(categoryName)));
        for (Sample sample : samples) {
            products.save(new Product(category, sample.name(), sample.description(), new BigDecimal(sample.price()),
                    sample.stock(), true, "/images/" + image + ".svg"));
        }
    }

    private record Sample(String name, String description, String price, int stock) {}
}
