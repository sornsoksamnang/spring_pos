# POS System

A point-of-sale backend (Spring Boot + PostgreSQL) with a built-in cashier web app.

- **Cashiers** sign in, search products, build a sale, take cash / card / QR payment, give change and print an 80 mm receipt.
- **Admins** also manage products (stock and prices), staff accounts, and see reports: takings, best sellers, estimated profit, low stock.

Open the app at `/`. The API is documented at `/swagger-ui.html`.

## Run locally

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

The `dev` profile uses a local H2 database file and creates an admin account the first time it starts:
username `admin`, password `admin12345`. Then go to http://localhost:8080.

## Run in production

Set these environment variables (Render: see `render.yaml`):

| Variable | Required | What it is |
|---|---|---|
| `SPRING_DATASOURCE_URL` | yes | e.g. `jdbc:postgresql://host/db?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | yes | database user |
| `SPRING_DATASOURCE_PASSWORD` | yes | database password |
| `POS_JWT_SECRET` | yes | at least 32 random characters, e.g. `openssl rand -base64 48`. Changing it signs everyone out. |
| `POS_ADMIN_USERNAME`, `POS_ADMIN_PASSWORD` | first start | create the first admin when there are no users yet; ignored afterwards |
| `POS_TOKEN_LIFETIME` | no | how long a sign-in lasts, default `12h` |
| `POS_ALLOWED_ORIGINS` | no | other websites allowed to call the API, comma-separated; not needed for the built-in app |

Database changes are applied automatically at startup by Liquibase (`src/main/resources/db/changelog`).

## Who can do what

| | Cashier | Admin |
|---|---|---|
| Search products, sell, see receipts | own sales only | all sales |
| Add stock, set prices, create brands / models / colors / products | | yes |
| Reports, staff accounts | | yes |

## Main API endpoints

| Method | Path | |
|---|---|---|
| POST | `/auth/login` | `{username, password}` → `{token, expiresAt, user}`; send `Authorization: Bearer <token>` after |
| GET / PUT | `/auth/me`, `/auth/me/password` | current user, change own password |
| GET | `/products?q=&inStock=true` | search the catalogue |
| POST | `/sales` | sell: `{productSold:[{productId, numberOfUnit}], paymentMethod, amountPaid, discountAmount or discountPercent}` |
| GET | `/sales?from=&to=`, `/sales/{id}` | history and receipts |
| GET | `/reports/summary`, `/reports/daily`, `/reports/top-products`, `/reports/low-stock` | admin reports (`from` / `to` are `yyyy-MM-dd`) |
| GET / POST / PUT | `/users`, `/users/{id}`, `/users/{id}/password` | admin: staff accounts |

## Tests

```bash
./gradlew test
```
