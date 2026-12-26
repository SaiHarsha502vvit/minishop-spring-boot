package com.minishop.service;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.minishop.dto.ShopDtos.*;
import com.minishop.entity.Category;
import com.minishop.entity.Product;
import com.minishop.event.ProductRestocked;
import com.minishop.exception.ShopException;
import com.minishop.repository.CategoryRepository;
import com.minishop.repository.ProductRepository;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class CatalogService {
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final ApplicationEventPublisher events;
    private final CacheManager cacheManager;

    public CatalogService(CategoryRepository categories, ProductRepository products,
                          ApplicationEventPublisher events, CacheManager cacheManager) {
        this.categories = categories;
        this.products = products;
        this.events = events;
        this.cacheManager = cacheManager;
    }

    @Cacheable("categories")
    @Transactional(readOnly = true)
    public List<CategoryView> categories() {
        return categories.findAllByOrderByNameAsc().stream().map(this::categoryView).toList();
    }

    @Transactional(readOnly = true)
    public PageView<ProductView> search(boolean admin, String query, Long categoryId, boolean inStock,
                                        int page, int size, String sort) {
        Sort order = switch (sort) {
            case "name" -> Sort.by("name");
            case "price" -> Sort.by("price");
            case "-price" -> Sort.by(Sort.Order.desc("price"));
            case "newest" -> Sort.by(Sort.Order.desc("id"));
            default -> throw ShopException.invalid("Sort must be name, price, -price or newest.");
        };
        if (!sort.equals("newest")) {
            order = order.and(Sort.by("id"));
        }
        if (query.length() > 200 || (categoryId != null && categoryId < 1)) {
            throw ShopException.invalid("Search must be at most 200 characters and category IDs must be positive.");
        }
        String escaped = query.strip().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return PageView.from(products.search(admin, categoryId, inStock, "%" + escaped + "%", page(page, size, order)),
                this::productView);
    }

    @Transactional(readOnly = true)
    public ProductView product(long id) {
        return products.findByIdAndActiveTrue(id).map(this::productView)
                .orElseThrow(() -> ShopException.missing("Product"));
    }

    @Transactional
    public ProductView createProduct(ProductInput input) {
        validateImage(input.imagePath());
        var product = new Product(category(input.categoryId()), input.name().strip(), input.description().strip(),
                input.price().setScale(2), input.stockQuantity(), input.active(), input.imagePath());
        return productView(products.saveAndFlush(product));
    }

    @Transactional
    public ProductView updateProduct(long id, ProductInput input) {
        validateImage(input.imagePath());
        Product product = products.lockById(id).orElseThrow(() -> ShopException.missing("Product"));
        requireVersion(input.version(), product.getVersion());
        boolean wasAvailable = product.isAvailable();
        product.update(category(input.categoryId()), input.name().strip(), input.description().strip(),
                input.price().setScale(2), input.stockQuantity(), input.active(), input.imagePath());
        products.flush();
        ProductRestocked.publishIfAvailable(events, product, wasAvailable);
        return productView(product);
    }

    @Transactional
    public void deactivateProduct(long id, Long version) {
        Product product = products.findById(id).orElseThrow(() -> ShopException.missing("Product"));
        if (version != null) {
            requireVersion(version, product.getVersion());
        }
        product.deactivate();
    }

    @Transactional
    public CategoryView createCategory(CategoryInput input) {
        Category category = categories.saveAndFlush(new Category(input.name().strip()));
        events.publishEvent(new CategoriesChanged());
        return categoryView(category);
    }

    @Transactional
    public CategoryView renameCategory(long id, CategoryInput input) {
        Category category = category(id);
        category.rename(input.name().strip());
        categories.flush();
        events.publishEvent(new CategoriesChanged());
        return categoryView(category);
    }

    @Transactional
    public void deleteCategory(long id) {
        Category category = category(id);
        if (products.existsByCategoryId(id)) {
            throw ShopException.conflict("CATEGORY_IN_USE", "Move the products to another category first.");
        }
        categories.delete(category);
        categories.flush();
        events.publishEvent(new CategoriesChanged());
    }

    @TransactionalEventListener
    public void invalidateCategories(CategoriesChanged event) {
        Objects.requireNonNull(cacheManager.getCache("categories")).clear();
    }

    public static PageRequest page(int page, int size, Sort sort) {
        if (page < 0 || size < 1) {
            throw ShopException.invalid("Page must be nonnegative and size must be positive.");
        }
        int cappedSize = Math.min(size, 50);
        if ((long) page * cappedSize > Integer.MAX_VALUE) {
            throw ShopException.invalid("Requested page is too far beyond the supported offset.");
        }
        return PageRequest.of(page, cappedSize, sort);
    }

    public static void requireVersion(Long supplied, long current) {
        if (supplied == null) {
            throw ShopException.invalid("Provide the version from the last read.");
        }
        if (supplied != current) {
            throw ShopException.conflict("CONCURRENT_UPDATE", "Data changed. Refresh and try again.");
        }
    }

    private Category category(long id) {
        return categories.findById(id).orElseThrow(() -> ShopException.missing("Category"));
    }

    private CategoryView categoryView(Category category) {
        return new CategoryView(category.getId(), category.getName());
    }

    private ProductView productView(Product product) {
        return new ProductView(product.getId(), categoryView(product.getCategory()), product.getName(),
                product.getDescription(), product.getPrice(), product.getStockQuantity(), product.isActive(),
                product.getImagePath(), product.getVersion());
    }

    private void validateImage(String path) {
        if (!path.matches("/images/(desk|kitchen|outdoors)[.]svg|/images/products/[a-z0-9-]+[.]webp")
                || !new ClassPathResource("static" + path).exists()) {
            throw ShopException.invalid("Choose a bundled product image.");
        }
    }

    public record CategoriesChanged() {}
}
