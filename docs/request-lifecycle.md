# Request lifecycle

Tomcat parses HTTP, Spring Security runs first, then MVC resolves handler arguments and validation. Jackson converts DTOs. A repository proxy calls Hibernate, which binds SQL parameters and talks to H2 through JDBC.

## Login

~~~mermaid
sequenceDiagram
    participant JS as auth.js and common.js
    participant S as Security filter chain
    participant U as UserDetailsService
    participant R as ShopUserRepository
    participant D as H2
    JS->>S: GET /api/auth/csrf through AuthController
    S-->>JS: Session cookie and CSRF token
    JS->>S: POST /api/auth/login with form and CSRF
    S->>U: DaoAuthenticationProvider loads normalized email
    U->>R: findByEmail
    R->>D: SELECT from users
    D-->>R: User row
    U-->>S: ShopPrincipal
    S-->>JS: BCrypt match, rotated session ID and JSON identity
    JS->>S: GET /api/auth/csrf for a fresh token
~~~

The form login filter handles the POST inside `SecurityConfig`, so it bypasses MVC. Registration maps to `AuthController.register` and writes through `AccountService.register`. Invalid CSRF is rejected before password verification. A servlet-only implementation would wire these filters, password checks and session rotation manually.

## Catalog

~~~mermaid
sequenceDiagram
    participant J as catalog.js
    participant C as CatalogController
    participant S as CatalogService
    participant R as ProductRepository
    participant D as H2
    J->>C: GET /api/products
    C->>S: search(false, ...)
    S->>R: search with escaped LIKE and allowlisted PageRequest
    R->>D: SELECT products with categories and page bounds
    D-->>R: Result rows
    S-->>C: PageView of ProductView
    C-->>J: JSON rendered into DOM text
~~~

`CatalogService.categories` checks an in-memory cache. Product availability comes from the database. An invalid sort returns 400 before a query runs.

## Checkout

~~~mermaid
sequenceDiagram
    participant J as cart.js
    participant C as OrderController
    participant S as OrderService
    participant R as Repository proxies
    participant D as H2
    J->>C: POST /api/orders with address, CSRF and UUID
    C->>S: checkout(principal ID, DTO)
    S->>R: Lock user, find existing key, read cart
    R->>D: SELECT user FOR UPDATE, then lookups
    S->>R: Lock products in ID order
    R->>D: SELECT products FOR UPDATE
    S->>R: Save order/items, deduct stock and clear cart
    R->>D: INSERT, UPDATE and DELETE
    S->>S: Publish OrderCreated and commit
    S-->>C: OrderView and created flag
    C-->>J: 201 for new order, 200 for replay
~~~

Transaction advice wraps the service invocation. If stock changes while a cart is open, checkout returns 409 and the user can adjust the cart. If the client loses the success response, submitting the same key gives it the existing order.

**Exercise.** Open browser network tools, observe login's form body and compare it to a cart mutation's JSON body. Then trace both to their handler methods. Explain where a read-only `@Transactional` catalog call begins and ends.
