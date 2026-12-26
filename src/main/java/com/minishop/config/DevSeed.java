package com.minishop.config;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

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
        seed("Desk", "/images/desk.svg", List.of(
                new Sample("task-notebook", "Task Notebook", "Heavyweight dot-grid paper with a lay-flat binding.", "349.00", 24),
                new Sample("brass-pen", "Brass Pen", "A balanced refillable pen for your daily notes.", "649.00", 14),
                new Sample("desk-tray", "Desk Tray", "A compact catchall for clips, keys and small tools.", "599.00", 9),
                new Sample("felt-desk-mat", "Felt Desk Mat", "A soft writing surface with a charcoal felt finish.", "899.00", 16)));
        seed("Kitchen", "/images/kitchen.svg", List.of(
                new Sample("ceramic-mug", "Ceramic Mug", "A glazed stoneware mug with a generous handle.", "429.00", 20),
                new Sample("pour-over-set", "Pour-over Set", "Ceramic dripper and glass carafe for slow mornings.", "1499.00", 5),
                new Sample("cotton-tea-towel", "Cotton Tea Towel", "An absorbent woven towel for everyday cleanup.", "279.00", 25),
                new Sample("glass-pantry-jar", "Glass Pantry Jar", "A clear jar with a sealed lid for dry ingredients.", "549.00", 8)));
        seed("Outdoors", "/images/outdoors.svg", List.of(
                new Sample("canvas-tote", "Canvas Tote", "A sturdy cotton tote with reinforced straps.", "699.00", 18),
                new Sample("trail-bottle", "Trail Bottle", "A stainless steel bottle with a leak-resistant cap.", "1099.00", 12),
                new Sample("packable-picnic-mat", "Packable Picnic Mat", "A foldable mat with a water-resistant backing.", "1299.00", 0),
                new Sample("field-pouch", "Field Pouch", "A zip pouch for chargers, keys and trail essentials.", "499.00", 3)));

        seed("Desk", null, List.of(
                new Sample("oak-phone-stand", "Oak Phone Stand", "An angled oak rest with a cutout for a charging cable.", "749.00", 11),
                new Sample("olive-task-lamp", "Olive Task Lamp", "An adjustable metal lamp with a focused shade for reading.", "2499.00", 6)));
        seed("Kitchen", null, List.of(
                new Sample("walnut-cutting-board", "Walnut Cutting Board", "A solid walnut board with a tapered handle for prep and serving.", "1299.00", 9),
                new Sample("olive-serving-bowl", "Olive Serving Bowl", "A glazed stoneware bowl sized for shared sides and salads.", "899.00", 12)));
        seed("Outdoors", null, List.of(
                new Sample("camp-cup", "Insulated Camp Cup", "A compact steel cup with a wide handle and insulated walls.", "799.00", 15),
                new Sample("striped-picnic-blanket", "Striped Picnic Blanket", "A soft woven blanket that folds into a compact rectangle.", "1599.00", 7)));
        seed("Home", null, List.of(
                new Sample("ceramic-bud-vase", "Ceramic Bud Vase", "A small glazed vase for single stems and dried sprigs.", "649.00", 9),
                new Sample("ribbed-cushion", "Ribbed Cushion", "A sage corduroy cushion with a removable woven cover.", "1099.00", 11),
                new Sample("cedar-candle", "Cedar Candle", "A cedar-scented candle poured into an amber glass jar.", "749.00", 16),
                new Sample("seagrass-basket", "Seagrass Basket", "A low woven basket for throws, magazines and odds and ends.", "1399.00", 5),
                new Sample("cork-coasters", "Cork Coasters", "Two thick cork coasters with softly rounded edges.", "249.00", 25),
                new Sample("waffle-throw", "Cotton Waffle Throw", "An oatmeal cotton throw with a textured waffle weave.", "1799.00", 4)));
        seed("Travel", null, List.of(
                new Sample("canvas-weekender", "Canvas Weekender", "A forest-green canvas bag with carry handles and a full-width zip.", "2699.00", 6),
                new Sample("slim-passport-wallet", "Slim Passport Wallet", "A compact wallet with room for a passport, cards and boarding pass.", "799.00", 13),
                new Sample("sleep-mask", "Cotton Sleep Mask", "A soft cotton mask with a covered elastic strap.", "349.00", 18),
                new Sample("luggage-tag", "Luggage Tag", "A terracotta tag with a loop and covered address card.", "299.00", 22),
                new Sample("packing-cubes", "Mesh Packing Cubes", "A pair of zip cubes with mesh panels so contents stay visible.", "1099.00", 10),
                new Sample("compact-umbrella", "Compact Umbrella", "A folding navy umbrella with a matching sleeve.", "899.00", 0)));
    }

    private void createUser(String name, String email, String password, Role role) {
        if (!users.existsByEmail(email)) {
            users.save(new ShopUser(name, email, passwords.encode(password), role));
        }
    }

    private void seed(String categoryName, String previousImage, List<Sample> samples) {
        var missing = samples.stream().filter(sample -> !products.existsByDemoKey(sample.key())).toList();
        if (missing.isEmpty()) {
            return;
        }
        Category category = categories.findByName(categoryName)
                .orElseGet(() -> categories.save(new Category(categoryName)));
        for (Sample sample : missing) {
            String image = "/images/products/" + sample.key() + ".webp";
            // Match original fixtures by their existing category, name and illustration.
            var legacy = previousImage == null ? Optional.<Product>empty()
                    : products.findFirstByNameAndCategoryIdAndImagePathAndDemoKeyIsNullOrderById(
                            sample.name(), category.getId(), previousImage);
            Product product = legacy.orElseGet(() -> new Product(category, sample.name(), sample.description(),
                    new BigDecimal(sample.price()), sample.stock(), true, image));
            product.identifyDemoProduct(sample.key(), image);
            products.save(product);
        }
    }

    private record Sample(String key, String name, String description, String price, int stock) {}
}
