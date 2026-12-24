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
| Open / close own shift, find and add customers | yes | yes |
| Online orders: confirm, mark ready, cancel, ring up | yes | yes |
| Hold and continue sales, find an IMEI, put cash in or out of own drawer | yes | yes |
| Give a discount above the limit in Settings | with an admin's sign-in | yes |
| Refund, exchange or void a sale, close someone else's shift | | yes |
| Promotions, suppliers, purchase orders, expenses, stock counts, branches, activity log | | yes |
| Add stock, correct stock, set prices and barcodes, create brands / models / colors / products | | yes |
| Reports, CSV exports, stock history, store settings, staff accounts | | yes |

## Main API endpoints

| Method | Path | |
|---|---|---|
| POST | `/auth/login` | `{username, password}` → `{token, expiresAt, user}`; send `Authorization: Bearer <token>` after |
| GET / PUT | `/auth/me`, `/auth/me/password` | current user, change own password |
| GET | `/products?q=&inStock=true` | search the catalogue |
| POST / PUT | `/models`, `/models/{id}` | admin: `{brandId, name}` adds a model (no duplicate names in a brand); `{name}` renames it and its products |
| POST | `/products` | admin: create a product in one step: `{modelId or brandName/brandId + modelName, colorId or colorName, salePrice, openingStock, unitCost, barcode, imagePath}`; new brand / model / colour names are created, existing ones reused whatever the case |
| POST | `/sales` | sell: `{productSold:[{productId, numberOfUnit}], paymentMethod, amountPaid, discountAmount or discountPercent}`; admins may add `saleDate` to record an earlier sale (never a future one) |
| GET | `/sales?from=&to=`, `/sales/{id}` | history and receipts |
| GET | `/reports/summary`, `/reports/daily`, `/reports/top-products`, `/reports/low-stock` | admin reports (`from` / `to` are `yyyy-MM-dd`) |
| GET / POST / PUT | `/users`, `/users/{id}`, `/users/{id}/password` | admin: staff accounts |
| GET / PUT | `/settings` | store name, address, phone, receipt footer, VAT % (added after discount), riel per dollar; PUT is admin |
| POST | `/sales` (cash) | `amountPaid` in dollars and/or `amountPaidKhr` in riel; `customerId` optional. Riel is compared to the total rounded to 100 riel |
| POST | `/sales/{id}/refunds`, `/sales/{id}/void` | admin: `{items:[{productId, numberOfUnit}], reason}` or `{reason}`; units go back to stock |
| GET / POST / PUT | `/customers?q=`, `/customers/{id}`, `/customers/{id}/sales` | find, add (anyone) and edit (admin) customers |
| POST / GET | `/shifts`, `/shifts/current`, `/shifts/current/close`, `/shifts/{id}/close`, `/shifts` | open with a cash count, close with dollars + riel counted; `current` is 204 when none is open |
| GET / PUT / POST | `/products/barcode/{code}`, `/products/{id}/barcode`, `/products/{id}/adjust`, `/products/{id}/movements` | scan lookup, set barcode, correct stock with a reason, stock history |
| GET | `/exports/sales.csv`, `/exports/sale-items.csv`, `/exports/products.csv` | admin: CSV for Excel (UTF-8 with BOM) |
| GET | `/shop/info`, `/shop/brands`, `/shop/colors`, `/shop/products?q=&brand=&color=&minPrice=&maxPrice=&inStock=&sort=`, `/shop/products/{id}`, `/shop/products/{id}/variants` | **public, no sign-in**: store details and products that have a price (no cost, barcode or exact stock above 5) |
| POST / GET | `/shop/orders`, `/shop/orders/{code}` | **public**: `{name, phone, note, items:[{productId, quantity}]}` reserves for pickup (max 5 of each, 10 products, 3 open orders per phone); returns an 8-letter code to track it. Stock is only taken when the order is rung up |
| POST | `/shop/account/register`, `/shop/account/login` | **public**: shopper accounts. `{name, phone, password}` (8+ characters) or `{phone, password}` → `{token, expiresAt, account}`. A shopper token only opens `/shop/account/**`, never the staff API. Sending it with `POST /shop/orders` puts the order on the account |
| GET | `/shop/account/me`, `/shop/account/orders` | **shopper token**: own details; own orders, newest first (only orders placed while signed in) |
| PUT | `/shop/account/me`, `/shop/account/me/password` | **shopper token**: `{name}`; `{currentPassword, newPassword}` |
| GET / POST | `/orders?status=`, `/orders/counts`, `/orders/{id}`, `/orders/{id}/status`, `/orders/{id}/complete` | staff: online orders go New → Confirmed → Ready, or Cancelled with a reason; `complete` takes the payment like `/sales` and returns the receipt (an order already paid by KHQR is rung up as a QR sale for what was paid) |
| POST / GET | `/shop/orders/{code}/khqr` | **public**: POST gives the order's KHQR (the same one again while it can be paid); GET polls it, 204 before one exists |
| GET / POST / GET | `/payments/khqr`, `/payments/khqr`, `/payments/khqr/{id}` | staff: `{enabled}`; `{amount}` makes a KHQR for the register; poll it until `PAID`, then `POST /sales` with `paymentMethod: QR` and `khqrPaymentId` |
| POST | `/orders/{id}/verify-payment` | staff: ask Bakong now whether the order's KHQR was paid (past the daily limit, once per 10s) → `{paid, message}` |

