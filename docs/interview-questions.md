# Interview questions

Use MiniShop to illustrate each answer. Follow a question with a failure case or a short test you could write.

## Core Spring

1. **What does inversion of control change?** The container creates and wires objects such as CartService, which declares dependencies in its constructor.
2. **Why use constructor injection?** It makes required dependencies explicit and lets ordinary unit tests instantiate the class with mocks.
3. **What typically happens if two constructors require each other’s beans?** Spring cannot finish constructing either one. Extract a shared responsibility or change the dependency direction.
4. **What is the default bean scope?** Singleton per application context. Services here keep request state in method variables.
5. **How does a prototype differ?** Spring creates one instance per request to the container. Injecting it into a singleton once does not create a fresh copy for each web request.
6. **When does DevSeed run?** Spring calls ApplicationRunner after initializing the app. The dev profile controls whether its bean exists.
7. **Why does proxy self-invocation matter?** Calling a method on this bypasses the proxy, so advice such as transactions, caching or timing on the callee may never run.

## Spring Boot

8. **What is a starter?** A curated dependency set. The Web starter brings Spring MVC, JSON support and embedded Tomcat.
9. **How is auto-configuration chosen?** Boot uses conditions on classpath, properties and beans, then supplies defaults such as a DataSource from the active profile.
10. **What does the Boot parent do for dependency versions?** It aligns compatible versions through dependency management. MiniShop pins springdoc separately.
11. **How do dev and test differ here?** Dev opens a file database and seeds demo data. Test uses an isolated memory database, recreates tables and skips the inventory job.
12. **Why bind ShopProperties?** It groups typed configuration and lets Boot resolve it from properties and environment-backed values.
13. **Which Actuator endpoints are exposed?** Health and info. Health reflects dependencies such as H2. Additional endpoint exposure and authorization are explicit choices.
14. **What makes a Boot jar executable?** The repackage goal adds the loader, application classes and nested runtime jars so java -jar can start MiniShop.

## MVC and REST

15. **Who routes an incoming API call?** After the security chain, DispatcherServlet finds a handler mapping and invokes the matching controller.
16. **When does Jakarta Validation run?** MVC validates a bound @Valid DTO before entering the controller. Database-backed stock checks remain in the service.
17. **Why separate request DTOs from entities?** The API controls editable fields and response shape without leaking password hashes, lazy proxies or internal relationships.
18. **Why are a new order and a replay identified by different status codes?** 201 identifies resource creation and includes Location, while 200 returns the existing resource for the repeated key.
19. **When does MiniShop return 400 versus 409?** Malformed or out-of-range input is 400. Valid input that conflicts with current state, such as insufficient stock, is 409.
20. **Why use a stable page record?** PageView exposes a small, controlled contract without depending on Spring Data’s persistence and serialization types.
21. **Why are product sort names allowlisted?** The mapping restricts API behavior to supported fields and adds a stable ID tiebreaker. It also avoids exposing arbitrary persistence paths.

## JPA and SQL

22. **How does a repository interface execute queries?** Spring Data builds a proxy and derives queries from method names or uses the declared JPQL.
23. **What is the persistence context?** Hibernate’s unit of work and identity map. One managed instance represents each loaded entity key within that context.
24. **What is dirty checking?** Hibernate compares managed changes at flush and generates SQL, as when CartItem.changeQuantity updates a line.
25. **What changes when open-in-view is disabled?** The request cannot rely on a persistence context after service work ends. The service maps DTOs while its transaction can still load needed associations.
26. **How could product listing cause N+1 queries?** Fetching a page and then lazily loading each category can add per-row queries. ProductRepository.search uses an entity graph.
27. **Why fetch order page details in two queries?** Paginating across joined collection rows can distort page boundaries. MiniShop selects order IDs first, then initializes all page collections in one query.
28. **What does cascade persist do for ShopOrder?** Saving a new order persists its transient item collection. It leaves shared products and users outside cascade removal.
29. **Why use both an email availability query and a unique constraint?** The query provides an early error. Only the database constraint can arbitrate two inserts that race after both queries return false.
30. **When might you choose native SQL over JPQL?** When a database-specific operation or plan needs direct SQL. Evaluate portability and add tests against that engine.
31. **What does the user/date index buy?** It can support a customer orders query by narrowing to owned rows and reducing the work needed to retrieve them by date.

## Security

