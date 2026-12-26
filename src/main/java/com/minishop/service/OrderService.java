package com.minishop.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.minishop.dto.ShopDtos.*;
import com.minishop.entity.OrderItem;
import com.minishop.entity.OrderStatusEntry;
import com.minishop.entity.Product;
import com.minishop.entity.ShopOrder;
import com.minishop.entity.ShopOrder.Status;
import com.minishop.entity.ShopUser.Role;
import com.minishop.event.OrderCreated;
import com.minishop.event.ProductRestocked;
import com.minishop.exception.ShopException;
import com.minishop.repository.CartItemRepository;
import com.minishop.repository.OrderStatusEntryRepository;
import com.minishop.repository.ProductRepository;
import com.minishop.repository.ShopOrderRepository;
import com.minishop.repository.ShopUserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    private static final Sort NEWEST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
    private static final Sort OLDEST = Sort.by("createdAt", "id");

    private final ShopUserRepository users;
    private final CartItemRepository cart;
    private final ProductRepository products;
    private final ShopOrderRepository orders;
    private final OrderStatusEntryRepository statusEntries;
    private final ApplicationEventPublisher events;

    public OrderService(ShopUserRepository users, CartItemRepository cart, ProductRepository products,
                        ShopOrderRepository orders, OrderStatusEntryRepository statusEntries,
                        ApplicationEventPublisher events) {
        this.users = users;
        this.cart = cart;
        this.products = products;
        this.orders = orders;
        this.statusEntries = statusEntries;
        this.events = events;
    }

    public record CheckoutResult(OrderView order, boolean created) {}
    private record Purchase(Product product, int quantity) {}

    @Transactional
    public CheckoutResult checkout(long userId, CheckoutInput input) {
        var user = users.lockById(userId).orElseThrow(() -> ShopException.missing("Customer"));
        var existing = orders.findByUserIdAndCheckoutKey(userId, input.checkoutKey());
        if (existing.isPresent()) {
            return new CheckoutResult(view(existing.get()), false);
        }

        String address = input.shippingAddress().strip();
        if (address.length() < 10) {
            throw ShopException.invalid("Enter a shipping address with at least 10 characters.");
        }
        var lines = cart.findCheckoutLines(userId);
        if (lines.isEmpty()) {
            throw ShopException.conflict("EMPTY_CART", "Add something to your cart before checking out.");
        }
        List<Purchase> purchases = lines.stream()
                .map(line -> new Purchase(lockProduct(line.getProductId()), line.getQuantity())).toList();
        var total = Pricing.ZERO;
        for (Purchase purchase : purchases) {
            Pricing.requireAvailable(purchase.product(), purchase.quantity());
            total = total.add(Pricing.line(purchase.product().getPrice(), purchase.quantity()));
        }
        Pricing.requireOrderTotal(total);

        var order = new ShopOrder(user, total, address, input.checkoutKey());
        for (Purchase purchase : purchases) {
            order.addItem(purchase.product(), purchase.quantity());
            purchase.product().deductStock(purchase.quantity());
        }
        orders.saveAndFlush(order);
        cart.clear(userId);
        events.publishEvent(new OrderCreated(order.getId()));
        return new CheckoutResult(view(order, List.of()), true);
    }

    @Transactional(readOnly = true)
    public PageView<OrderView> customerOrders(long userId, int page, int size) {
        return pageDetails(orders.findByUserId(userId, CatalogService.page(page, size, NEWEST)));
    }

    @Transactional(readOnly = true)
    public PageView<OrderView> adminOrders(Status status, int page, int size) {
        if (status == null) {
            return pageDetails(orders.findAll(CatalogService.page(page, size, NEWEST)));
        }
        Sort sort = status == Status.DELIVERED || status == Status.CANCELLED ? NEWEST : OLDEST;
        return pageDetails(orders.findByStatus(status, CatalogService.page(page, size, sort)));
    }

    @Transactional(readOnly = true)
    public FulfillmentView fulfillment() {
        var totals = new EnumMap<Status, Long>(Status.class);
        orders.countByStatus().forEach(total -> totals.put(total.getStatus(), total.getCount()));
        return new FulfillmentView(Arrays.stream(Status.values())
                .map(status -> new FulfillmentCount(status, totals.getOrDefault(status, 0L))).toList());
    }

    @Transactional(readOnly = true)
    public OrderView customerOrder(long userId, long orderId) {
        return view(orders.findByIdAndUserId(orderId, userId).orElseThrow(missingOrder()));
    }

    @Transactional
    public OrderView cancel(long userId, long orderId) {
        return transition(orders.lockOwned(orderId, userId).orElseThrow(missingOrder()), Status.CANCELLED, Role.CUSTOMER);
    }

    @Transactional
    public OrderView adminStatus(long orderId, StatusInput input) {
        var order = orders.lockById(orderId).orElseThrow(missingOrder());
        if (input.version() != null) {
            CatalogService.requireVersion(input.version(), order.getVersion());
        }
        return transition(order, input.status(), Role.ADMIN);
    }

    private OrderView transition(ShopOrder order, Status target, Role actor) {
        Status current = order.getStatus();
        if (current == Status.CANCELLED && target == current) {
            return view(order);
        }
        if (!canTransition(current, target)) {
            throw ShopException.conflict("INVALID_TRANSITION", "Cannot change " + current + " to " + target + ".");
        }
        if (target == Status.CANCELLED) {
            var sorted = order.getItems().stream().sorted(Comparator.comparing(item -> item.getProduct().getId())).toList();
            for (OrderItem item : sorted) {
                Product product = lockProduct(item.getProduct().getId());
                if ((long) product.getStockQuantity() + item.getQuantity() > Integer.MAX_VALUE) {
                    throw ShopException.conflict("STOCK_LIMIT", "Reduce inventory before restoring stock for this order.");
                }
                boolean wasAvailable = product.isAvailable();
                product.restoreStock(item.getQuantity());
                ProductRestocked.publishIfAvailable(events, product, wasAvailable);
            }
        }
        order.changeStatus(target);
        statusEntries.save(new OrderStatusEntry(order, target, actor));
        orders.flush();
        return view(order);
    }

    static boolean canTransition(Status current, Status target) {
        return switch (current) {
            case PLACED -> target == Status.CONFIRMED || target == Status.CANCELLED;
            case CONFIRMED -> target == Status.SHIPPED || target == Status.CANCELLED;
            case SHIPPED -> target == Status.DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }

    private Product lockProduct(long productId) {
        return products.lockById(productId).orElseThrow(() -> ShopException.missing("Product"));
    }

    private PageView<OrderView> pageDetails(Page<ShopOrder> page) {
        var ids = page.getContent().stream().map(ShopOrder::getId).toList();
        if (ids.isEmpty()) {
            return new PageView<>(List.of(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
        }
        orders.fetchPageDetails(ids);
        var history = statusEntries.findByOrderIdInOrderById(ids).stream()
                .collect(Collectors.groupingBy(entry -> entry.getOrder().getId()));
        return PageView.from(page, order -> view(order, history.getOrDefault(order.getId(), List.of())));
    }

    private OrderView view(ShopOrder order) {
        return view(order, statusEntries.findByOrderIdInOrderById(List.of(order.getId())));
    }

    private OrderView view(ShopOrder order, List<OrderStatusEntry> history) {
        var lines = order.getItems().stream().map(item -> new OrderLine(item.getProduct().getId(),
                item.getProductName(), item.getQuantity(), item.getUnitPrice())).toList();
        var timeline = new ArrayList<OrderTimelineEntry>();
        timeline.add(new OrderTimelineEntry(Status.PLACED, Role.CUSTOMER, order.getCreatedAt()));
        history.stream().map(entry -> new OrderTimelineEntry(entry.getStatus(), entry.getActor(), entry.getOccurredAt()))
                .forEach(timeline::add);
        return new OrderView(order.getId(), order.getUser().getId(), order.getStatus(), order.getTotalAmount(),
                order.getShippingAddress(), order.getCreatedAt(), order.getVersion(), lines, List.copyOf(timeline));
    }

    private Supplier<ShopException> missingOrder() {
        return () -> ShopException.missing("Order");
    }
}
