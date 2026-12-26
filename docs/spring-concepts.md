# Spring concepts in MiniShop

| Concept | Problem and plain Java approach | Spring implementation and runtime behavior |
| --- | --- | --- |
| IoC and DI | Hand-construct services and repositories in dependency order | `MiniShopApplication` scans components. Beans such as `CartService` declare constructor dependencies, and the container supplies them |
| Lifecycle and Boot | Write container bootstrap, configure Tomcat and pools manually | Boot starters and conditions on classpath/properties assemble MVC, Tomcat, DataSource and JPA. `DevSeed` runs as an ApplicationRunner after initialization |
| MVC and validation | Parse routes, JSON and constraint failures by hand | `CartController` binds path variables and records, Jackson decodes JSON, `@Valid` invokes Jakarta Validation, and `ApiExceptionHandler` formats errors |
| Persistence | Bind JDBC parameters and map results manually | `ProductRepository.search` is JPQL executed by a Spring Data proxy. Hibernate tracks changes and uses entity graphs for selected associations |
| Transactions | Share a JDBC connection and arrange rollback on every failed path | `OrderService.checkout` uses an invocation proxy to open or join a transaction. Commit flushes pending writes. Internal calls on the same object bypass advice |
| Locking | Issue ordered row locks and write version predicates in SQL | `ProductRepository.lockById` translates pessimistic write locking. JPA version predicates detect competing writes on entities with `@Version` |
| Security | Process sessions, credentials and access rules in custom servlet filters | `SecurityConfig` uses Spring Security's filter chain, `DaoAuthenticationProvider`, BCrypt and the default session-backed CSRF repository |
| Configuration | Pass environment variables through custom parsers | `ShopProperties` binds typed settings. Dev activates seeding and file H2. Test separates the database and disables scheduling |
| AOP | Wrap calls and time each entry point manually | `ServiceTiming.time` times catalog search and checkout without recording inputs or credentials. Only calls through the proxy are advised |
| Cache | Maintain a map and coordinate invalidation with writes | `CatalogService.categories` uses a concurrent in-memory cache, and a transactional listener clears it after category writes commit |
| Events | Wire stock and audit side effects into each write path | `OrderAudit` handles `OrderCreated` AFTER_COMMIT. `WatchlistService` handles `ProductRestocked` BEFORE_COMMIT so stock and alert rows commit together |
| Scheduling | Manage an executor and task lifecycle yourself | `InventoryReport.report` uses fixed delay after each run. A property condition keeps the bean and scheduling out of tests |
| Actuator | Implement and secure diagnostics endpoints individually | Boot health checks include the DataSource. Health and info are exposed. Metrics can reveal internals and should be enabled with explicit access rules |
| Testing | Provision servlet, repository and database fixtures manually | Mockito tests service logic. MVC and JPA slices load specific infrastructure. `MiniShopIntegrationTest` wires all application layers |

Spring MVC is built on the Servlet API. Spring Data and Hibernate still use JDBC. Spring Boot assembles conventions and configures integrations, while Spring Framework provides the container, AOP, transactions and MVC. Constructor cycles fail during bean creation and usually point to coupled responsibilities. Prototype beans create a new instance per lookup, which is unnecessary for stateless request services.

Isolation controls allowable observations between transactions. Read committed avoids dirty reads. Repeatable read and serializable impose stronger guarantees, with database-specific details. REQUIRED joins or opens a transaction, REQUIRES_NEW suspends the outer transaction, and NESTED can use savepoints where supported. Most service methods here use REQUIRED. Read-only transactions express intent and can influence flushing, but ownership and authorization still require explicit checks.

Session cookies point to server-side state and support straightforward invalidation. A JWT can carry signed claims across services, but expiration, renewal, revocation and storage become design decisions. Cookie-based JWTs still need CSRF considerations. Try designing that alternative on paper.

**Failure to trace.** A 403 can originate in security before MVC sees a request. A bad DTO reaches MVC and returns a field error. A stock conflict reaches a transactional service and maps to 409. Follow one of each with a breakpoint, then explain which layer owns the decision in an interview.
