# Business rules

~~~mermaid
stateDiagram-v2
    [*] --> PLACED
    PLACED --> CONFIRMED
    CONFIRMED --> SHIPPED
    SHIPPED --> DELIVERED
    PLACED --> CANCELLED
    CONFIRMED --> CANCELLED
    DELIVERED --> [*]
    CANCELLED --> [*]
~~~

Customers can cancel their own eligible orders. Admins can advance or cancel any eligible order. A second customer cancellation returns the existing CANCELLED order without changing inventory. An admin request carrying a stale version can receive 409 even if a competing request already cancelled the order.

- Cart writes and checkout lock the user row first. Adding and changing quantity also lock the target product before checking stock. Carts record intent without reserving inventory.
- Checkout checks the user/key pair while holding the user lock, then reads the cart as product IDs and quantities. It locks each product in ascending ID order before loading stock and prices. That ordering prevents cycles between checkouts that overlap on multiple products.
- Cancellation locks the order first, then locks the affected products in ascending ID order before restoring stock. Checkout never locks an existing order to place a fresh one. Version fields protect concurrent versioned writes, including product changes made by admins during checkout.
- The checkout total is the sum of locked prices times quantities using `BigDecimal`. Order items snapshot name and price. The total and snapshot remain unchanged when the catalog changes.
- One transaction saves the order/items, deducts stock and clears the cart. An unchecked exception after any of those statements rolls back all of them. The audit logger runs after commit.
- Customer detail and cancellation scope the order lookup to the current principal. Another user's ID returns 404. The UUID checkout key is useful only with the original customer's session.

| Situation | Outcome |
| --- | --- |
| Two users check out the final unit | One commits, the other sees unavailable stock |
| Same user retries after a lost response | Same order, regardless of later cart changes |
| Cart contains a deactivated product | Cart identifies the stale line, checkout fails with 409 |
| Admin edits while inventory changes | Version mismatch yields 409, refresh before retrying |
| Referenced category deletion | 409, reassign products before deleting |
| Failure restoring a later order item | The cancellation rolls back all earlier stock changes |

## Fulfillment and timeline

The admin filters show the **current** state of each order. The fulfillment action is on the order itself. A placed order can be confirmed, a confirmed order can be marked shipped, and a shipped order can be marked delivered. Staff record the milestones manually. Active queues put older orders first. When an order transitions, the service saves the new state and the timeline entry in one transaction. The older placement timestamp comes from the order row. A legacy order's past transitions may have no timeline entries.

## Restock watchlist

One customer can follow the same sold-out product once. An admin update or cancellation may make a product available if it is active with positive stock. Only a change from unavailable to available publishes `ProductRestocked`. A before-commit listener updates subscribed watches so the inventory change and the latest alert become visible together. Acknowledgment applies to the alert timestamp the customer saw, so it leaves any newer alert unread.

## Buy Again

The reorder endpoint requires ownership of the original order. It locks the customer and the products in ascending ID order, then fills the cart up to the purchased quantities subject to current availability. It retains unrelated lines and quantities already present, uses current prices, and reports each line's outcome. A repeated call with the same cart and stock adds no extra units. Inventory is deducted only when a new checkout commits.

With JDBC, implement the same boundaries with one connection, explicit `commit` and `rollback`, and ordered lock queries. `@Transactional` delegates this lifecycle to Spring. The default REQUIRED propagation joins an existing transaction. A new transaction for an inventory deduction could commit independently and leave inconsistent stock. Isolation determines what ordinary reads can see. The explicit locks coordinate these critical writes even when the database uses read committed.

**Interview prompt.** Why does checkout read cart projections before product locks? The projection avoids preloading product entities into Hibernate's persistence context before their current state is locked. Try adding a concurrent test involving multiple overlapping products and opposite cart insertion orders.
