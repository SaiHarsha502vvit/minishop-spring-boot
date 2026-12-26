# MiniShop project handbook for interviews

Start here if you need to explain MiniShop from the browser through the database. Use the [README](../README.md) to run it with Java 21, the [six-minute demo](interview-demo.md) to practice presenting it, and the [question bank](interview-questions.md) to prepare for follow-ups.

## A one-minute project explanation

> I built a small single-vendor store with Java 21, Spring Boot, and a vanilla JavaScript frontend. Customers can browse, buy with cash on delivery, track or cancel eligible orders, follow sold-out products, and buy again. Admins manage the catalog and move orders through a fulfillment queue. Checkout uses current prices and ordered database locks so a retry cannot create a second order and two customers cannot both buy the last unit. The order timeline and restock alerts demonstrate transactional writes, and integration tests exercise those rules against H2.

## How the application fits together

The same Spring Boot process serves HTML, JavaScript and the REST API. The browser calls the API with Fetch. Spring Security filters run before Spring MVC, which binds JSON or query parameters to DTOs. The controller extracts the authenticated principal and delegates to a service. Spring Data repositories execute derived queries or JPQL through Hibernate, which uses JDBC to talk to H2. The service maps managed entities to DTOs before leaving the transaction. Jackson serializes the DTOs returned by MVC.

~~~text
Browser → Fetch → Tomcat → Security → Spring MVC → Service → JPA → H2
Browser ← JSON  ← Tomcat ← Spring MVC  ← DTO returned by service
~~~

A single deployable application keeps inventory, cart and order changes in one database transaction. Java 21 runs the application. Maven manages dependencies and creates an executable jar. Spring Boot configures Tomcat, Jackson and the datasource, while the application defines its business rules, filters and schema mappings. See the [component diagram](architecture.md) and [request traces](request-lifecycle.md).

### Screen and access map

| Screen | Who uses it | Main responsibilities |
| --- | --- | --- |
| `/` or `/index.html` | Visitor, customer, admin | Home, category filters, search, sorting, pagination, stock labels and customer quick add |
| `/product.html?id=…` | Visitor, customer, admin | Product photo, price, availability, related items, quantity selection and sold-out watch |
| `/register.html` and `/login.html` | Visitor | Create a customer account, start a session, and return to a product when sign-in began there |
| `/cart.html` | Customer | Read and edit quantities, remove items, clear the cart and review live totals |
| `/checkout.html` | Customer | Enter delivery address, review the cart and place a cash-on-delivery order |
| `/orders.html` | Customer | Own order history, item snapshots, status timeline, cancellation and Buy Again |
| `/watchlist.html` | Customer | Saved products, current availability, latest restock alerts, mark as read and unfollow |
| `/admin.html#orders` | Admin | Status counts, fulfillment queues, order details, transitions and cancellation |
| `/admin.html#products` and `/admin.html#categories` | Admin | Product, inventory and category management |
| `/swagger-ui.html`, `/v3/api-docs`, `/actuator/health`, `/actuator/info` | Local developer | Inspect API contracts and runtime health |

The HTML shells load from static resources. JavaScript builds the navigation and sends requests based on the signed-in role. Server-side authorization is the access boundary for data and actions, even when someone requests a shell page directly.

## 1. Storefront browsing and product pages

**What a shopper sees.** The dev catalog contains 30 products and five categories. Cards show a photo, category, INR price and availability. Visitors can search for a name or description, select a category, choose a sort order, toggle in-stock-only and move between pages. The product page shows related items in its own category. Signed-in customers can add from a card or select a quantity on the detail page.

**Where it happens.** [`catalog.js`](../src/main/resources/static/js/catalog.js) sends `GET /api/products` with query parameters. It stores the selected filters and page in the URL so refresh and browser back restore the browsing context. A request counter lets the newest catalog response win if a slower result arrives out of order. Product links preserve that context for the return link. The detail page requests up to five products for the same category, excludes the current product and shows up to four suggestions.

