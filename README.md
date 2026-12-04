# Loan E-commerce – Backend (MVP 1)

REST API for a product catalog used for loan sanction. **There are no payments or money transactions.**
Customers browse products publicly. Loan agents add products to a cart and place an order for a customer.
A super admin (or anyone given the permission) approves or rejects orders and manages everything else.

Java 21 · Spring Boot 3.3 · Spring Security (stateless JWT) · Spring Data MongoDB · springdoc (Swagger) ·
Testcontainers · Docker. Database: MongoDB Atlas. Files: Azure Blob Storage. Hosting: Azure Container Apps.

## Quick start (local)

Requirements: JDK 21, Maven 3.9+, and Docker (for MongoDB and for the integration tests).

### Option A: everything in Docker

```bash
docker compose up --build
```

API on <http://localhost:8080>, Swagger UI on <http://localhost:8080/swagger-ui.html>.
The compose file uses the `dev` profile, so **OTP codes are printed in the API log** (look for `[DEV ONLY]`).
The super admin is `9999999999` / `admin@example.com` unless you override `SUPER_ADMIN_MOBILE` / `SUPER_ADMIN_EMAIL`.

### Option B: run the app with Maven

```bash
docker run -d --name loan-mongo -p 27017:27017 mongo:7.0
cp .env.example .env        # then edit it; see the table below
set -a; source .env; set +a
export MONGODB_URI=mongodb://localhost:27017/loan_ecommerce
mvn spring-boot:run
```

### Log in (dev profile)

```bash
curl -X POST localhost:8080/api/auth/otp/request -H 'Content-Type: application/json' \
     -d '{"identifier":"9999999999","channel":"SMS"}'
# read the 6-digit code from the API log, then:
curl -X POST localhost:8080/api/auth/otp/verify -H 'Content-Type: application/json' \
     -d '{"identifier":"9999999999","otp":"123456"}'
# -> {"accessToken": "...", "refreshToken": "...", ...}   use:  Authorization: Bearer <accessToken>
```

## Configuration (environment variables)

Nothing secret is hard-coded. `.env.example` lists everything.

| Variable | Required | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | no (`dev`) | `dev` logs OTPs; `prod` sends them (email via Azure Communication Services, SMS via your provider) |
| `MONGODB_URI` | **yes** | MongoDB Atlas connection string |
| `JWT_SECRET` | **yes** | HMAC secret, at least 32 bytes. Also keys the OTP hash. Changing it logs everyone out |
| `SUPER_ADMIN_MOBILE` | **yes** | Super admin login mobile (seeded at first startup, always has all permissions) |
| `SUPER_ADMIN_NAME`, `SUPER_ADMIN_EMAIL` | no | Super admin name and optional email login |
| `CORS_ALLOWED_ORIGINS` | no | Comma-separated Next.js origins (default `http://localhost:3000`) |
| `ACS_CONNECTION_STRING`, `ACS_SENDER_ADDRESS` | prod | Azure Communication Services email |
| `SMS_PROVIDER`, `SMS_API_KEY`, `SMS_TEMPLATE_NAME` | prod | SMS OTP via 2Factor (see "SMS provider" below) |
| `SMS_API_URL`, `SMS_SENDER_ID` | prod | Optional: override the 2Factor URL, or settings for `SMS_PROVIDER=generic` |
| `AZURE_BLOB_CONNECTION_STRING`, `AZURE_BLOB_CONTAINER` | for image upload | Azure Blob Storage |
| `SWAGGER_ENABLED` | no | Swagger UI; on in dev, off by default in prod |
| `PORT` | no | Default 8080 |

## Permissions (per user, no roles)

The super admin gives each user an individual list of permissions. There are no role defaults.
Every endpoint is guarded with `@PreAuthorize("hasAuthority('…')")` except the public and login endpoints.

`PRODUCT_VIEW` `PRODUCT_MANAGE` `CATEGORY_MANAGE` `BRANCH_MANAGE` `USER_MANAGE` `CUSTOMER_VIEW` `CUSTOMER_ADD`
`ORDER_CREATE` `ORDER_VIEW_OWN` `ORDER_VIEW_ALL` `ORDER_APPROVE` `DASHBOARD_VIEW`