32. **Where is password verification performed?** DaoAuthenticationProvider loads ShopPrincipal through UserDetailsService and checks the supplied password via BCrypt.
33. **What is the purpose of the BCrypt byte limit?** BCrypt accepts up to 72 bytes for password input. AccountService validates encoded UTF-8 length before hashing.
34. **Why protect login with CSRF?** A forged login could switch a victim into a session controlled by an attacker. Spring validates the header before processing sign-in.
35. **What changes after successful sign-in?** Spring rotates the session identifier and invalidates the old CSRF token. auth.js then fetches another token.
36. **What do HttpOnly and SameSite=Lax do?** HttpOnly blocks direct script reads of the session cookie. SameSite=Lax limits cross-site sends in many contexts. CSRF validation covers state changes.
37. **How does the server know which cart to load?** The authenticated ShopPrincipal contributes the user ID. Request bodies cannot choose a different customer.
38. **What distinguishes 401 from 403?** 401 means authentication is required or failed. 403 covers rejected CSRF and role checks for authenticated users.
39. **What changes if you move to JWT?** You need token issuance, claims validation, expiry and refresh, and a revocation strategy. Server sessions currently centralize that state.

## Transactions and concurrency

40. **Why is checkout transactional?** Order creation, inventory deduction and cart deletion must succeed or roll back together.
41. **What is the default propagation?** REQUIRED joins an existing transaction or starts one. REQUIRES_NEW creates a separate transaction, and NESTED can use savepoints.
42. **Does a checked exception always roll back?** By default a RuntimeException or Error causes rollback. Configure rollbackFor when checked exceptions represent atomic failures.
43. **What is pessimistic locking used for?** OrderService takes write locks before committing inventory or cancellation decisions, so competing transactions serialize at those rows.
44. **What does @Version protect?** Hibernate adds a version predicate to updates so an older entity state cannot overwrite a newer committed write.
45. **Why lock ordered product IDs?** Competing transactions that lock shared rows in the same order avoid cycles based on overlapping product picks.
46. **What happens when two customers buy the last unit?** One completes its locked checkout first. The next reads the reduced stock and receives a conflict.
47. **Why check a checkout key before reading the cart?** A previously completed order may have cleared the cart. The same key should still return that order.
48. **Why use order locking on cancellation?** A second transaction sees the new committed status before it can restore stock a second time.
49. **How does read committed differ from serializable?** Read committed prevents dirty reads. Serializable requires equivalent outcomes to a serial transaction order, often with retries. Exact mechanisms vary by database.
50. **Why does OrderAudit use AFTER_COMMIT?** It records committed order IDs only. The audit is an in-process log, so a crash can still lose a log line after commit.

## Testing

51. **What does @WebMvcTest load?** The MVC slice and relevant web infrastructure. CatalogMvcTest supplies mock service dependencies and imports the real filter configuration.
52. **What does @DataJpaTest load?** A persistence slice with entities, repositories and an embedded database. Repository tests invoke actual SQL and database constraints.
53. **Why use @SpringBootTest here?** Security, the shared transaction manager, listeners and real repositories must work together in MiniShopIntegrationTest.
54. **How does the rollback test know the failure happened late enough?** Its test listener throws on OrderCreated, which is published after the order flush and cart delete.
55. **Why should concurrency tests avoid a transaction around the whole test?** Fixtures need to be committed and visible, and each worker needs its own transaction. An outer fixture transaction can mask or block races.
56. **How can you test CSRF behavior more realistically?** Fetch a token with a session, send the actual header, authenticate, and verify the pre-login token fails after rotation.
57. **What should a browser smoke check add?** It validates real navigation, rendering, native form behavior, Fetch, cookies and the interaction between pages.

## Project design

58. **Why use a monolith for this demo?** Deployment and debugging are simpler, and order, cart and inventory share one transaction.
59. **Why not cache product stock?** Stock can change after every order and admin edit. The catalog reads current values and checkout revalidates with locks.
60. **Why cache categories?** They are read often and updated less. An after-commit listener clears the cache on changes.
61. **What would a distributed category cache require?** Invalidating or refreshing entries across running instances, with a consistent cache policy after transaction commit.
62. **What could break when moving from H2 to PostgreSQL?** SQL types, collation, lock behavior and query plans can differ. Run migrations and integration tests on the target database.
63. **Why snapshot historical product fields?** Later catalog edits must not rewrite what was purchased or charged. OrderItem stores name and unit price at placement.
64. **What could you add before handling real payments?** A payment state model, idempotent gateway integration, verified webhooks and recovery flows for partial fulfillment.
65. **Follow-up: when should you introduce migrations?** As soon as data and deployments need reproducible upgrades. Define the existing schema, apply ordered changes, and test upgrading old data.
