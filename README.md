# SpendWise – Expense Tracker with Reports

A full-stack personal finance app: track income and expenses, set monthly budgets per category, get alerts when a budget is nearly used up, see charts on a dashboard, export your data to CSV / PDF, and receive a summary email on the 1st of every month.

Built with **Java 17, Spring Boot 3, PostgreSQL, JWT security and vanilla JavaScript**. Every user sees only their own data.

![Dashboard](docs/screenshots/dashboard.png)

---

## Features

| Area | What it does |
|---|---|
| **Authentication** | Register / login with JWT. Passwords are hashed with BCrypt. Each user can only access their own data. |
| **Categories** | 9 default categories for every new user (Food, Transport, Rent, Bills, Shopping, Health, Entertainment, Salary, Other). Add, rename, delete your own. Type = `INCOME` or `EXPENSE`. |
| **Transactions** | Add / edit / delete income and expenses (amount, type, category, date, note). List with pagination and filters (date range, type, category). |
| **Budgets** | Monthly budget per expense category with spent, remaining, % used and status: `OK` (< 80 %), `WARNING` (80–100 %), `EXCEEDED` (> 100 %). |
| **Alerts** | An alert is created the first time a budget reaches 80 % and the first time it goes over 100 %. Mark as read. |
| **Dashboard** | Income, expense and savings cards, pie chart (spending by category), bar chart (income vs expense, last 6 months), budget progress bars (green / orange / red), unread alert count. |
| **Export** | CSV of transactions (with optional date range) and a PDF monthly report. |
| **Monthly email** | A scheduled job on the 1st of every month emails each user last month's summary. |

## Screenshots

| Login | Transactions |
|---|---|
| ![Login](docs/screenshots/login.png) | ![Transactions](docs/screenshots/transactions.png) |

| Budgets | Mobile dashboard |
|---|---|
| ![Budgets](docs/screenshots/budgets.png) | ![Mobile](docs/screenshots/dashboard-mobile.png) |

## Tech stack

- **Backend:** Java 17, Spring Boot 3.5 (Web, Data JPA, Validation, Security, Mail), Maven
- **Database:** PostgreSQL (H2 in-memory for tests)
- **Security:** Spring Security + JWT (jjwt), BCrypt
- **Export:** OpenPDF (PDF), Apache Commons CSV (CSV)
- **API docs:** springdoc-openapi (Swagger UI)
- **Frontend:** HTML, CSS, vanilla JavaScript, Chart.js (no framework, no build step)
- **Testing:** JUnit 5, Mockito, MockMvc, JaCoCo
- **Deployment:** Dockerfile + docker-compose

## Architecture

```
 Browser (HTML + CSS + JavaScript + Chart.js)
        |   JSON over HTTP, header "Authorization: Bearer <JWT>"
        v
 +--------------------------------------------------------------+
 |  Spring Boot application                                     |
 |                                                              |
 |  JwtAuthFilter  ->  checks the token, finds the logged in user|
 |        |                                                     |
 |  Controller   (HTTP only: read request, call service, status)|
 |        |           DTOs + @Valid validation                  |
 |  Service      (all business rules, @Transactional)           |
 |        |                                                     |
 |  Repository   (Spring Data JPA, user-scoped queries)         |
 |        |                                                     |
 |  GlobalExceptionHandler -> one JSON error format             |
 |  Scheduler   -> MonthlySummaryService -> EmailService (SMTP) |
 +--------------------------------------------------------------+
        |
        v
   PostgreSQL        (tables: users, categories, transactions, budgets, alerts)
```

Package layout (`src/main/java/com/spendwise`):

| Package | Contents |
|---|---|
| `controller` | REST endpoints, no business logic |
| `service` | business rules (budgets, alerts, reports, export, email) |
| `repository` | Spring Data JPA interfaces |
| `entity` | JPA entities and enums |
| `dto` | request / response objects (entities are never returned) |
| `security` | JWT service, authentication filter, 401 handler |
| `exception` | custom exceptions + global handler |
| `config` | security config, Swagger config, scheduling switch, demo data seeder |
| `scheduler` | the monthly summary job |

## Run it locally

