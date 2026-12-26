package com.minishop.service;

import java.time.Instant;
import java.util.List;

import com.minishop.dto.ShopDtos.WatchView;
import com.minishop.entity.Product;
import com.minishop.entity.RestockWatch;
import com.minishop.event.ProductRestocked;
import com.minishop.exception.ShopException;
import com.minishop.repository.ProductRepository;
import com.minishop.repository.RestockWatchRepository;
import com.minishop.repository.ShopUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class WatchlistService {
    private final RestockWatchRepository watches;
    private final ProductRepository products;
    private final ShopUserRepository users;

    public WatchlistService(RestockWatchRepository watches, ProductRepository products, ShopUserRepository users) {
        this.watches = watches;
        this.products = products;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<WatchView> watches(long userId) {
        return watches.findByUserIdOrderByUnreadDescWatchedAtDescIdDesc(userId).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public WatchView watch(long userId, long productId) {
        return view(watches.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> ShopException.missing("Watch")));
    }

    @Transactional
    public WatchView follow(long userId, long productId) {
        var user = users.lockById(userId).orElseThrow(() -> ShopException.missing("Customer"));
        Product product = lockProduct(productId);
        var existing = watches.findByUserIdAndProductId(userId, productId);
        if (existing.isPresent()) {
            return view(existing.get());
        }
        if (!product.isActive()) {
            throw ShopException.missing("Product");
        }
        if (product.isAvailable()) {
            throw ShopException.conflict("PRODUCT_AVAILABLE", "This product is already in stock.");
        }
        return view(watches.save(new RestockWatch(user, product)));
    }

    @Transactional
    public void unfollow(long userId, long productId) {
        lockProduct(productId);
        watches.findByUserIdAndProductId(userId, productId).ifPresent(watches::delete);
    }

    @Transactional
    public WatchView markRead(long userId, long productId, Instant alertTime) {
        lockProduct(productId);
        var watch = watches.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> ShopException.missing("Watch"));
        watch.markRead(alertTime);
        return view(watch);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void recordRestock(ProductRestocked event) {
        // Inventory changes and in-app alerts become visible in the same commit.
        watches.notifyWatchers(event.productId(), event.occurredAt());
    }

    private Product lockProduct(long id) {
        return products.lockById(id).orElseThrow(() -> ShopException.missing("Product"));
    }

    private WatchView view(RestockWatch watch) {
        Product product = watch.getProduct();
        return new WatchView(product.getId(), product.getName(), product.getImagePath(), product.isActive(),
                product.getStockQuantity(), watch.getWatchedAt(), watch.getNotifiedAt(), watch.isUnread());
    }
}
