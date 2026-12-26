# Fourteen-day roadmap

This plan assumes you can read Java classes, interfaces, records, exceptions and collections. Run the app daily and try each change on a throwaway branch.

| Day | Read and trace | Exercise | Mock interview prompt |
| --- | --- | --- | --- |
| 1 | `pom.xml`, `MiniShopApplication`, README | Start the wrapper and run the app from its packaged jar | What do parent BOMs and starters each provide? |
| 2 | `DevSeed` and profile properties | Override a seed credential in a fresh demo database | When does an ApplicationRunner execute? |
| 3 | `CatalogController` and `ShopDtos` | Add a deliberately invalid query and inspect the response | How do MVC argument resolvers and converters differ? |
| 4 | `ProductRepository.search` and `Product` | Compare JPQL and a hand-written JDBC SELECT | Where is SQL generated and parameters bound? |
| 5 | `ShopOrder` and `OrderItem` | Draw the ERD and inspect why snapshots are stored | Which data is normalized and which data is duplicated on purpose? |
| 6 | `SecurityConfig`, `ShopPrincipal`, `AuthController` | Watch cookie and token exchange during login | How do session fixation and CSRF defenses differ? |
| 7 | `AccountService` and `AccountServiceTest` | Test email case folding and a multibyte password | Why is an email existence query insufficient by itself? |
| 8 | `CartService` and `Pricing` | Trace the server decision when an active line loses stock | Why does adding to cart avoid reserving inventory? |
| 9 | `OrderService.checkout` | Draw SQL lock order and rehearse a lost response | What makes retries idempotent across app restarts? |
| 10 | `OrderService.transition` | Try every explicit transition with a unit test | Why can cancellation be repeated safely? |
| 11 | Checkout rollback and concurrency integration tests | Recreate a collision with three users and two units | Why must workers use separate transactions? |
| 12 | `CatalogService` events, `OrderAudit` and `ServiceTiming` | Observe after-commit and timing logs in dev | What is the effect of calling a proxied method via `this`? |
| 13 | `common.js`, `cart.js`, `InventoryReport` and CI | Inspect retry behavior and change the report interval locally | Which state would become distributed with two servers? |
| 14 | Architecture, API and business rules | Do a live customer/admin demo and explain one real failure | Where would you introduce schema migrations and why? |

For each mock interview, carry one request from browser to SQL and back, describe the likely failure, then explain how a plain servlet/JDBC implementation would handle the same concern. Close with a test or exercise that validates your answer.