### Option A: Docker (easiest)

```bash
cp .env.example .env          # then edit .env: set DB_PASSWORD and JWT_SECRET
docker compose up --build
```

Open http://localhost:8080. With `SEED_DEMO_DATA=true` (the default in `.env.example`) the demo account below is created automatically.

### Option B: Maven + your own PostgreSQL

1. Create the database:
   ```sql
   CREATE USER spendwise WITH PASSWORD 'change-me';
   CREATE DATABASE spendwise OWNER spendwise;
   ```
2. Create your settings and load them into the shell:
   ```bash
   cp .env.example .env      # edit the values
   set -a; source .env; set +a
   ```
3. Start the app:
   ```bash
   mvn spring-boot:run
   ```
4. Open http://localhost:8080

Requirements: Java 17+ and Maven 3.9+.

## Demo login

When started with `SEED_DEMO_DATA=true` the app creates a demo user with 6 months of transactions, 5 budgets (covering OK, WARNING and EXCEEDED) and budget alerts:

| Email | Password |
|---|---|
| `demo@spendwise.com` | `Demo@1234` |

## Environment variables

Nothing secret is stored in the code. See [`.env.example`](.env.example).

| Variable | Required | Default | Meaning |
|---|---|---|---|
| `DB_HOST` | no | `localhost` | PostgreSQL host |
| `DB_PORT` | no | `5432` | PostgreSQL port |
| `DB_NAME` | no | `spendwise` | database name |
| `DB_USERNAME` | no | `spendwise` | database user |
| `DB_PASSWORD` | **yes** | – | database password |
| `JWT_SECRET` | **yes** | – | secret used to sign tokens, at least 32 characters |
| `JWT_EXPIRATION_MINUTES` | no | `120` | how long a login token is valid |
| `MAIL_HOST` / `MAIL_PORT` | no | `smtp.gmail.com` / `587` | SMTP server |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | no | empty | SMTP login. Gmail needs an *App Password*. If `MAIL_USERNAME` is empty, emails are skipped (logged only). |
| `MONTHLY_SUMMARY_CRON` | no | `0 0 8 1 * *` | when the monthly email job runs (08:00 on the 1st) |
| `SCHEDULER_ENABLED` | no | `true` | set `false` to switch the monthly job off |
| `SEED_DEMO_DATA` | no | `false` | create the demo user and sample data on startup |
| `PORT` | no | `8080` | HTTP port (hosting platforms set this) |

## API documentation

Interactive Swagger UI: **http://localhost:8080/swagger-ui.html** (click *Authorize* and paste the token from `/api/auth/login`). Raw OpenAPI JSON: `/v3/api-docs`.

| Method | Endpoint | Description | Success |
|---|---|---|---|
| POST | `/api/auth/register` | create account (+ default categories) | 201 |
| POST | `/api/auth/login` | get a JWT | 200 |
| GET / POST | `/api/categories` | list / create | 200 / 201 |
| PUT / DELETE | `/api/categories/{id}` | rename / delete | 200 / 204 |
| GET | `/api/transactions?page&size&from&to&type&categoryId` | paginated list with filters | 200 |
| POST | `/api/transactions` | add | 201 |
| PUT / DELETE | `/api/transactions/{id}` | edit / delete | 200 / 204 |
| GET / POST | `/api/budgets` | list / create | 200 / 201 |
| PUT / DELETE | `/api/budgets/{id}` | edit / delete | 200 / 204 |
| GET | `/api/budgets/status?month=2026-12` | spent, remaining, % used, status | 200 |
| GET | `/api/alerts[?unreadOnly=true]` | list alerts | 200 |
| PATCH | `/api/alerts/{id}/read` | mark an alert as read | 200 |
| GET | `/api/reports/summary?month=2026-12` | income, expense, savings | 200 |
| GET | `/api/reports/category-breakdown?month=2026-12` | spending per category | 200 |
| GET | `/api/reports/trend?months=6` | income vs expense per month | 200 |
| GET | `/api/export/csv?from=&to=` | download CSV | 200 |
| GET | `/api/export/pdf?month=2026-12` | download PDF report | 200 |