### Added later

| Method | Path | |
|---|---|---|
| POST | `/sales` | also takes, per product, `serials` (one IMEI per unit when the product tracks them) and `discountAmount`; and `otherPayments:[{method: CARD or QR, amount, khqrPaymentId}]` (split payment, `paymentMethod` pays the rest), `redeemPoints`, `clientId` (the same id twice returns the first sale), `offline` with `saleDate` up to 7 days back, `expectedTotal` (409 when it differs), `discountApproval:{username, password}` |
| POST | `/sales/{id}/refund-quote`, `/sales/{id}/exchange` | admin: what a refund comes to; `{returned:{items, reason}, sale}` takes goods back and sells others in one step |
| POST | `/sales/{id}/refunds` | `method` says how the money goes back; required for a split sale |
| GET / POST / PUT | `/serials/{imei}`, `/products/{id}/serials`, `/products/{id}/tracking` | look a phone up; numbers in stock; admin: add numbers, `{tracksSerial, warrantyMonths}` |
| PUT | `/products/{id}/active` | admin: discontinue (`{active:false}`) or put back on sale |
| GET / POST | `/held-sales`, `/held-sales/{id}/resume`, `/held-sales/{id}/discard` | sales put aside, per branch |
| POST / GET | `/shifts/current/cash`, `/shifts/{id}/cash` | `{type: IN or OUT, amount, reason}` |
| GET / POST / PUT | `/branches`, `/branches/{id}`, `/branches/stock/{productId}`, `/branches/transfers`, `/branches/stock-count` | changes are admin. Staff sell from the stock of their own branch (`branchId` on `/users`); `availableUnit` is all branches together, `branchUnit` your own |
| GET / POST / PUT | `/promotions`, `/suppliers`, `/purchase-orders`, `/purchase-orders/{id}/receive`, `/purchase-orders/{id}/cancel` | admin |
| GET / POST / DELETE | `/expenses`, `/activity`, `/reports/staff` | admin: expenses (counted in `netProfit`), who did what, sales by cashier and branch |
| POST | `/orders/{id}/refund` | admin: record that a cancelled, paid order's money was given back |

Five wrong passwords for one username lock it for 5 minutes (kept in memory, so a restart clears it).

Dates use the server's clock. If it doesn't run on Cambodian time, set `TZ=Asia/Phnom_Penh`, or "today" in reports
will be off.

## KHQR payments (Bakong)

Shoppers can pay an online order in advance, and the register can take a QR sale, with a Bakong KHQR
for the exact amount. Works like CEC-Electronic, and reads the same `.env` names
(`BAKONG_ACCOUNT_USERNAME`, `BAKONG_ACCOUNT_NAME`, `BAKONG_PROD_BASE_API_URL`, `BAKONG_QR_EXPIRY_SECONDS`,
`BAKONG_CHECK_INTERVAL_SECONDS`, `BAKONG_DAILY_CHECK_LIMIT`, `BAKONG_MERCHANT_CITY`) as well as these:

```bash
export BAKONG_ACCOUNT_ID=your_name@bank     # the Bakong account paid into: the shop offers KHQR once this is set
export BAKONG_ACCESS_TOKEN=...              # from https://api-bakong.nbc.gov.kh/register, renew every 90 days
export BAKONG_MERCHANT_NAME="Your Shop"     # optional: the name banking apps show (store name if empty)
```

As in CEC, the QR is made locally, so the account alone shows it in the shop. Confirming a payment needs the
token; the startup log says whether it works and when it expires. Without a working token, payments aren't
confirmed automatically (staff check the customer's bank receipt), "Verify payment" says why, and the register
keeps its plain QR sale.

The QR is made on the server (`util/Khqr`, byte-for-byte the same as the CEC-Electronic integration); Bakong's
`check_transaction_by_md5` is then asked whether it was paid. A self-registered token allows about 100 checks a
day, so the server asks about one QR at most every `BAKONG_CHECK_EVERY` (15s) and at most
`BAKONG_DAILY_CHECK_LIMIT` (90) times a day in all, however often pages poll. Shop payments keep being checked
every 5 minutes for 2 hours after the shopper closes the page. A QR is only marked expired once Bakong says it
wasn't paid; "couldn't ask" leaves it open, so a payment is never lost to a network error or the quota.

## Tests

```bash
./gradlew test
```
