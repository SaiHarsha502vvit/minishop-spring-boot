package com.minishop;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minishop.dto.ShopDtos.*;
import com.minishop.entity.Category;
import com.minishop.entity.Product;
import com.minishop.entity.ShopOrder.Status;
import com.minishop.entity.ShopUser;
import com.minishop.entity.ShopUser.Role;
import com.minishop.event.OrderCreated;
import com.minishop.exception.ShopException;
import com.minishop.repository.CategoryRepository;
import com.minishop.repository.ProductRepository;
import com.minishop.repository.ShopOrderRepository;
import com.minishop.repository.ShopUserRepository;
import com.minishop.service.CartService;
import com.minishop.service.CatalogService;
import com.minishop.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MiniShopIntegrationTest {
    private static final String PASSWORD = "example-password";
    private static final String ADDRESS = "24 Lake Road, Bengaluru 560001";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ShopUserRepository users;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired ShopOrderRepository orderRows;
    @Autowired PasswordEncoder passwords;
    @Autowired CartService cart;
    @Autowired CatalogService catalog;
    @Autowired OrderService orders;
    @Autowired TransactionTemplate transactions;
    @Autowired FailureSwitch failures;

    @Test
    void registrationLoginRealCsrfRoleAccessAndLogout() throws Exception {
        String email = unique() + "@example.test";
        var session = new MockHttpSession();
        mvc.perform(post("/api/auth/register").session(session).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        var input = Map.of("name", "Asha", "email", email.toUpperCase(), "password", PASSWORD, "role", "ADMIN");
        mvc.perform(write(post("/api/auth/register"), session, input))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("CUSTOMER")).andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(write(post("/api/auth/register"), session, input))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_IN_USE"));
        var saved = users.findByEmail(email).orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, saved.getPasswordHash())).isTrue();

        JsonNode preLogin = csrf(session);
        String beforeLoginId = session.getId();
        var loggedIn = login(email, session, preLogin);
        assertThat(loggedIn.getId()).isNotEqualTo(beforeLoginId);
        mvc.perform(get("/api/auth/me").session(loggedIn)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
        mvc.perform(get("/api/admin/products").session(loggedIn)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(loggedIn)
                        .header(preLogin.get("headerName").asText(), preLogin.get("token").asText()))
                .andExpect(status().isForbidden());
        mvc.perform(write(post("/api/auth/logout"), loggedIn, null)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void customerCartAndCheckoutAreScopedAndUseCurrentPrices() throws Exception {
        var customer = user(Role.CUSTOMER);
        var other = user(Role.CUSTOMER);
        var session = login(customer.getEmail());
        var otherSession = login(other.getEmail());
        var product = product(5);

        MvcResult first = mvc.perform(write(post("/api/cart/items"), session, new AddItem(product.getId(), 1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(29.90)).andReturn();
        long itemId = body(first).get("items").get(0).get("id").asLong();
        mvc.perform(write(put("/api/cart/items/" + itemId), otherSession, new SetQuantity(2)))
                .andExpect(status().isNotFound());
        mvc.perform(write(post("/api/cart/items"), session, new AddItem(product.getId(), 1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itemCount").value(2));
        mvc.perform(write(put("/api/cart/items/" + itemId), session, new SetQuantity(3)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itemCount").value(3));

        changeProduct(product, "Updated item", "39.90", 5, true);
        var checkout = new CheckoutInput(ADDRESS, UUID.randomUUID());
        MvcResult placed = mvc.perform(write(post("/api/orders"), session, checkout))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.totalAmount").value(119.70)).andReturn();
        int orderId = body(placed).get("id").asInt();
        mvc.perform(write(post("/api/orders"), session, checkout))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(orderId));
        mvc.perform(get("/api/cart").session(session)).andExpect(jsonPath("$.itemCount").value(0));
        assertThat(stock(product)).isEqualTo(2);
        mvc.perform(get("/api/orders/" + orderId).session(otherSession)).andExpect(status().isNotFound());
        mvc.perform(write(post("/api/orders/" + orderId + "/cancel"), otherSession, null))
                .andExpect(status().isNotFound());

        changeProduct(product, "New name", "80.00", 2, true);
        mvc.perform(get("/api/orders").session(session))
                .andExpect(jsonPath("$.items[0].items[0].productName").value("Updated item"))
                .andExpect(jsonPath("$.items[0].items[0].unitPrice").value(39.90));
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(write(post("/api/orders/" + orderId + "/cancel"), session, null))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        }
        assertThat(stock(product)).isEqualTo(5);
    }

    @Test
    void supportsRemoveAndClearAndRejectsStaleOrInactiveProducts() throws Exception {
        var customer = user(Role.CUSTOMER);
        var session = login(customer.getEmail());
        var product = product(3);
        long item = cart.add(customer.getId(), new AddItem(product.getId(), 2)).items().getFirst().id();
        changeProduct(product, product.getName(), "29.90", 1, true);
        mvc.perform(write(post("/api/orders"), session, new CheckoutInput(ADDRESS, UUID.randomUUID())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STOCK_UNAVAILABLE"));
        assertThat(cart.view(customer.getId()).itemCount()).isEqualTo(2);
        assertThat(stock(product)).isEqualTo(1);
        changeProduct(product, product.getName(), "29.90", 1, false);
        mvc.perform(get("/api/products/" + product.getId())).andExpect(status().isNotFound());
        mvc.perform(write(post("/api/cart/items"), session, new AddItem(product.getId(), 1)))
                .andExpect(status().isConflict());
        mvc.perform(write(delete("/api/cart/items/" + item), session, null)).andExpect(status().isNoContent());
        var another = product(2);
        cart.add(customer.getId(), new AddItem(another.getId(), 1));
        mvc.perform(write(delete("/api/cart"), session, null)).andExpect(status().isNoContent());
        mvc.perform(get("/api/cart").session(session)).andExpect(jsonPath("$.itemCount").value(0));
    }

    @Test
    void rollsBackOrderStockAndCartWhenAnErrorOccursAfterWrites() {
        var customer = user(Role.CUSTOMER);
        var product = product(3);
        cart.add(customer.getId(), new AddItem(product.getId(), 2));
        var checkout = new CheckoutInput(ADDRESS, UUID.randomUUID());
        failures.abort.set(true);
        try {
            assertThatThrownBy(() -> orders.checkout(customer.getId(), checkout))
                    .isInstanceOf(IllegalStateException.class).hasMessage("Injected checkout failure");
        } finally {
            failures.abort.set(false);
        }
        assertThat(stock(product)).isEqualTo(3);
        assertThat(cart.view(customer.getId()).itemCount()).isEqualTo(2);
        assertThat(orderRows.findByUserIdAndCheckoutKey(customer.getId(), checkout.checkoutKey())).isEmpty();
        assertThat(orders.checkout(customer.getId(), checkout).created()).isTrue();
        assertThat(stock(product)).isEqualTo(1);
    }

    @Test
    void lastItemCannotBeOversoldAndConcurrentCancellationRestoresItOnce() throws Exception {
        var first = user(Role.CUSTOMER);
        var second = user(Role.CUSTOMER);
        var product = product(1);
        cart.add(first.getId(), new AddItem(product.getId(), 1));
        cart.add(second.getId(), new AddItem(product.getId(), 1));

        var results = race(() -> tryCheckout(first.getId()), () -> tryCheckout(second.getId()));
        assertThat(results.stream().filter(result -> result != null).count()).isEqualTo(1);
        var order = results.stream().filter(result -> result != null).findFirst().orElseThrow();
        assertThat(stock(product)).isZero();
        assertThat(cart.view(first.getId()).itemCount() + cart.view(second.getId()).itemCount()).isEqualTo(1);

        var cancellations = race(() -> orders.cancel(order.customerId(), order.id()), () -> orders.cancel(order.customerId(), order.id()));
        assertThat(cancellations).extracting(OrderView::status).containsExactly(Status.CANCELLED, Status.CANCELLED);
        assertThat(stock(product)).isEqualTo(1);
    }

    @Test
    void categoryChangesInvalidateCacheAndReferencedCategoriesCannotBeDeleted() throws Exception {
        var session = login(user(Role.ADMIN).getEmail());
        String original = unique();
        String updated = original + " Renamed";
        assertThat(catalog.categories()).noneMatch(category -> category.name().equals(original));

        MvcResult created = mvc.perform(write(post("/api/admin/categories"), session, new CategoryInput(original)))
                .andExpect(status().isCreated()).andReturn();
        long id = body(created).get("id").asLong();
        assertThat(catalog.categories()).anyMatch(category -> category.name().equals(original));
        mvc.perform(write(put("/api/admin/categories/" + id), session, new CategoryInput(updated)))
                .andExpect(status().isOk());
        assertThat(catalog.categories()).noneMatch(category -> category.name().equals(original))
                .anyMatch(category -> category.name().equals(updated));
        mvc.perform(write(delete("/api/admin/categories/" + id), session, null)).andExpect(status().isNoContent());
        assertThat(catalog.categories()).noneMatch(category -> category.name().equals(updated));

        var used = product(3);
        mvc.perform(write(delete("/api/admin/categories/" + used.getCategory().getId()), session, null))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));
    }

    @Test
    void adminCanManageInventoryAndAdvanceOrdersWithinTheStateMachine() throws Exception {
        var admin = login(user(Role.ADMIN).getEmail());
        var customer = user(Role.CUSTOMER);
        var category = categories.save(new Category(unique()));
        var input = new ProductInput(category.getId(), "Admin pen", "Brass pen", new BigDecimal("25.50"),
                3, true, "/images/desk.svg", null);
        long productId = body(mvc.perform(write(post("/api/admin/products"), admin, input))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();

        var update = new ProductInput(category.getId(), "Admin pen", "Brass pen", new BigDecimal("25.50"),
                4, true, "/images/desk.svg", 0L);
        mvc.perform(write(put("/api/admin/products/" + productId), admin, update))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stockQuantity").value(4))
                .andExpect(jsonPath("$.version").value(1));
        mvc.perform(write(put("/api/admin/products/" + productId), admin, update))
                .andExpect(status().isConflict());

        cart.add(customer.getId(), new AddItem(productId, 1));
        var order = orders.checkout(customer.getId(), new CheckoutInput(ADDRESS, UUID.randomUUID())).order();
        String statusPath = "/api/admin/orders/" + order.id() + "/status";
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.DELIVERED, 0L)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.CONFIRMED, 0L)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.SHIPPED, 0L)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.SHIPPED, 1L)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        assertThatThrownBy(() -> orders.cancel(customer.getId(), order.id())).isInstanceOf(ShopException.class);
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.DELIVERED, 2L)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DELIVERED"));
        mvc.perform(get("/api/admin/orders").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/cart").session(admin)).andExpect(status().isForbidden());
        mvc.perform(write(delete("/api/admin/products/" + productId), admin, null)).andExpect(status().isNoContent());
        mvc.perform(get("/api/products/" + productId)).andExpect(status().isNotFound());
        assertThat(orders.customerOrder(customer.getId(), order.id()).items().getFirst().productName()).isEqualTo("Admin pen");
    }

    @Test
    void fulfillmentFiltersOrdersAndRecordsOnlySuccessfulStatusChanges() throws Exception {
        var customer = user(Role.CUSTOMER);
        var customerSession = login(customer.getEmail());
        var admin = login(user(Role.ADMIN).getEmail());
        long placedBefore = fulfillmentCount(Status.PLACED);
        long deliveredBefore = fulfillmentCount(Status.DELIVERED);
        var earlier = place(customer);
        var order = place(customer);
        String statusPath = "/api/admin/orders/" + order.id() + "/status";

        mvc.perform(get("/api/admin/fulfillment").session(customerSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/fulfillment").session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.statuses[0].count").value(placedBefore + 2));
        var queue = body(mvc.perform(get("/api/admin/orders").param("status", "PLACED").param("size", "50")
                .session(admin)).andExpect(status().isOk()).andReturn()).get("items");
        List<Long> queuedIds = queue.valueStream().map(row -> row.get("id").asLong()).toList();
        assertThat(queuedIds).containsSubsequence(earlier.id(), order.id());

        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.CONFIRMED, 0L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeline[1].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.timeline[1].actor").value("ADMIN"));
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.DELIVERED, 1L)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        mvc.perform(get("/api/orders/" + order.id()).session(customerSession))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.timeline.length()").value(2));
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.SHIPPED, 1L)))
                .andExpect(status().isOk());
        mvc.perform(write(patch(statusPath), admin, new StatusInput(Status.DELIVERED, 2L)))
                .andExpect(status().isOk());

        var view = orders.customerOrder(customer.getId(), order.id());
        assertThat(view.timeline()).extracting(OrderTimelineEntry::status)
                .containsExactly(Status.PLACED, Status.CONFIRMED, Status.SHIPPED, Status.DELIVERED);
        assertThat(view.timeline()).extracting(OrderTimelineEntry::occurredAt).isSorted();
        assertThat(fulfillmentCount(Status.PLACED)).isEqualTo(placedBefore + 1);
        assertThat(fulfillmentCount(Status.DELIVERED)).isEqualTo(deliveredBefore + 1);
    }

    @Test
    void competingAdminUpdatesAppendOneEntryAndRepeatedCustomerCancellationDoesNotAppendAnother() throws Exception {
        var customer = user(Role.CUSTOMER);
        var order = place(customer);
        Callable<String> confirm = () -> {
            try {
                orders.adminStatus(order.id(), new StatusInput(Status.CONFIRMED, 0L));
                return "CONFIRMED";
            } catch (ShopException error) {
                return error.code();
            }
        };
        assertThat(race(confirm, confirm)).containsExactlyInAnyOrder("CONFIRMED", "CONCURRENT_UPDATE");
        orders.cancel(customer.getId(), order.id());
        var repeated = orders.cancel(customer.getId(), order.id());
        assertThat(repeated.timeline()).extracting(OrderTimelineEntry::status)
                .containsExactly(Status.PLACED, Status.CONFIRMED, Status.CANCELLED);
        assertThat(repeated.timeline().getLast().actor()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void legacyOrderDisclosesKnownDatesWithoutInventingHistory() {
        var customer = user(Role.CUSTOMER);
        var order = place(customer);
        transactions.executeWithoutResult(status -> orderRows.findById(order.id()).orElseThrow().changeStatus(Status.SHIPPED));

        var prior = orders.customerOrder(customer.getId(), order.id());
        assertThat(prior.status()).isEqualTo(Status.SHIPPED);
        assertThat(prior.timeline()).containsExactly(new OrderTimelineEntry(Status.PLACED, Role.CUSTOMER, prior.createdAt()));
        var delivered = orders.adminStatus(order.id(), new StatusInput(Status.DELIVERED, prior.version()));
        assertThat(delivered.timeline()).extracting(OrderTimelineEntry::status)
                .containsExactly(Status.PLACED, Status.DELIVERED);
    }

    @Test
    void watchlistIsPrivateAndAlertsOnlyForCommittedReturnsToStock() throws Exception {
        var customer = login(user(Role.CUSTOMER).getEmail());
        var other = login(user(Role.CUSTOMER).getEmail());
        var admin = login(user(Role.ADMIN).getEmail());
        var product = product(0);
        String path = "/api/watchlist/" + product.getId();
        mvc.perform(get("/api/watchlist")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/watchlist").session(admin)).andExpect(status().isForbidden());
        mvc.perform(put(path).session(customer)).andExpect(status().isForbidden());
        for (int repeat = 0; repeat < 2; repeat++) {
            mvc.perform(write(put(path), customer, null)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.unread").value(false));
        }
        mvc.perform(get("/api/watchlist").session(customer)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(path).session(other)).andExpect(status().isNotFound());
        mvc.perform(write(put("/api/watchlist/" + product(2).getId()), customer, null)).andExpect(status().isConflict());

        transactions.executeWithoutResult(transaction -> {
            setStock(product, 3);
            transaction.setRollbackOnly();
        });
        assertThat(stock(product)).isZero();
        mvc.perform(get(path).session(customer)).andExpect(jsonPath("$.notifiedAt").isEmpty());

        long version = products.findById(product.getId()).orElseThrow().getVersion();
        mvc.perform(write(put("/api/admin/products/" + product.getId()), admin, productInput(product, 3, version)))
                .andExpect(status().isOk());
        var first = body(mvc.perform(get(path).session(customer)).andExpect(jsonPath("$.unread").value(true))
                .andReturn());
        Instant firstTime = Instant.parse(first.get("notifiedAt").asText());
        mvc.perform(write(patch(path + "/read"), other, new ReadWatchAlert(firstTime))).andExpect(status().isNotFound());
        mvc.perform(write(patch(path + "/read"), customer, new ReadWatchAlert(firstTime)))
                .andExpect(jsonPath("$.unread").value(false));
        setStock(product, 5);
        mvc.perform(get(path).session(customer)).andExpect(jsonPath("$.unread").value(false))
                .andExpect(jsonPath("$.notifiedAt").value(first.get("notifiedAt").asText()));

        setStock(product, 0);
        setStock(product, 1);
        var second = body(mvc.perform(write(patch(path + "/read"), customer, new ReadWatchAlert(firstTime)))
                .andExpect(jsonPath("$.unread").value(true)).andReturn());
        assertThat(Instant.parse(second.get("notifiedAt").asText())).isAfter(firstTime);
        mvc.perform(write(delete(path), customer, null)).andExpect(status().isNoContent());
        setStock(product, 0);
        setStock(product, 2);
        mvc.perform(get("/api/watchlist").session(customer)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void orderCancellationAlsoNotifiesCustomersWatchingTheRestoredProduct() throws Exception {
        var buyer = user(Role.CUSTOMER);
        var watcher = login(user(Role.CUSTOMER).getEmail());
        var product = product(1);
        cart.add(buyer.getId(), new AddItem(product.getId(), 1));
        var order = orders.checkout(buyer.getId(), new CheckoutInput(ADDRESS, UUID.randomUUID())).order();
        String path = "/api/watchlist/" + product.getId();
        mvc.perform(write(put(path), watcher, null)).andExpect(status().isOk());
        orders.cancel(buyer.getId(), order.id());
        mvc.perform(get(path).session(watcher))
                .andExpect(jsonPath("$.stockQuantity").value(1)).andExpect(jsonPath("$.unread").value(true));
    }

    @Test
    void reorderTopsUpOnlyOwnedOrdersAndReportsCurrentPricesPartialAndUnavailableItems() throws Exception {
        var customer = user(Role.CUSTOMER);
        var session = login(customer.getEmail());
        var other = login(user(Role.CUSTOMER).getEmail());
        var limited = product(10);
        var available = product(3);
        var inactive = product(3);
        var unrelated = product(3);
        cart.add(customer.getId(), new AddItem(limited.getId(), 3));
        cart.add(customer.getId(), new AddItem(available.getId(), 1));
        cart.add(customer.getId(), new AddItem(inactive.getId(), 1));
        var order = orders.checkout(customer.getId(), new CheckoutInput(ADDRESS, UUID.randomUUID())).order();
        changeProduct(limited, limited.getName(), "39.90", 2, true);
        changeProduct(inactive, inactive.getName(), "29.90", 2, false);
        cart.add(customer.getId(), new AddItem(limited.getId(), 1));
        cart.add(customer.getId(), new AddItem(unrelated.getId(), 1));
        String path = "/api/orders/" + order.id() + "/reorder";

        mvc.perform(write(post(path), other, null)).andExpect(status().isNotFound());
        mvc.perform(post(path).session(session)).andExpect(status().isForbidden());
        mvc.perform(write(post(path), session, null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].outcome").value("PARTIAL"))
                .andExpect(jsonPath("$.lines[0].addedQuantity").value(1))
                .andExpect(jsonPath("$.lines[0].originalUnitPrice").value(29.90))
                .andExpect(jsonPath("$.lines[0].currentUnitPrice").value(39.90))
                .andExpect(jsonPath("$.lines[1].outcome").value("ADDED"))
                .andExpect(jsonPath("$.lines[2].outcome").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.cart.itemCount").value(4))
                .andExpect(jsonPath("$.cart.total").value(139.60));
        mvc.perform(write(post(path), session, null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].addedQuantity").value(0))
                .andExpect(jsonPath("$.lines[1].outcome").value("ALREADY_IN_CART"))
                .andExpect(jsonPath("$.cart.itemCount").value(4));
        assertThat(stock(limited)).isEqualTo(2);
        assertThat(orders.customerOrder(customer.getId(), order.id()).totalAmount()).isEqualByComparingTo("149.50");
    }

    @Test
    void openApiAndActuatorAreAvailableAndTestDatabaseHasNoDemoAccounts() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/orders'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.requestBody.content['application/x-www-form-urlencoded']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/logout'].post.responses['204']").exists());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        assertThat(users.findByEmail("admin@minishop.test")).isEmpty();
    }

    private OrderView place(ShopUser customer) {
        var product = product(5);
        cart.add(customer.getId(), new AddItem(product.getId(), 1));
        return orders.checkout(customer.getId(), new CheckoutInput(ADDRESS, UUID.randomUUID())).order();
    }

    private long fulfillmentCount(Status status) {
        return orders.fulfillment().statuses().stream().filter(total -> total.status() == status)
                .findFirst().orElseThrow().count();
    }

    private void setStock(Product product, int stock) {
        long version = products.findById(product.getId()).orElseThrow().getVersion();
        catalog.updateProduct(product.getId(), productInput(product, stock, version));
    }

    private ProductInput productInput(Product product, int stock, long version) {
        return new ProductInput(product.getCategory().getId(), product.getName(), product.getDescription(),
                product.getPrice(), stock, true, product.getImagePath(), version);
    }

    private MockHttpSession login(String email) throws Exception {
        var session = new MockHttpSession();
        return login(email, session, csrf(session));
    }

    private MockHttpSession login(String email, MockHttpSession session, JsonNode token) throws Exception {
        var result = mvc.perform(post("/api/auth/login").session(session)
                        .header(token.get("headerName").asText(), token.get("token").asText())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("email", email).param("password", PASSWORD))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private JsonNode csrf(MockHttpSession session) throws Exception {
        return body(mvc.perform(get("/api/auth/csrf").session(session)).andExpect(status().isOk()).andReturn());
    }

    private JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private MockHttpServletRequestBuilder write(MockHttpServletRequestBuilder builder, MockHttpSession session, Object content)
            throws Exception {
        var token = csrf(session);
        builder.session(session).header(token.get("headerName").asText(), token.get("token").asText());
        if (content != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(content));
        }
        return builder;
    }

    private ShopUser user(Role role) {
        return users.saveAndFlush(new ShopUser("Test user", unique() + "@example.test", passwords.encode(PASSWORD), role));
    }

    private Product product(int stock) {
        var category = categories.save(new Category(unique()));
        return products.saveAndFlush(new Product(category, "Test product", "Test description",
                new BigDecimal("29.90"), stock, true, "/images/desk.svg"));
    }

    private void changeProduct(Product product, String name, String price, int stock, boolean active) {
        transactions.executeWithoutResult(status -> {
            var current = products.findById(product.getId()).orElseThrow();
            current.update(current.getCategory(), name, current.getDescription(), new BigDecimal(price),
                    stock, active, current.getImagePath());
        });
    }

    private int stock(Product product) {
        return products.findById(product.getId()).orElseThrow().getStockQuantity();
    }

    private OrderView tryCheckout(long userId) {
        try {
            return orders.checkout(userId, new CheckoutInput(ADDRESS, UUID.randomUUID())).order();
        } catch (ShopException error) {
            assertThat(error.code()).isEqualTo("STOCK_UNAVAILABLE");
            return null;
        }
    }

    private <T> java.util.List<T> race(Callable<T> left, Callable<T> right) throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> awaitStart(left, ready, start));
            var second = workers.submit(() -> awaitStart(right, ready, start));
            try {
                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                start.countDown();
                return java.util.Arrays.asList(first.get(12, TimeUnit.SECONDS), second.get(12, TimeUnit.SECONDS));
            } finally {
                workers.shutdownNow();
            }
        }
    }

    private <T> T awaitStart(Callable<T> work, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent work did not start");
        }
        return work.call();
    }

    private static String unique() {
        return UUID.randomUUID().toString();
    }

    @TestConfiguration
    static class FailureConfig {
        @Bean
        FailureSwitch failureSwitch() {
            return new FailureSwitch();
        }
    }

    static class FailureSwitch {
        final AtomicBoolean abort = new AtomicBoolean();

        @EventListener
        public void afterCheckoutWrites(OrderCreated event) {
            if (abort.get()) {
                throw new IllegalStateException("Injected checkout failure");
            }
        }
    }
}