The access token (30 min) carries the permission list. **A permission change reaches the user at their next token
refresh** (at most 30 minutes), because refresh re-reads the user from the database. Blocking a user deletes their
refresh tokens immediately; an access token already issued works until it expires (max 30 minutes).

## API overview

Swagger UI lists every request and response. Errors always look like
`{ "timestamp", "status", "error", "code", "message", "path", "details?" }` with 400/401/403/404/409/429 as appropriate.

| Area | Endpoints | Needs |
|---|---|---|
| Auth | `POST /api/auth/otp/request`, `/otp/verify`, `/refresh`, `/logout` | public |
| Me | `GET /api/me` | any login |
| Public | `GET /api/public/products` (q, category, sort, page, size), `/products/{slug}`, `/categories`, `/cities`, `/branches?city=`, `/agents?city=&branch=` | public |
| Users | `POST/GET /api/admin/users`, `GET /{id}`, `PUT /{id}/permissions`, `POST /{id}/block`, `/unblock` | `USER_MANAGE` |
| Branches | `/api/admin/branches` CRUD; `GET/POST /{id}/agents`; `PUT /{id}/agents/{agentId}/profile` | `BRANCH_MANAGE` (+ `USER_MANAGE` for agents) |
| Categories | `/api/admin/categories` CRUD | `CATEGORY_MANAGE` |
| Products | `/api/admin/products` CRUD (delete = set INACTIVE), `POST /api/admin/images` (JPEG/PNG/WebP, max 5 MB) | `PRODUCT_MANAGE` |
| Customers | `GET /api/customers/search?mobile=` or `?customerId=`, `POST /api/customers` | `CUSTOMER_VIEW` / `CUSTOMER_ADD` |
| Cart | `GET/PUT/DELETE /api/cart`, `POST /items`, `DELETE /items/{productId}`, `PUT /customer` | `ORDER_CREATE` |
| Orders | `POST /api/orders`, `GET /api/orders` (status, from, to), `GET /{id}`, `POST /{id}/approve`, `POST /{id}/reject` | `ORDER_CREATE`, `ORDER_VIEW_OWN` or `ORDER_VIEW_ALL`, `ORDER_APPROVE` |
| Dashboard | `GET /api/dashboard/summary`, `/orders-by-month?months=12` | `DASHBOARD_VIEW` |
| Audit | `GET /api/admin/audit-logs` (entity, entityId, actorId) | `USER_MANAGE` |
| Site settings | `GET /api/public/settings` → `{theme, menuStyle}` (public); `GET /api/admin/settings`, `PUT /api/admin/settings/theme` `{theme: TRUST_BLUE \| SUNRISE \| FRESH_GREEN \| PREMIUM_GOLD}`, `PUT /api/admin/settings/menu-style` `{menuStyle: PLAIN \| SOFT \| BOLD \| STRIP}` | public / `USER_MANAGE` |
| Health | `GET /actuator/health` | public |

Order flow: agent creates/searches a customer → fills the cart and sets the customer → `POST /api/orders`
(status `PENDING`, customer and product data are copied into the order, cart is cleared) → an approver calls
`approve` or `reject` (reason required). Only `PENDING` orders can be decided; every decision is added to
`statusHistory` and the audit log. Agents without `ORDER_VIEW_ALL` only ever see their own orders.

## Security notes

- **OTP**: 6 digits from `SecureRandom`, stored only as an HMAC hash, valid 5 minutes (MongoDB TTL index), max 5
  wrong attempts, 30 s resend cooldown, hourly limit per identifier and per IP, daily cap per identifier.
  Unknown or blocked identifiers get exactly the same response as valid ones (no user enumeration).
- OTPs, tokens and full mobile numbers are never logged (the dev profile prints the OTP on purpose; never use `dev` in production).
- Behind Azure Container Apps the real client IP comes from `X-Forwarded-For` (`server.forward-headers-strategy=native`),
  which the per-IP limits rely on.
- Public agent endpoints return only the agent's public profile, never the login mobile or email.
- Security headers are set and CORS is limited to `CORS_ALLOWED_ORIGINS`.

## SMS provider

