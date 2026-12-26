package com.minishop.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.minishop.dto.ShopDtos.*;
import com.minishop.entity.CartItem;
import com.minishop.entity.OrderItem;
import com.minishop.entity.Product;
import com.minishop.entity.ShopUser;
import com.minishop.exception.ShopException;
import com.minishop.repository.CartItemRepository;
import com.minishop.repository.ProductRepository;
import com.minishop.repository.ShopOrderRepository;
import com.minishop.repository.ShopUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {
    private final ShopUserRepository users;
    private final ProductRepository products;
    private final CartItemRepository items;
    private final ShopOrderRepository orders;

    public CartService(ShopUserRepository users, ProductRepository products, CartItemRepository items,
                       ShopOrderRepository orders) {
        this.users = users;
        this.products = products;
        this.items = items;
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public CartView view(long userId) {
        return snapshot(userId);
    }

    @Transactional
    public CartView add(long userId, AddItem input) {
        var user = users.lockById(userId).orElseThrow(() -> ShopException.missing("Customer"));
        var product = products.lockById(input.productId()).orElseThrow(() -> ShopException.missing("Product"));
        var existing = items.findByUserIdAndProductId(userId, product.getId());
        long quantity = (long) input.quantity() + existing.map(CartItem::getQuantity).orElse(0);
        Pricing.requireAvailable(product, quantity);
        setQuantity(user, product, existing, (int) quantity);
        return snapshot(userId);
    }

    @Transactional
    public ReorderView reorder(long userId, long orderId) {
        var user = users.lockById(userId).orElseThrow(() -> ShopException.missing("Customer"));
        var order = orders.findByIdAndUserId(orderId, userId).orElseThrow(() -> ShopException.missing("Order"));
        var lines = new ArrayList<ReorderLine>();
        // Use checkout's user-first, ascending-product lock order.
        var orderedItems = order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId())).toList();
        for (OrderItem line : orderedItems) {
            long productId = line.getProduct().getId();
            Product product = products.lockById(productId).orElseThrow(() -> ShopException.missing("Product"));
            var existing = items.findByUserIdAndProductId(userId, productId);
            int current = existing.map(CartItem::getQuantity).orElse(0);
            int missing = Math.max(0, line.getQuantity() - current);
            int remainingStock = Math.max(0, product.getStockQuantity() - current);
            int added = product.isActive() ? Math.min(missing, remainingStock) : 0;
            int newQuantity = current + added;
            if (added > 0) {
                setQuantity(user, product, existing, newQuantity);
            }
            lines.add(new ReorderLine(productId, line.getProductName(), line.getQuantity(), added, newQuantity,
                    line.getUnitPrice(), product.isActive() ? product.getPrice() : null,
                    reorderOutcome(product, newQuantity, missing, added)));
        }
        return new ReorderView(snapshot(userId), List.copyOf(lines));
    }

    private ReorderOutcome reorderOutcome(Product product, int quantity, int missing, int added) {
        if (!product.isAvailable() || quantity > product.getStockQuantity()) {
            return ReorderOutcome.UNAVAILABLE;
        }
        if (missing == 0) {
            return ReorderOutcome.ALREADY_IN_CART;
        }
        if (added == 0) {
            return ReorderOutcome.UNAVAILABLE;
        }
        return added < missing ? ReorderOutcome.PARTIAL : ReorderOutcome.ADDED;
    }

    private void setQuantity(ShopUser user, Product product, Optional<CartItem> existing, int quantity) {
        if (existing.isPresent()) {
            existing.get().changeQuantity(quantity);
        } else {
            items.save(new CartItem(user, product, quantity));
        }
    }

    @Transactional
    public CartView update(long userId, long itemId, SetQuantity input) {
        lockUser(userId);
        var item = items.findByIdAndUserId(itemId, userId).orElseThrow(() -> ShopException.missing("Cart item"));
        var product = products.lockById(item.getProduct().getId()).orElseThrow(() -> ShopException.missing("Product"));
        Pricing.requireAvailable(product, input.quantity());
        item.changeQuantity(input.quantity());
        return snapshot(userId);
    }

    @Transactional
    public void remove(long userId, long itemId) {
        lockUser(userId);
        items.delete(items.findByIdAndUserId(itemId, userId).orElseThrow(() -> ShopException.missing("Cart item")));
    }

    @Transactional
    public void clear(long userId) {
        lockUser(userId);
        items.clear(userId);
    }

    private void lockUser(long userId) {
        users.lockById(userId).orElseThrow(() -> ShopException.missing("Customer"));
    }

    private CartView snapshot(long userId) {
        var lines = items.findByUserIdOrderById(userId).stream().map(item -> {
            var product = item.getProduct();
            int quantity = item.getQuantity();
            return new CartLine(item.getId(), product.getId(), product.getName(), product.getImagePath(),
                    product.getPrice(), quantity, Pricing.line(product.getPrice(), quantity), product.getStockQuantity(),
                    product.isActive() && quantity <= product.getStockQuantity());
        }).toList();
        var total = lines.stream().map(CartLine::lineTotal).reduce(Pricing.ZERO, java.math.BigDecimal::add);
        return new CartView(lines, total, lines.stream().mapToLong(CartLine::quantity).sum());
    }
}
