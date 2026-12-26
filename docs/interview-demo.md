# MiniShop interview demo

Allow about six minutes. Start the Java 21 app with the dev profile and open [the storefront](http://localhost:8080/). Use two isolated browser sessions, such as a regular window and a private window. The walkthrough assumes fresh demo data, where the Compact Umbrella is sold out and the Brass Pen and Ceramic Mug are available.

| Session | Email | Password |
| --- | --- | --- |
| Customer | `customer@minishop.test` | `customer-demo-21` |
| Admin | `admin@minishop.test` | `admin-demo-21` |

## 1. Place and fulfill an order

1. As the customer, add two Brass Pens and one Ceramic Mug, then place the order. Open **Order details** and show the placed timestamp.
2. As admin, open **Fulfillment**. Select **Placed** to show the oldest orders first. Confirm the order, select **Confirmed**, and mark it shipped. Select **Shipped** and mark it delivered.
3. Refresh the customer's order details. Show the dates and the customer or shop team for each recorded step.

Say: “The service locks the order row, checks the state transition and the version the admin saw, then writes the status and its timeline entry in one transaction. A stale update gets a 409. Orders created before timeline support still show their original placement timestamp. We only have exact timestamps for later changes recorded by this version.”

## 2. Show a restock alert

1. As the customer, open **Compact Umbrella** and choose **Notify me when in stock**. Open **Watchlist** and show that it is waiting for stock.
2. As admin, edit the umbrella in **Products and inventory** and set stock to **3**. Refresh the customer watchlist, then mark its new alert as read.
3. Increase stock from **3** to **4**. Refresh the watchlist and show that the read alert stays read.

Say: “The inventory row is locked while we check whether the item became available. A before-commit listener records the in-app alert in the inventory transaction. Both changes become visible together, and rollback removes both. Cancelling an order can also trigger an alert if it restores stock. The watchlist shows the latest alert for each followed item.”

## 3. Reorder at current prices

1. As admin, change the Brass Pen to **₹749.00** and **1** unit in stock. Optionally deactivate the Ceramic Mug to demonstrate an unavailable item.
2. In the customer's order, choose **Buy again**. Show the limited quantity, the price change from **₹649.00** to **₹749.00**, and any unavailable line. Open the cart to show the current total.
3. Click **Buy again** a second time. The cart is filled up to the original quantities where possible. Repeating the action does not add an extra copy of items already in the cart.

Say: “Order history is a snapshot. Reorder uses live prices and inventory, while keeping the original order intact. It locks the customer and then the products in ID order, just like checkout. The cart still does not reserve stock.”

## If the interviewer asks about failure cases

- **Can two admins confirm the same order?** Only one versioned write succeeds. The integration test runs two requests concurrently and verifies there is one confirmation entry.
- **Can an invalid step leak into the timeline?** The test attempts to move a confirmed order directly to delivered. It expects HTTP 409 and verifies both the order status and timeline.
- **What if a customer acknowledges an older alert just as new stock arrives?** The request includes the timestamp the customer saw. A newer alert stays unread.

Run the focused tests from the repository root.

~~~powershell
.\mvnw.cmd '-Dtest=MiniShopIntegrationTest' test
~~~

On Linux or macOS, use `./mvnw -Dtest=MiniShopIntegrationTest test`. The tests use isolated in-memory H2.