SMS OTPs go through **[2Factor.in](https://2factor.in)** by default (`SMS_PROVIDER=2factor`).
The backend generates the OTP and calls:

```
POST https://2factor.in/API/V1/{SMS_API_KEY}/SMS/{10-digit mobile}/{otp}/{SMS_TEMPLATE_NAME}
```

2Factor puts the OTP into the template in place of `XXXX`. Current template (`SuryaUdhayamLogin`, sender `SURYAU`):

```
XXXX is your OTP to sign in to Surya Udhayam Store. It is valid for 5 minutes. Do not share it with anyone. - Surya Udhayam Store
```

| Variable | Example | Notes |
|---|---|---|
| `SMS_PROVIDER` | `2factor` | default; `generic` keeps the old JSON `{to, from, message}` sender |
| `SMS_API_KEY` | *(secret)* | 2Factor dashboard → API key. Store as a Container Apps secret. |
| `SMS_TEMPLATE_NAME` | `SuryaUdhayamLogin` | must match the template name in 2Factor exactly |
| `SMS_API_URL` | *(blank)* | blank = `https://2factor.in/API/V1` |

- **Test real SMS on your laptop:** in your local `.env` (git-ignored, read automatically from the folder you start
  the app in) set `SPRING_PROFILES_ACTIVE=local,sms`, `SMS_API_KEY=...`, `SMS_TEMPLATE_NAME=SuryaUdhayamLogin`, then
  restart. SMS OTPs go through 2Factor; email OTPs are still printed in the console. With plain `local` or `dev`,
  every OTP is only printed in the console (`[DEV ONLY]` line) and no SMS is sent.
- Don't put quotes around values in `.env`.
- Keep the template's "5 minutes" in step with `app.otp.ttl-minutes`.
- For production in India the sender ID and template must be **DLT-registered**. Until then, a 2Factor trial sends
  only to your own verified numbers and may use 2Factor's test sender.
- The request URL contains the API key and the OTP, so it is never logged. Failures are logged with 2Factor's reason
  only (e.g. `Invalid Template Name`).
- Email OTP (Azure Communication Services) needs no DLT and works as the fallback login method.

## Tests

```bash
mvn test        # unit tests + Testcontainers integration tests
mvn verify      # same, plus packaging
```

- Unit tests cover OTP rules, permission checks, order state changes, cart, customers, validation helpers.
- Integration tests (`*IT`) start a real MongoDB with Testcontainers and exercise login, place order, approve,
  reject, "agent cannot see another agent's orders", public APIs, dashboard. **They need Docker and skip themselves
  when it is not available.**
- GitHub Actions (`.github/workflows/ci.yml`) runs `mvn verify` and builds the image on every push.

## Deploy: Azure Container Apps

1. **Atlas**: create a database user, and allow the Container Apps outbound IP(s) in Network Access.
2. **Blob Storage**: create a storage account; set the container's public access level to *Blob* so product images load
   from the website (the app creates the container if missing).
3. **Azure Communication Services**: create an Email Communication resource with a verified sender domain.
4. Build and push the image:
   ```bash
   docker build -t <registry>.azurecr.io/loan-ecommerce-backend:1 .
   docker push <registry>.azurecr.io/loan-ecommerce-backend:1
   ```
5. Create the Container App (target port **8080**, ingress enabled). Store the secrets (`MONGODB_URI`, `JWT_SECRET`,
   `ACS_CONNECTION_STRING`, `SMS_API_KEY`, `AZURE_BLOB_CONNECTION_STRING`) as Container Apps secrets and expose them as
   environment variables. Keep `SPRING_PROFILES_ACTIVE=prod`.
6. Probes: liveness `GET /actuator/health/liveness`, readiness `GET /actuator/health/readiness`.
7. Set `CORS_ALLOWED_ORIGINS` to the Next.js site's URL.

## Project layout

One package per module under `com.loanecommerce`: `auth`, `user`, `customer`, `branch`, `category`, `product`,
`cart`, `order`, `publicapi`, `dashboard`, `audit`, `common` (exceptions, config, security, utils).
MongoDB indexes are created in code at startup (each module has an `*Indexes` class).

## Out of scope

Payments, loan eligibility or credit checks, bank integrations, mobile apps.