Errors always look the same:

```json
{ "timestamp": "2026-12-13T16:51:53", "status": 404, "error": "Not Found", "message": "Category not found" }
```

`400` bad input (validation errors add a `fieldErrors` map), `401` missing / invalid token or wrong password, `404` not found (also used for *someone else's* data, so ids of other users are never revealed), `409` conflict (duplicate email, duplicate budget, category still in use).

## Run the tests

```bash
mvn clean test       # runs all tests and writes the coverage report
mvn clean verify     # same, and fails the build if line coverage is below 80 %
```

The JaCoCo HTML report is created at `target/site/jacoco/index.html`.

**Latest result (from the real build):** 273 tests, 0 failures. Coverage: 98.7 % lines (733 / 743), 96.5 % branches (136 / 141), 99.0 % instructions.

| Kind of test | What it covers |
|---|---|
| Service unit tests (Mockito) | business rules and edge cases: budget exactly at 80 % and 100 %, invalid category, editing / deleting another user's data, month boundaries, email failures |
| Controller tests (MockMvc) | whole HTTP + security + validation + database chain: status codes, validation errors, login required, data isolation between users |
| Repository tests (`@DataJpaTest`) | the dynamic filters and the SUM / GROUP BY report queries on a real database |
| Export tests | CSV lines and escaping; PDF is a real PDF whose text is read back |
| Scheduler tests | job calls the service, cron expression, email sending mocked |

## Design decisions (and why)

- **`BigDecimal` for money.** `double` cannot store 0.1 exactly (`0.1 + 0.2 = 0.30000000000000004`). `BigDecimal` is exact; all amounts are stored with 2 decimals.
- **Exact budget boundaries.** Status is decided by comparing exact amounts, not rounded percentages: 79.99 % is OK, exactly 80 % is WARNING, exactly 100 % is still WARNING, 100.01 % is EXCEEDED.
- **404 instead of 403 for other users' data.** Every lookup is `findByIdAndUserId`, so a foreign id looks the same as a missing id.
- **Stateless JWT.** The server stores no sessions. CSRF protection is disabled because the token is sent in a header, not a cookie.
- **Dynamic filters with JPA `Specification`.** Only the filters the client sent are added to the query. A single query with `param IS NULL OR ...` is fragile on PostgreSQL.
- **XSS-safe frontend.** User text is inserted with `textContent`, never `innerHTML`.
- **CSV injection protection.** Notes starting with `= + - @` get a leading `'` so spreadsheets do not run them as formulas.
- **Alerts are created once per level** (80 % and 100 %) per budget, so users are not spammed.

## Deploy for free on Render

Render builds the included `Dockerfile`.

1. Push this project to a GitHub repository.
2. In Render: **New → PostgreSQL**, choose the free plan, create it. Open it and note the **Internal** hostname, port, database name, username and password.
3. **New → Web Service**, connect the GitHub repo. Runtime: **Docker**. Instance type: **Free**.
4. Add these environment variables to the web service:
   - `DB_HOST` = the database's internal hostname (e.g. `dpg-xxxxx-a`)
   - `DB_PORT` = `5432`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` = values from step 2
   - `JWT_SECRET` = a long random string (`openssl rand -base64 48`)
   - `SEED_DEMO_DATA` = `true` (optional, creates the demo account)
   - `MAIL_USERNAME` and `MAIL_PASSWORD` (optional, see below)
5. Deploy. When it is live, open the URL. Swagger is at `/swagger-ui.html`.

Things to know about free hosting (check Render's current free-tier terms):
- Free web services go to sleep after a period without traffic and take about a minute to wake up. The monthly email job only runs while the app is awake.
- Free PostgreSQL databases on Render may expire after a limited time.

### Gmail for the monthly email

1. Turn on 2-Step Verification for your Google account.
2. Google Account → Security → **App passwords** → create one.
3. Use your Gmail address as `MAIL_USERNAME` and the 16-character app password (without spaces) as `MAIL_PASSWORD`. Never use your normal Google password.

## Possible next steps

Rate limiting on login, refresh tokens, database migrations with Flyway, recurring transactions, multi-currency.