**Behind the query.** [`CatalogService.search`](../src/main/java/com/minishop/service/CatalogService.java) normalizes case, escapes wildcard characters and maps the requested sort to an allowed field. [`ProductRepository.search`](../src/main/java/com/minishop/repository/ProductRepository.java) filters active products for public callers. It optionally filters positive stock and fetches category data with an entity graph. `PageView` exposes page metadata and product DTOs. The backend caps a page at 50 items. An inactive product returns `404` on its public detail endpoint. A sold-out product can still appear so a customer can follow it.

**Interview follow-up.** Why fetch categories with the product page? The entity graph avoids loading a category in a separate query for each product. Why avoid caching stock? It can change after a checkout, cancellation or admin edit, and the stock returned by a browsing request is a snapshot in time.

**Show it.** Search for `ceramic`, sort by descending price, switch to a category, and refresh. Open a result and use its return link. Enable the stock filter under Travel and compare results with the sold-out Compact Umbrella visible.

## 2. Registration, login, logout and access control

**Registration.** [`AccountService.register`](../src/main/java/com/minishop/service/AccountService.java) strips and lowercases email, checks the password is 8–72 UTF-8 bytes, hashes with BCrypt, and writes the account with role `CUSTOMER`. The service checks for an existing email to give a useful error. A unique database constraint remains decisive when two requests race. The response contains identity fields.

**Login.** [`SecurityConfig`](../src/main/java/com/minishop/security/SecurityConfig.java) configures the form login filter for `POST /api/auth/login`. It accepts URL-encoded email and password. The authentication provider loads a `ShopPrincipal` through the user details service and verifies the BCrypt hash. Spring Security changes the session ID on authentication. The browser uses the identity response to choose the storefront or the admin page.

**CSRF and logout.** [`common.js`](../src/main/resources/static/js/common.js) fetches the header name and token from `/api/auth/csrf`, attaches them to write requests and refreshes a rejected CSRF token once. Login and logout also require CSRF. After they succeed, the client refreshes its token for the new session state. The session cookie is HttpOnly and SameSite Lax. Logout invalidates the authenticated session and clears the cookie.

**Two different checks.** The filter chain checks the caller's role. The service also scopes cart, order and watch lookups to the user ID from the principal. An authenticated customer calling an admin endpoint receives `403`. A customer looking up another user's order receives `404`, just like a missing order.

**Interview follow-up.** Authentication establishes identity. Authorization decides which actions that identity can take. CSRF checks that a write carrying the browser's session also has the appropriate token. Explain where each check runs with [the login trace](request-lifecycle.md#login).

**Show it.** Use two browser contexts to sign in as a customer and an admin. Inspect the login request and subsequent CSRF fetch in the Network tab. Compare an unauthenticated request with a signed-in customer requesting `/api/admin/fulfillment`.

## 3. Cart and live pricing

**What the customer can do.** Adding the same product increases the existing cart line. Updates set its quantity, and removal and clear affect only the customer's own cart. The cart shows the current unit price, quantity, line total, grand total, and whether each quantity can currently be purchased.

**Where it happens.** [`CartService`](../src/main/java/com/minishop/service/CartService.java) locks the user row before a cart mutation. Add and update also lock the target product and validate the resulting quantity against active stock. A unique user/product pair provides a database backstop. `snapshot` reads current prices from products and uses [`Pricing`](../src/main/java/com/minishop/service/Pricing.java) for decimal arithmetic. Cart reads can show a stale line after another customer buys stock. The UI tells the customer to update or remove it.

**Interview follow-up.** Inventory decreases when checkout commits. Holding units as soon as an item enters a cart would require expiration, release and recovery rules for abandoned carts. The tradeoff is that checkout has to recheck availability.

**Show it.** Add two units, update the line, then change the unit price as admin. Reload the cart to see the live total change. Reduce inventory below the requested quantity and check the unavailable message.

## 4. Cash-on-delivery checkout

**From click to commit.**

