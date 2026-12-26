# Testing

~~~sh
./mvnw clean verify
./mvnw -Dtest=MiniShopIntegrationTest test
~~~

In PowerShell use `.\mvnw.cmd` for both commands. Set `JAVA_HOME` to a Java 21 JDK if the wrapper picks up another version.

| Layer | What the tests check |
| --- | --- |
| Unit | `PricingTest` checks precision, bounds and availability. `AccountServiceTest` checks the BCrypt byte limit and concurrent duplicate normalization with Mockito |
| MVC slice | `CatalogMvcTest` checks invalid DTOs, malformed params and JSON responses for security failures |
| JPA slice | `ShopRepositoryTest` checks search relationships and database constraints |
| Dev fixtures | `DevSeedTest` checks all 30 product photos and verifies that catalog expansion preserves existing product IDs and admin edits |
| Full context | `MiniShopIntegrationTest` checks real CSRF, registration, roles, cart, checkout snapshot, replay, rollback, fulfillment transitions, watchlist alerts, reorder outcomes, ownership, admin and cache behavior |

Concurrency uses two workers, a start barrier and bounded waits. Workers each enter a transactional service through its Spring proxy. The last unit has one winner, two concurrent cancellations restore it once, and competing admin updates create one valid status entry. The rollback test throws from a synchronous test listener after checkout writes, then checks the cart, stock and order row via separate transactions.

## Browser checklist

1. Open `/`, filter and paginate the catalog, and open a product detail page. Confirm images render and sold-out products cannot be added.
2. Register a new customer, sign in, open a product again and add two units. Check the cart count. Update, remove and re-add a line.
3. Check out with an address and verify the confirmation and exact order total. Expand order details and cancel it. Confirm stock is restored in the product view.
4. Sign in as admin. Create and rename a category, create a product in it, edit stock, and deactivate the product. Check the public catalog in a signed-out window.
5. Place another customer order. As admin, confirm, ship and deliver it. Check the dashboard counts after each transition, then check the customer's full timeline.
6. Follow a sold-out product, restore stock as admin, and acknowledge the alert as the customer. Add extra units to the already available product and verify the read alert stays read.
7. Reorder from history after an admin changes a price, deactivates a product or reduces stock. Verify the cart and per-item result, then repeat the request with the same cart and stock.
8. Open the catalog and sign-in form at a narrow viewport and navigate by keyboard. Verify form controls, focus indication, and loading and failure messages.
9. Restart the packaged app with the same working directory. Verify a created customer can still sign in and their orders remain visible.

Use dev data for browser exercises. The Maven test profile uses a separate in-memory H2 database, and the browser checklist requires a running app.
