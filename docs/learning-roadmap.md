# Fourteen-day roadmap

This plan assumes you can read Java classes, interfaces, records, exceptions and collections. Start with the [project handbook](project-handbook.md). Run the app daily and try each change on a throwaway branch.

| Day | Read and trace | Exercise | Mock interview prompt |
| --- | --- | --- | --- |
| 1 | `pom.xml`, `MiniShopApplication`, README | Start the wrapper and run the app from its packaged jar | What do parent BOMs and starters each provide? |
| 2 | `DevSeed` and profile properties | Override a seed credential in a fresh demo database | When does an ApplicationRunner execute? |
| 3 | `CatalogController` and `ShopDtos` | Add a deliberately invalid query and inspect the response | How do MVC argument resolvers and converters differ? |
| 4 | `ProductRepository.search` and `Product` | Compare JPQL and a hand-written JDBC SELECT | Where is SQL generated and parameters bound? |
| 5 | `ShopOrder` and `OrderItem` | Draw the ERD and inspect why snapshots are stored | Which data is normalized and which data is duplicated on purpose? |
| 6 | `SecurityConfig`, `ShopPrincipal`, `AuthController` | Watch cookie and token exchange during login | How do session fixation and CSRF defenses differ? |
| 7 | `AccountService` and `AccountServiceTest` | Test email case folding and a multibyte password | Why is an email existence query insufficient by itself? |
| 8 | `CartService` and `Pricing` | Reprice a product and compare an old order, Buy Again and the cart | Why do carts and reorders use live prices while old orders keep snapshots? |
| 9 | `OrderService.checkout` | Draw SQL lock order and rehearse a lost response | What makes retries idempotent across app restarts? |
| 10 | `OrderService.transition` and `admin.js` | Follow an order through all fulfillment queues and try an invalid jump through the API | Why are queue filtering and order transitions treated separately? |
| 11 | Checkout rollback and concurrency integration tests | Recreate a last-unit collision, then run the competing admin transition test | Why must workers use separate transactions? |
| 12 | `WatchlistService`, `OrderAudit` and `ServiceTiming` | Follow a sold-out item and compare before-commit alerts, after-commit logs and timing | Why do in-app alerts and the order audit use different transaction phases? |
| 13 | `common.js`, `cart.js`, `InventoryReport` and CI | Inspect retry behavior and change the report interval locally | Which state would become distributed with two servers? |
| 14 | Architecture, API and business rules | Do a live customer/admin demo and explain one real failure | Where would you introduce schema migrations and why? |

For each mock interview, carry one request from browser to SQL and back, describe the likely failure, then explain how a plain servlet/JDBC implementation would handle the same concern. Close with a test or exercise that validates your answer.
