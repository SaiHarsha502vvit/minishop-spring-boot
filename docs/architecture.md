# Architecture

MiniShop is a single Maven module. Embedded Tomcat serves the static pages and delivers the API requests to Spring MVC. The browser and API share an origin, so cookies and CSRF headers work without a separate CORS policy.

~~~mermaid
flowchart LR
    B[Browser and Fetch] --> T[Embedded Tomcat]
    T --> F[Spring Security filter chain]
    F --> M[DispatcherServlet]
    M --> S[Static resource handler]
    M --> C[REST controllers]
    C --> L[Transactional services]
    L --> R[Spring Data repositories]
    R --> H[Hibernate and JDBC]
    H --> D[(H2)]
    L --> E[Transactional event listeners]
    E --> R
~~~

| Package | Where to look |
| --- | --- |
| `config` | `DevSeed` bootstraps demo data, `ShopProperties` binds configuration, `OpenApiConfig` describes session endpoints and CSRF |
| `security` | `SecurityConfig` configures filters and BCrypt, `ShopPrincipal` carries identity |
| `controller` | `AuthController`, `CatalogController`, `CartController`, `OrderController`, `WatchlistController`, `AdminController` map HTTP |
| `service` | `AccountService`, `CatalogService`, `CartService`, `OrderService`, `WatchlistService`, `Pricing` implement the use cases |
| `repository` and `entity` | Spring Data interfaces and eight JPA entity mappings, including timeline entries and restock watches |
| `dto` and `exception` | `ShopDtos` defines response boundaries, `ApiExceptionHandler` maps failures |
| `aspect`, `event`, `job` | Timing around selected calls, order and restock events, scheduled stock summary |

A servlet/JDBC version would require manual construction of controllers, DAO implementations, transaction demarcation and session checks. The application uses constructor injection, MVC converters and container-managed proxies for those responsibilities. Each transaction still needs an explicit business boundary. Returning DTOs inside it allows the persistence context to close before serialization.

A monolith keeps the stock, cart and order write in one database transaction. A distributed design would require an inventory reservation protocol and recovery from partially completed operations. A useful exercise is to draw the extra states and messages that would be needed if inventory ran in its own service.

**Interview prompt.** Why do MiniShop's event listeners use different phases? `WatchlistService.recordRestock` writes the alert row before commit so inventory and its alert succeed or roll back together. `OrderAudit.afterCommit` logs after commit so a failed checkout never produces a successful-order log. Category cache invalidation also runs after commit.
