package com.minishop.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import com.minishop.entity.ShopOrder.Status;
import com.minishop.entity.ShopUser.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.Page;

public final class ShopDtos {
    private ShopDtos() {}

    public record RegisterInput(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Schema(accessMode = Schema.AccessMode.WRITE_ONLY) String password) {}
    public record Identity(long id, String name, String email, Role role) {}
    public record Csrf(String headerName, String token) {}

    public record CategoryInput(@NotBlank @Size(max = 80) String name) {}
    public record CategoryView(long id, String name) {}

    public record ProductInput(
            @NotNull @Positive Long categoryId,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 2000) String description,
            @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal price,
            @NotNull @PositiveOrZero Integer stockQuantity,
            @NotNull Boolean active,
            @NotBlank @Size(max = 80) String imagePath,
            @PositiveOrZero Long version) {}
    public record ProductView(long id, CategoryView category, String name, String description, BigDecimal price,
                              int stockQuantity, boolean active, String imagePath, long version) {}

    public record AddItem(@NotNull @Positive Long productId, @NotNull @Positive Integer quantity) {}
    public record SetQuantity(@NotNull @Positive Integer quantity) {}
    public record CartLine(long id, long productId, String productName, String imagePath, BigDecimal unitPrice,
                           int quantity, BigDecimal lineTotal, int availableStock, boolean purchasable) {}
    public record CartView(List<CartLine> items, BigDecimal total, long itemCount) {}

    public record CheckoutInput(
            @NotBlank @Size(min = 10, max = 500)
            @Schema(example = "42 Lake Road, Bengaluru 560001") String shippingAddress,
            @NotNull @Schema(example = "fdaf25e3-79f5-4f00-8144-b325f767b412") UUID checkoutKey) {}
    public record StatusInput(@NotNull Status status, @PositiveOrZero Long version) {}
    public record OrderLine(long productId, String productName, int quantity, BigDecimal unitPrice) {}
    public record OrderTimelineEntry(Status status, Role actor, Instant occurredAt) {}
    public record OrderView(long id, long customerId, Status status, BigDecimal totalAmount,
                            String shippingAddress, Instant createdAt, long version, List<OrderLine> items,
                            List<OrderTimelineEntry> timeline) {}
    public record FulfillmentCount(Status status, long count) {}
    public record FulfillmentView(List<FulfillmentCount> statuses) {}

    public enum ReorderOutcome { ADDED, PARTIAL, ALREADY_IN_CART, UNAVAILABLE }
    public record ReorderLine(long productId, String productName, int orderedQuantity, int addedQuantity,
                              int cartQuantity, BigDecimal originalUnitPrice, BigDecimal currentUnitPrice,
                              ReorderOutcome outcome) {}
    public record ReorderView(CartView cart, List<ReorderLine> lines) {}

    public record WatchView(long productId, String productName, String imagePath, boolean active, int stockQuantity,
                            Instant watchedAt, Instant notifiedAt, boolean unread) {}
    public record ReadWatchAlert(@NotNull Instant notifiedAt) {}

    public record PageView<T>(List<T> items, int page, int size, long totalElements, int totalPages) {
        public static <S, T> PageView<T> from(Page<S> page, Function<S, T> mapper) {
            return new PageView<>(page.getContent().stream().map(mapper).toList(), page.getNumber(),
                    page.getSize(), page.getTotalElements(), page.getTotalPages());
        }
    }
}
