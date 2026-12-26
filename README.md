# MiniShop

MiniShop is a single-vendor e-commerce demo for Java and Spring Boot interview practice. It pairs a Spring MVC API with a responsive, same-origin storefront.

- Browse 30 demo products across Desk, Home, Kitchen, Outdoors and Travel, with product photography, shareable catalog filters, and current availability.
- Register and sign in as a customer, edit your cart, place a cash-on-delivery order in INR, view history and cancel eligible orders.
- Manage categories, product listings, inventory and order status with the admin account.
- Track order progress, work through the admin fulfillment queue, follow sold-out items for in-app restock alerts, and buy again from order history at current prices.
- See session authentication, BCrypt, CSRF, role and ownership checks, JPA queries, transactions, version checks and row locks in a working application.
- Explore OpenAPI, Actuator, category caching, transactional events, AOP timing and scheduled stock summaries.

## Run locally

Install a **Java 21 JDK** and Git. The Maven Wrapper downloads Maven and project dependencies on its first run. The app runs with embedded Tomcat and H2. A database server, Node and a frontend build step are unnecessary.

### Linux, macOS or WSL

~~~sh
git clone https://github.com/SaiHarsha502vvit/minishop-spring-boot.git
cd minishop-spring-boot
./mvnw clean verify
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
~~~

### Windows PowerShell

~~~powershell
git clone https://github.com/SaiHarsha502vvit/minishop-spring-boot.git
Set-Location minishop-spring-boot
.\mvnw.cmd clean verify
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=dev'
~~~

After `clean verify`, you can also start the executable jar from the project directory.

~~~sh
java -jar target/minishop-1.0.0.jar --spring.profiles.active=dev
~~~

| Resource | URL |
| --- | --- |
| Storefront | [http://localhost:8080/](http://localhost:8080/) |
| Admin | [http://localhost:8080/admin.html](http://localhost:8080/admin.html) |
| Swagger UI | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| OpenAPI JSON | [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs) |
| Health | [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health) |

### Demo sign-in

| Role | Email | Password |
| --- | --- | --- |
| Customer | `customer@minishop.test` | `customer-demo-21` |
| Admin | `admin@minishop.test` | `admin-demo-21` |

These are public development-only passwords. Use the dev profile on a local machine. Set `MINISHOP_CUSTOMER_PASSWORD` and `MINISHOP_ADMIN_PASSWORD` before first startup to seed alternative passwords. Existing accounts keep their password hashes.

When an existing dev database first runs the expanded catalog, startup adds the new demo products. Original fixtures that still match their original name, category and illustration receive the new photo on the same product ID. Demo keys prevent later restarts from duplicating those products or resetting their inventory, pricing or visibility.

### Local data and settings

| Setting | Default |
| --- | --- |
| Spring profile | `dev` |
| `server.port` | `8080` |
| Dev database | `./data/minishop.mv.db` relative to the working directory |
| Test database | Isolated in-memory H2 |
| `shop.low-stock-threshold` | 5 units or fewer |
| `shop.inventory-report-interval` | `PT5M` in dev |
| `shop.inventory-report-enabled` | `true` in dev, `false` in tests |

**Resetting deletes every local user, product, cart and order.** Stop the app, back up the database if needed, then delete only the database file and restart. Dev seeding will recreate the sample data.

~~~sh
rm ./data/minishop.mv.db
~~~

~~~powershell
Remove-Item -LiteralPath .\data\minishop.mv.db
~~~

If the build selects an older JDK, set `JAVA_HOME` and check the wrapper version output. If port 8080 is busy, pass `--server.port=8081` to the jar. If H2 reports a locked file, stop the other app instance or run from a different working directory. Use the app's own origin and freshly fetched CSRF tokens when calling write endpoints.

## Project layout

~~~text
src/main/java/com/minishop/
  config/ security/ controller/ service/ repository/ entity/
  dto/ exception/ aspect/ event/ job/
src/main/resources/
  application*.properties
  static/              Nine HTML pages, vanilla JS, CSS and bundled product imagery
src/test/java/com/minishop/
  controller/ repository/ service/ and full-context tests
docs/                  Learning guide and verification checklist
.github/workflows/     Java 21 Maven verification
~~~

## Study the project

- [Project handbook](docs/project-handbook.md) explains every customer and admin feature, the code behind it, failure cases and interview talking points.
- [Architecture](docs/architecture.md), [database](docs/database.md), and [request lifecycle](docs/request-lifecycle.md)
- [Spring concepts](docs/spring-concepts.md), [business rules](docs/business-rules.md), and [API walkthrough](docs/api.md)
- [Testing](docs/testing.md), [interview questions](docs/interview-questions.md), and a [14-day roadmap](docs/learning-roadmap.md)
- [Six-minute interview demo](docs/interview-demo.md) for fulfillment, restock alerts and reordering

MiniShop uses a local single-process cache and file H2 in dev. The order flow is cash on delivery. Payment gateways, tax, shipping integration, account recovery, distributed operation, and deployment hardening are outside the learning scope. Review the [database guide](docs/database.md) before applying its locking and DDL examples to another database.