1. [`cart.js`](../src/main/resources/static/js/cart.js) shows delivery address and cart totals. It submits the address and a browser-generated checkout UUID. The tab keeps the address and key in session storage for retrying the same attempt, then clears them on success.
2. [`OrderController.checkout`](../src/main/java/com/minishop/controller/OrderController.java) validates the request DTO and passes the principal's user ID to [`OrderService.checkout`](../src/main/java/com/minishop/service/OrderService.java).
3. The service starts a transaction, locks the customer and checks the user/key pair. If an order already exists for that pair, it returns the earlier order with HTTP `200` before reading the cart.
4. For a new order, it reads product IDs and quantities, acquires product locks in ascending ID order, and checks each line against current availability. It calculates the authoritative amount with `BigDecimal`, using two decimal places for INR.
5. It inserts the order and item snapshots, deducts inventory, clears that customer's cart and publishes `OrderCreated`. One commit makes those changes visible together. A new order returns `201` and a `Location` header.

**What can fail.** An empty cart, an unavailable item or a total beyond the amount column's capacity returns a conflict. Invalid address or checkout-key input returns a bad request. If an unchecked exception aborts the transaction after writes, the order, stock and cart changes roll back together.

**Interview follow-up.** If the browser loses the success response, resending the same key returns the committed order. The unique checkout key is scoped to the customer. If two customers race for the final unit, each holds its own customer lock, but only one can lock and deduct the same remaining stock first. The second rechecks availability under the product lock.

