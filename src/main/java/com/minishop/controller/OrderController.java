package com.minishop.controller;

import java.net.URI;

import com.minishop.dto.ShopDtos.*;
import com.minishop.security.ShopPrincipal;
import com.minishop.service.CartService;
import com.minishop.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    private final CartService cart;

    public OrderController(OrderService orders, CartService cart) {
        this.orders = orders;
        this.cart = cart;
    }

    @PostMapping
    @Operation(summary = "Place a cash-on-delivery order", description = "Returns 201 for a new order and 200 for a replay of its checkout key.")
    public ResponseEntity<OrderView> checkout(@AuthenticationPrincipal ShopPrincipal user,
                                              @Valid @RequestBody CheckoutInput input) {
        var result = orders.checkout(user.id(), input);
        if (!result.created()) {
            return ResponseEntity.ok(result.order());
        }
        return ResponseEntity.created(URI.create("/api/orders/" + result.order().id())).body(result.order());
    }

    @GetMapping
    public PageView<OrderView> orders(@AuthenticationPrincipal ShopPrincipal user,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "12") int size) {
        return orders.customerOrders(user.id(), page, size);
    }

    @GetMapping("/{id}")
    public OrderView order(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long id) {
        return orders.customerOrder(user.id(), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderView cancel(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long id) {
        return orders.cancel(user.id(), id);
    }

    @PostMapping("/{id}/reorder")
    public ReorderView reorder(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long id) {
        return cart.reorder(user.id(), id);
    }
}
