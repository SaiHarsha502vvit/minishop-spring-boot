# Database and JPA

~~~mermaid
erDiagram
    USERS ||--o{ CART_ITEMS : owns
    USERS ||--o{ ORDERS : places
    CATEGORIES ||--o{ PRODUCTS : groups
    PRODUCTS ||--o{ CART_ITEMS : appears_in
    PRODUCTS ||--o{ ORDER_ITEMS : referenced_by
    ORDERS ||--|{ ORDER_ITEMS : contains
    ORDERS ||--o{ ORDER_STATUS_ENTRIES : records
    USERS ||--o{ RESTOCK_WATCHES : follows
    PRODUCTS ||--o{ RESTOCK_WATCHES : watched_by
    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar role
        timestamp created_at
    }
    CATEGORIES {
        bigint id PK
        varchar name UK
    }
    PRODUCTS {
        bigint id PK
        bigint category_id FK
        decimal price
        int stock_quantity
        boolean active
        varchar demo_key UK
        bigint version
    }
    CART_ITEMS {
        bigint id PK
        bigint user_id FK
        bigint product_id FK
        int quantity
    }
    ORDERS {
        bigint id PK
        bigint user_id FK
        decimal total_amount
        uuid checkout_key
        varchar status
        bigint version
    }
    ORDER_ITEMS {
        bigint id PK
        bigint order_id FK
        bigint product_id FK
        varchar product_name
        decimal unit_price
        int quantity
    }
    ORDER_STATUS_ENTRIES {
        bigint id PK
        bigint order_id FK
        varchar status
        varchar actor
        timestamp occurred_at
    }
    RESTOCK_WATCHES {
        bigint id PK
        bigint user_id FK
        bigint product_id FK
        timestamp watched_at
        timestamp notified_at
        boolean unread
    }
~~~

Each primary key names one row. Foreign keys require existing related rows. Category and user data live once, while `OrderItem` intentionally snapshots the sold name and unit price to preserve history. The cart pair `(user_id, product_id)` and checkout pair `(user_id, checkout_key)` are unique. The database enforces positive prices and quantities and nonnegative stock. `DECIMAL(12,2)` holds INR amounts. `Instant` models UTC timestamps.

`Product.demoKey` gives bundled demo products stable identities across restarts, even after an admin edits their names. Admin-created products leave this key empty.

The timeline uses the order's original creation timestamp for placement. Later transitions append a status entry with a unique order/status pair. The watchlist uses one row per customer/product pair and stores that watch's most recent alert. The product index on watches supports updating followers in one query when stock returns.

`Product` has indexes on category and active, and `ShopOrder` indexes user and creation time. Child indexes support cart/product and order/item lookups. Query plans and table sizes determine when an index pays off.

~~~sql
select p.name, c.name as category, p.stock_quantity
from products p join categories c on p.category_id = c.id
where p.active = true
order by p.name;

select oi.product_name, oi.quantity, oi.unit_price
from order_items oi join orders o on oi.order_id = o.id
where o.user_id = 1
order by o.created_at desc, oi.id;
~~~

Plain JDBC would map each result set and execute prepared INSERT and UPDATE statements explicitly. Spring Data derives methods such as `findByIdAndUserId`, and executes JPQL such as `ProductRepository.search` as SQL bound to parameters. A native query uses database SQL directly and can be appropriate for database-specific features. This project's search uses JPQL.

An entity can be transient, managed, detached or removed. Hibernate compares managed state at flush and emits versioned updates for `Product` and `ShopOrder`. Their lazy to-one associations load on access when needed. `ProductRepository.search` uses an entity graph for categories, and `ShopOrderRepository.fetchPageDetails` fetches items after paginating order IDs. Otherwise, iterating results can produce one extra query per parent. Cascade persist writes the new order's items, while those items never cascade deletion to shared products.

**Interview prompt.** Why keep soft-deactivated products? The catalog hides them, while foreign keys and order history stay intact. Try removing the product's category fetch graph in a local branch and comparing SQL logs for a page.

Dev uses a persistent H2 file with schema update. Tests use in-memory H2 and create-drop. H2 is convenient for a local demo. Production databases can differ in locking, collation, types, plans, concurrency and DDL behavior. Use migration scripts, backups and tests against the actual database when moving beyond the demo.
