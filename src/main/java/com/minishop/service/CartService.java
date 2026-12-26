package com.minishop.service;

import com.minishop.dto.ShopDtos.*;
import com.minishop.entity.CartItem;
import com.minishop.exception.ShopException;
import com.minishop.repository.CartItemRepository;
import com.minishop.repository.ProductRepository;
import com.minishop.repository.ShopUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {
    private final ShopUserRepository users;
    private final ProductRepository products;
    private final CartItemRepository items;

    public CartService(ShopUserRepository users, ProductRepository products, CartItemRepository items) {
        this.users = users;
        this.products = products;
        this.items = items;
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
        if (existing.isPresent()) {
            existing.get().changeQuantity((int) quantity);
        } else {
            items.save(new CartItem(user, product, (int) quantity));
        }
        return snapshot(userId);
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