**Show it.** Place an order and confirm that the cart clears. Use the [API examples](api.md#curl-session-walkthrough) to send the same UUID twice. File H2 preserves the committed order and its key across a restart.

## 5. Order history, snapshots and the timeline

**Order history.** The list and detail endpoints are customer-scoped. `ShopOrder` stores the shipping address, total, status, creation date, version and checkout key. `OrderItem` holds the product reference plus the purchased name, quantity and unit price. Changing the catalog later leaves the historical name and amount intact. The order page renders these snapshots and the delivery address.

**Timeline.** Placement uses the original order creation timestamp. Subsequent successful transitions append rows to [`OrderStatusEntry`](../src/main/java/com/minishop/entity/OrderStatusEntry.java). A row stores the status, actor role and timestamp. The service saves the row inside the same transaction as the order update. Orders from before timeline support show the original placement and transitions recorded since the feature was added. The current status remains available on the order itself.

**Interview follow-up.** Current status answers operational queries quickly, such as which orders are ready to ship. Append-only history answers how and when an order got there. The database restricts the pair of order and status to one entry because the state machine cannot revisit a status. The list query paginates orders first, then loads page items and timeline entries in batches.

**Show it.** Open an order and expand **Order details**. Change its status from a separate admin session, refresh the customer view, and point out both the current status and the timeline.

## 6. Admin fulfillment dashboard

**Cards and actions.** The dashboard cards show how many orders **currently** have a status. Clicking a card filters a queue. The buttons inside each order are the status-changing actions. Staff manually record dispatch and delivery in this demo.

| Current queue | Action on an order | Where it moves |
| --- | --- | --- |
| Placed | Confirm order | Confirmed |
| Confirmed | Mark shipped | Shipped |
| Shipped | Mark delivered | Delivered |
| Placed or Confirmed | Cancel order | Cancelled |
| Delivered or Cancelled | View details | Final state |

**Server behavior.** [`admin.js`](../src/main/resources/static/js/admin.js) gets status counts from `GET /api/admin/fulfillment` and pages from `GET /api/admin/orders?status=…`. Active queues are oldest-first. The all-orders view and final-state queues are newest-first. An action sends the target status and the version the admin saw to `PATCH /api/admin/orders/{id}/status`. `OrderService.adminStatus` locks the order, checks the version when supplied, validates the transition, and persists the change and history entry. The UI reloads queue counts and rows. An order leaves its previous filtered queue immediately on refresh.

**Interview follow-up.** Two admins using the same version can both read the old page, but the row lock serializes their writes. The first valid writer advances the order and its version. The next sees a stale version and gets `409`. The test verifies a single confirmation entry. An invalid jump such as Confirmed → Delivered also gets `409` and leaves the state and timeline untouched.

**Show it.** Start with one customer order, then use Placed → Confirm order, Confirmed → Mark shipped, and Shipped → Mark delivered. Move between the filters after each action. Empty queues are normal until orders reach those states.

## 7. Cancellation and stock restoration

**Who can cancel.** A customer can cancel their own order while it is Placed or Confirmed. Admins can cancel any order in those states. Shipped and Delivered orders cannot be cancelled.

**Why stock comes back once.** [`OrderService.transition`](../src/main/java/com/minishop/service/OrderService.java) runs with the order row locked. It locks the affected products in ascending ID order and restores each purchased quantity, changes the order state and appends the Cancelled timeline entry. A repeated customer cancellation sees the existing Cancelled state and returns it without restoring stock a second time. Stock restoration may also trigger a restock alert if a product becomes available.

**Interview follow-up.** The order lock protects the check-and-transition. Product locks protect inventory from simultaneous checkout or admin changes. If a later stock restoration fails, the whole cancellation rolls back, including earlier quantities and the status change.

**Show it.** Place a separate order, record stock, cancel it, and refresh. The status should remain Cancelled and the same product units should only be restored once.

## 8. Restock watchlist and in-app alerts

**What the customer can do.** Choose **Notify me when in stock** on an active sold-out product. Read alerts in the watchlist, acknowledge a specific alert, or stop watching. The same product can stay on the watchlist for future restocks. A watch row stores the latest alert and its unread flag.

**When an alert appears.** [`ProductRestocked.publishIfAvailable`](../src/main/java/com/minishop/event/ProductRestocked.java) runs after an admin inventory update or after cancellation restores units. It compares availability before and after the change. A product becomes available when it is active with positive stock. Raising stock from three to four keeps it available and creates no new alert. [`WatchlistService.recordRestock`](../src/main/java/com/minishop/service/WatchlistService.java) handles the event before commit and updates interested watchers in the same database transaction. Other sessions can read the alert after commit.

**Why it stays consistent.** A unique customer/product pair prevents duplicate watches. Different customers see only their own entries. The mark-read API accepts the alert timestamp displayed to the customer, so acknowledging an older alert leaves a newer one unread. If inventory changes roll back, the alert rolls back too.

**Interview follow-up.** A before-commit handler makes sense for an in-app row in the same database. Acknowledging a committed inventory change in an external email service would be a different boundary. An outbox could persist work in the same transaction and let a worker send it after commit.

**Show it.** Follow Compact Umbrella while it is sold out, set stock to three as admin, and refresh the watchlist. Mark the alert read. Raise stock to four and verify that the same alert stays read.

## 9. Buy Again from order history

**What it does.** Buy Again adds enough units to bring each available cart line up to the original order quantity, limited by current inventory. It preserves unrelated items and quantities already in the cart. The result shows items added, partially added, already present or unavailable. It shows a price change when the current unit price differs from the historical snapshot.

**Where it happens.** `POST /api/orders/{id}/reorder` delegates to [`CartService.reorder`](../src/main/java/com/minishop/service/CartService.java). The caller must own the order. The service locks the customer first and takes product locks in ID order, using the same ordering as checkout. It writes cart lines and returns the updated cart plus the per-item result. The original order, stock quantities and order history stay intact while the shopper decides whether to check out.

**Example.** The previous order contained three pens at ₹649 each. The cart has one pen, and current stock is two at ₹749 each. Buy Again adds one, reports limited stock and the changed price, and leaves two pens in the cart at today's price. Clicking again while stock is still two adds zero.

**Interview follow-up.** The retry behavior comes from filling a target quantity rather than adding a fixed quantity each time. If inventory later increases, a new attempt can fill more. This differs from checkout's stored request key, which always returns the previously committed order for the same customer and key.

**Show it.** Order two Brass Pens, reduce admin stock to one and change the price, then click Buy Again on the customer order. Click again to show the count holds steady with the same stock.

## 10. Catalog and inventory administration

**Products.** Admins can create products, edit descriptions, categories, prices, inventory and images, and activate or deactivate listings. Update requires the version returned by the last read. The service locks the product before comparing versions and reads the previous availability before applying the update. The API accepts existing bundled product image paths. New products created through the admin UI can use its bundled illustration choices, and an existing product's photo can be preserved during edits.

**Categories.** Admins can add or rename categories and delete categories without referenced products. A category used by any product, including an inactive one, returns `409` on deletion. Deactivation keeps the product row so old orders, carts and watches retain their references. Public requests immediately filter inactive products.

**Caching.** Category list reads use Spring's local in-memory cache. Category writes publish `CategoriesChanged`. The listener clears the category cache after commit, so rolled-back changes leave the previous valid cache in place. Live product inventory is queried from H2.

**Interview follow-up.** Pessimistic locking coordinates inventory reads and writes while a transaction is active. A submitted version detects that an admin acted on an older screen, even though their current write obtained a lock.

**Show it.** Create a category and product, then try deleting the in-use category. Edit stock from two admin windows loaded at the same version and show the stale update response. Deactivate the product and confirm it stays on the admin list while dropping out of public search.

## 11. Persistence, profiles and demo data

| Table | Why it exists |
| --- | --- |
| `users` | Customer/admin identity, normalized unique email and password hash |
| `categories` | Shared catalog grouping with unique names |
| `products` | Live description, price, inventory, visibility, photo and version |
| `cart_items` | Current per-customer quantities, one row per product |
| `orders` | Customer, address, state, total, version and customer-scoped checkout key |
| `order_items` | Product reference and purchased name, quantity and price |
| `order_status_entries` | Recorded post-placement status, actor role and date |
| `restock_watches` | One row per customer and product, with its latest alert and read state |

**Dev profile.** The app binds to loopback, uses the H2 file under `data/` and updates the schema. [`DevSeed`](../src/main/java/com/minishop/config/DevSeed.java) runs at startup to create missing demo users and products. Stable demo keys keep restarts from duplicating fixtures. Original fixtures that match their old identity can receive photos while retaining IDs and inventory. Existing account hashes remain in place after a seed password setting changes.

**Test profile.** Spring creates an isolated in-memory database and drops its schema at shutdown. Demo seeding and the scheduled report are out of this profile. Tests create their own customers and products.

**JPA mapping.** Foreign keys protect the relationships. Most to-one associations are lazy. A transaction supplies the persistence context and Hibernate detects changes to managed objects. A save or flush may write SQL before commit. Commit determines whether those writes become visible as completed changes. Explore the [ERD and query examples](database.md).

**Interview follow-up.** H2 makes the demo easy to run. To ship a production version, use explicit schema migrations, test queries and concurrency against the chosen database, manage credentials separately, and benchmark realistic workloads.

## 12. Validation, error responses and frontend recovery

**Validation layers.** [`ShopDtos`](../src/main/java/com/minishop/dto/ShopDtos.java) uses Jakarta Validation for required fields, lengths, positive quantities and price shape. Services validate rules that need current data, such as stock, version, checkout total, category references and allowed state transitions.

| HTTP result | Example in MiniShop |
| --- | --- |
| `200`, `201`, `204` | Read or update, create a resource, or finish an operation with no response body |
| `400` | Invalid DTO, malformed query or invalid sort |
| `401` | Sign-in required or credentials rejected |
| `403` | Wrong role or rejected CSRF token |
| `404` | Missing product, order, or entry outside the current customer's ownership |
| `409` | Unavailable stock, duplicate email, stale version or disallowed transition |

[`ApiExceptionHandler`](../src/main/java/com/minishop/exception/ApiExceptionHandler.java) maps controller and service failures to a consistent error shape. Security failures are written by the filter chain. The browser displays the error, disables the current action while it runs and redirects to sign-in for protected requests when appropriate. Responsive CSS, form labels, keyboard focus and live status messages support common browser interactions. Checkout retries use the saved UUID, while stale admin actions reload the current queue for a fresh decision.

**Interview follow-up.** Browser validation improves the interaction. The server must still validate every write because callers can invoke the API directly and stock or order status can change after a page loads.

## 13. Spring features, runtime checks and delivery

| Feature | Concrete implementation | Why it is there |
| --- | --- | --- |
| Constructor injection | Controllers and services receive dependencies through constructors | Makes dependencies visible and services easier to test |
| Transaction proxies | Spring wraps public transactional service calls | Coordinates reads, locks and writes within one business operation |
| After-commit audit | [`OrderAudit`](../src/main/java/com/minishop/event/OrderAudit.java) logs the order ID after checkout commits | Keeps rolled-back orders out of successful-order logs |
| Before-commit restock listener | `WatchlistService.recordRestock` updates follower alerts within the inventory transaction | Inventory and alert rows become visible together |
| AOP timing | [`ServiceTiming`](../src/main/java/com/minishop/aspect/ServiceTiming.java) times catalog search and checkout at debug level | Separates diagnostic timing from business logic and omits request payloads |
| Scheduled low-stock summary | [`InventoryReport`](../src/main/java/com/minishop/job/InventoryReport.java) counts active products at or under a configurable threshold, five by default | Demonstrates a background job with a fixed delay and dev-only default |
| Health and info | Actuator endpoints at `/actuator/health` and `/actuator/info` | Exposes startup health and application identity |
| OpenAPI | springdoc and [`OpenApiConfig`](../src/main/java/com/minishop/config/OpenApiConfig.java) generate API docs and describe login/logout endpoints and the CSRF header | Helps inspect request and response contracts and reproduce calls |
| Build and CI | [Maven POM](../pom.xml), Maven Wrapper and [GitHub Actions](../.github/workflows/ci.yml) | Runs `clean verify` with Java 21 and packages the executable jar |

**Interview follow-up.** A call through a Spring-managed proxy goes through transaction, cache or timing advice. A method call using `this` can bypass the advice attached to the callee. Explain which service entry point owns a business transaction before discussing the annotation.

## 14. Tests that prove the important claims

| Claim | Where to look |
| --- | --- |
| Monetary totals use exact decimal arithmetic and stock validation rejects invalid quantities | `PricingTest` |
| Registration handles BCrypt length and a concurrent duplicate insert | `AccountServiceTest` |
| Bad input and invalid CSRF get status codes and a consistent response | `CatalogMvcTest` and the real-session integration test |
| Database constraints and search work against actual tables | `ShopRepositoryTest` |
| Demo fixtures and images are reproducible and existing product edits survive startup | `DevSeedTest` |
| Checkout, rollback, last-unit race and cancellation restore the correct stock | `MiniShopIntegrationTest` |
| Invalid status jumps and competing admin edits leave one valid audit entry | `fulfillmentFiltersOrdersAndRecordsOnlySuccessfulStatusChanges` and `competingAdminUpdatesAppendOneEntryAndRepeatedCustomerCancellationDoesNotAppendAnother` |
| Watchlist alerts are private, roll back with inventory, and survive an acknowledgment of an older alert | `watchlistIsPrivateAndAlertsOnlyForCommittedReturnsToStock` and `orderCancellationAlsoNotifiesCustomersWatchingTheRestoredProduct` |
| Buy Again uses current price, handles partial availability, and protects ownership | `reorderTopsUpOnlyOwnedOrdersAndReportsCurrentPricesPartialAndUnavailableItems` |

The current feature set has 27 automated tests. The [test guide](testing.md) has commands and a browser checklist. Use an isolated database or fresh dev setup for the [demo walkthrough](interview-demo.md), especially if the demo product stock has already changed.

## Scope and production tradeoffs

| Current decision | What a production conversation should address |
| --- | --- |
| Cash on delivery and staff-recorded fulfillment | Payment reconciliation, carrier callbacks and which system owns each state |
| Embedded H2 with dev schema update | Versioned migrations, backups, larger datasets and integration tests against the chosen production database |
| Single-process sessions and category cache | Session storage across instances and distributed cache invalidation |
| In-app restock watchlist | Notification preferences, rate limits and delivery/retry rules if external messages are introduced |
| Local demo users and loopback deployment | Credential provisioning, TLS, audit retention and operational monitoring |

For practice, pick one feature and explain the user action, the handler and database rows involved, the transaction or security rule that protects it, and the test that proves the rule. The [14-day roadmap](learning-roadmap.md) turns that format into a study plan.
