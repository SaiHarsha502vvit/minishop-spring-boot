package com.minishop.controller;

import java.util.List;

import com.minishop.dto.ShopDtos.*;
import com.minishop.service.CatalogService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/categories")
    public List<CategoryView> categories() {
        return catalog.categories();
    }

    @GetMapping("/products")
    public PageView<ProductView> products(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long categoryId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size, @RequestParam(defaultValue = "name") String sort,
            @RequestParam(defaultValue = "false") boolean inStock) {
        return catalog.search(false, q, categoryId, inStock, page, size, sort);
    }

    @GetMapping("/products/{id}")
    public ProductView product(@PathVariable long id) {
        return catalog.product(id);
    }
}
