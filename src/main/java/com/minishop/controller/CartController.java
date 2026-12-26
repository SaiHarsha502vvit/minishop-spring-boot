package com.minishop.controller;

import com.minishop.dto.ShopDtos.*;
import com.minishop.security.ShopPrincipal;
import com.minishop.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cart;

    public CartController(CartService cart) {
        this.cart = cart;
    }

    @GetMapping
    public CartView cart(@AuthenticationPrincipal ShopPrincipal user) {
        return cart.view(user.id());
    }

    @PostMapping("/items")
    public CartView add(@AuthenticationPrincipal ShopPrincipal user, @Valid @RequestBody AddItem input) {
        return cart.add(user.id(), input);
    }

    @PutMapping("/items/{id}")
    public CartView update(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long id,
                           @Valid @RequestBody SetQuantity input) {
        return cart.update(user.id(), id, input);
    }

    @DeleteMapping("/items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long id) {
        cart.remove(user.id(), id);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal ShopPrincipal user) {
        cart.clear(user.id());
    }
}
