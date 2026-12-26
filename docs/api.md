# HTTP API

Endpoints are same-origin at `http://localhost:8080`. OpenAPI JSON is at `/v3/api-docs`, with forms and JSON schemas in Swagger UI at `/swagger-ui.html`. Authentication uses a session cookie. Include the current CSRF header with **every** POST, PUT, PATCH and DELETE. Fetch a fresh token after sign-in and sign-out. The login endpoint takes URL-encoded fields, and all other request bodies use JSON.

| Method and path | Body, purpose and success status |
| --- | --- |
| GET /api/auth/csrf | Public. Returns `{headerName, token}` |
| POST /api/auth/register | `{name, email, password}` → identity, 201 |
| POST /api/auth/login | Form fields `email` and `password` → identity, 200 |
| POST /api/auth/logout | Signed-in session → 204 |
| GET /api/auth/me | Signed-in identity `{id, name, email, role}` |
| GET /api/categories | Public category list |
| GET /api/products | Public active products. `q`, `categoryId`, `page`, `size`, `sort`, `inStock` (defaults to false) |
| GET /api/products/{id} | Public active product detail |
| GET /api/cart | Customer cart with current totals and purchasable flags |
| POST /api/cart/items | `{productId, quantity}` increments one product's quantity, 200 |
| PUT /api/cart/items/{id} | `{quantity}` replaces quantity, 200. ID refers to cart line |
| DELETE /api/cart/items/{id} | Remove owned cart line, 204 |
| DELETE /api/cart | Clear cart, 204 |
| POST /api/orders | `{shippingAddress, checkoutKey}` → order, 201 new or 200 replay |
| GET /api/orders | Customer order page, including item snapshots |
| GET /api/orders/{id} | Owned order detail |
| POST /api/orders/{id}/cancel | Cancel owned eligible order and return its current view |
| POST /api/orders/{id}/reorder | Top up the cart from an owned order → current cart and per-item outcomes, 200 |
| GET /api/watchlist | Customer's watched items, availability and latest alerts |
| GET /api/watchlist/{productId} | Owned watch detail, 404 if absent |
| PUT /api/watchlist/{productId} | Follow an eligible sold-out product or return an existing watch, 200 |
| PATCH /api/watchlist/{productId}/read | `{notifiedAt}` acknowledges the matching alert, 200 |
| DELETE /api/watchlist/{productId} | Stop following the product, 204 |
| GET /api/admin/products | Product page including inactive entries, same filters |
| POST /api/admin/products | Product input → created product, 201 |
| PUT /api/admin/products/{id} | Product input with current version → updated product, 200 |
| DELETE /api/admin/products/{id} | Deactivate product, optional `version` query parameter, 204 |
| POST /api/admin/categories | `{name}` → category, 201 |
| PUT /api/admin/categories/{id} | `{name}` → updated category, 200 |
| DELETE /api/admin/categories/{id} | Delete unused category, 204 |
| GET /api/admin/orders | Admin order page. Optional `status` filters the queue |
| GET /api/admin/fulfillment | Counts by order status, including empty queues |
| PATCH /api/admin/orders/{id}/status | `{status, version}` → updated order, 200. Version optional, recommended for stale edit detection |

Customer and admin endpoints require the corresponding role. Page numbers start at zero, the API default is 12, and the maximum requested size is 50. Product sorting accepts `name`, `price`, `-price`, and `newest`. Page responses have `items`, `page`, `size`, `totalElements`, and `totalPages`. Amounts are INR JSON numbers and timestamps are UTC ISO-8601 strings.

Order responses include a timeline of placement and recorded status changes. Active fulfillment queues sort oldest first. Reorder keeps unrelated cart lines and returns ADDED, PARTIAL, ALREADY_IN_CART or UNAVAILABLE per original line, with the original and current price when available. It fills up to the ordered quantity subject to live stock. Watchlist reads acknowledge a specific alert timestamp so an older acknowledgment cannot clear a newer alert.

~~~json
{
  "categoryId": 1,
  "name": "Task Notebook",
  "description": "Heavyweight dot-grid paper",
  "price": 349.00,
  "stockQuantity": 12,
  "active": true,
  "imagePath": "/images/desk.svg",
  "version": 0
}
~~~

Product images may use `/images/desk.svg`, `/images/kitchen.svg`, `/images/outdoors.svg` or an existing bundled WebP under `/images/products/`. Product creation can omit the version. An order created with a new key returns a `Location` header with its customer API path. Reusing the same key returns the original order without changing inventory.

Errors share `timestamp`, `status`, `code`, `message`, `path`, and optional `fieldErrors`. Expect 400 for invalid input, 401 for missing authentication or invalid credentials, 403 for role or CSRF failures, 404 for missing/unowned resources, and 409 for conflicts such as unavailable stock, stale versions or duplicate email.

## Curl session walkthrough

The examples use a POSIX shell (Git Bash works on Windows), `curl`, and `jq`. Choose a product ID from the catalog that has available stock. Use a fresh UUID for an independent order. Repeat the same UUID to try replay.

~~~sh
base=http://localhost:8080
jar=$(mktemp)
refresh_csrf() {
  csrf=$(curl -fsS -b "$jar" -c "$jar" "$base/api/auth/csrf")
  header="$(printf '%s' "$csrf" | jq -r .headerName): $(printf '%s' "$csrf" | jq -r .token)"
}
refresh_csrf
curl -fsS -b "$jar" -c "$jar" -H "$header" \
  --data-urlencode email=customer@minishop.test \
  --data-urlencode password=customer-demo-21 "$base/api/auth/login"
refresh_csrf
curl -fsS "$base/api/products?size=4" | jq '.items[] | {id,name,stockQuantity}'
curl -fsS -b "$jar" -H "$header" -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":1}' "$base/api/cart/items"
curl -fsS -b "$jar" -H "$header" -H 'Content-Type: application/json' \
  -d '{"shippingAddress":"42 Lake Road, Bengaluru 560001","checkoutKey":"fdaf25e3-79f5-4f00-8144-b325f767b412"}' \
  "$base/api/orders"
curl -fsS -b "$jar" "$base/api/orders" | jq .
curl -fsS -b "$jar" -c "$jar" -X POST -H "$header" "$base/api/auth/logout"
refresh_csrf
rm -f "$jar"
~~~
