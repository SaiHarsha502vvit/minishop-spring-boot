package com.minishop.controller;

import com.minishop.dto.ShopDtos.*;
import com.minishop.entity.ShopOrder.Status;
import com.minishop.service.CatalogService;
import com.minishop.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final CatalogService catalog;
    private final OrderService orders;

    public AdminController(CatalogService catalog, OrderService orders) {
        this.catalog = catalog;
        this.orders = orders;
    }

    @GetMapping("/products")
    public PageView<ProductView> products(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long categoryId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size, @RequestParam(defaultValue = "name") String sort) {
        return catalog.search(true, q, categoryId, false, page, size, sort);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductView createProduct(@Valid @RequestBody ProductInput input) {
        return catalog.createProduct(input);
    }

    @PutMapping("/products/{id}")
    public ProductView updateProduct(@PathVariable long id, @Valid @RequestBody ProductInput input) {
        return catalog.updateProduct(id, input);
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateProduct(@PathVariable long id, @RequestParam(required = false) Long version) {
        catalog.deactivateProduct(id, version);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryView createCategory(@Valid @RequestBody CategoryInput input) {
        return catalog.createCategory(input);
    }

    @PutMapping("/categories/{id}")
    public CategoryView renameCategory(@PathVariable long id, @Valid @RequestBody CategoryInput input) {
        return catalog.renameCategory(id, input);
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable long id) {
        catalog.deleteCategory(id);
    }

    @GetMapping("/orders")
    public PageView<OrderView> orders(@RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "12") int size,
                                     @RequestParam(required = false) Status status) {
        return orders.adminOrders(status, page, size);
    }

    @GetMapping("/fulfillment")
    public FulfillmentView fulfillment() {
        return orders.fulfillment();
    }

    @PatchMapping("/orders/{id}/status")
    public OrderView status(@PathVariable long id, @Valid @RequestBody StatusInput input) {
        return orders.adminStatus(id, input);
    }
}
