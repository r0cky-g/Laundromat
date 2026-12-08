# Laundromat

A self-serve laundromat web app. Customers register, book a washer or dryer, pay a simulated charge, and get email when the booking is confirmed, cancelled, or the cycle finishes. Administrators manage accounts, machines, payments, and refunds.

The browser talks only to the website and API Gateway. Gateway routes each `/api/...` call to the matching Spring Boot service.

```text
Browser  -->  Frontend :8080  -->  Gateway :8081
                                    |-- Account        :8082  (Postgres)
                                    |-- Machine        :8083  (MySQL)
                                    |-- Reservation    :8084  (Postgres)
                                    |-- Payment        :8085  (Postgres)
                                    |-- Assistant      :8086  (Gemini)
                                    `-- Notification   :8087  (MySQL)
```

Service-to-service calls (confirm a paid booking, look up an email, send mail) use a shared `X-Internal-Key`. User calls use a JWT signed with `JWT_SECRET`.

**Pricing:** CAD $5.00 per hour, prorated by reserved minutes, plus 13% tax. Minimum slot is 30 minutes, on the hour or half hour (America/Toronto). A 30-minute booking is CAD $2.83; 60 minutes is CAD $5.65 including tax.

---

## Product flow

1. Register. The signup page shows the numeric Account ID. Use that ID to log in (not email).
2. Browse washers and dryers. Status comes from the machine service (`AVAIL`, `RES`, `IN_USE`, `MAINTENANCE`, `OUT_OF_SERVICE`).
3. Reserve a future slot. The booking stays `PENDING_PAYMENT` for two minutes. Unpaid bookings expire automatically.
4. Pay with a simulated **Success** or **Declined** outcome. Success confirms the reservation. Decline leaves it pending so the customer can try again.
5. Cancel before the start time. Cancel does **not** refund. An administrator refunds a `SUCCESS` payment separately.
6. An administrator starts a cycle on a machine that has a confirmed reservation now. When the cycle ends, the customer gets a completion email.
7. **Notifications** shows delivery history. **Laundry Assistant** answers laundry and pricing questions (optional Gemini key).

Built-in administrator: Account ID `1` and `ADMIN_PASSWORD` from `.env`. Add at least one washer or dryer before the first booking.

---

## Functional requirements

Grouped the way the spec is numbered. Intentional product choices are called out.

### Accounts (FR-01 to FR-13, FR-16 to FR-24)

| ID | What the system does |
| --- | --- |
| FR-01 | Customer registration: first name, last name, email, password. Duplicate email is 409. |
| FR-02 | Each account has a unique Account ID used at login. IDs are numeric (admin seed is `1`). |
| FR-03–FR-04 | Login with Account ID and password. Passwords are BCrypt-hashed. Inactive accounts cannot sign in. |
| FR-07–FR-10 | JWT (HS256) after login. Sign-out is client-side. Customers land on **My Reservations**; admins land on **Admin**. |
| FR-11 | Signed-in customers view and update their own profile. |
| FR-12–FR-13 | Customer can deactivate. They can request reactivation; an admin approves. |
| FR-16, FR-23–FR-24 | Forgot password: request a 6-digit code (15-minute expiry, one-time) and set a new password. The request does not reveal whether the Account ID exists. |
| FR-17–FR-22 | Admin-only: list/get customers, edit profile, activate/deactivate, create another administrator. |

### Machines and reservations (FR-25 to FR-31)

| ID | What the system does |
| --- | --- |
| FR-25 | Book a washer or dryer for a future slot of at least 30 minutes. Overlapping pending or confirmed slots are rejected. |
| FR-26 | Public machine list and schedule. Maintenance and out-of-service machines cannot be booked. A machine that is reserved or in use now can still be booked for a later free window. |
| FR-28 | Owner can cancel before the start time. Confirmed and pending bookings can be cancelled. Finished bookings cannot. |
| FR-29–FR-30 | Machine status follows the confirmed schedule (`RES` while a confirmed window covers now). An admin starts and completes cycles. |
| FR-31 | Change a booking by cancelling and making a new one. |

### Payments (FR-27, FR-32 to FR-40)

| ID | What the system does |
| --- | --- |
| FR-27, FR-32 | Pay a pending reservation from the booking page. Outcome is simulated (`SUCCESS` or `DECLINED`). No card data is stored. |
| FR-33 | Charge is the reservation total (must be greater than zero). Currency comes from the reservation (`CAD`). |
| FR-35 | Every attempt is stored, including declines. |
| FR-36 | At most one `SUCCESS` payment per reservation. After a refund, the unique success index no longer blocks a new payment, but the reservation must still be pending to pay again. |
| FR-37–FR-38 | Admin lists payments and refunds `SUCCESS` only. Refund does not cancel the reservation (by design). |
| FR-39–FR-40 | Successful payment confirms the reservation. If confirm fails after the payment row is saved, a later pay retry confirms instead of returning “already paid.” |

### Notifications (FR-14, FR-15)

| ID | What the system does |
| --- | --- |
| FR-14 | Emails: welcome after register, password-reset code, reservation confirmed, reservation cancelled (including unpaid expiry), cycle completed. |
| FR-15 | Signed-in customers see notification history and delivery status (`PENDING`, `SENT`, `FAILED`). Reset-code bodies are not shown in history. |

### Assistant

Not numbered in the core FR list. Optional chat for care advice and the published price rules. It cannot book, pay, or read live machine or account data.

---

## How to run

### Docker Compose (whole project)

Install Docker with the Compose plugin and start Docker. From the repository root:

```sh
cp .env.example .env
```

On Windows PowerShell: `Copy-Item .env.example .env`.

In `.env`, set a **different** random value for every password and key: `POSTGRES_PASSWORD`, `POSTGRES_APP_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `MYSQL_APP_PASSWORD`, `ADMIN_PASSWORD`, `JWT_SECRET`, `INTERNAL_RESERVE_API_KEY`, `INTERNAL_ACCOUNT_NOTIFICATION_API_KEY`. On macOS/Linux, `openssl rand -hex 32` is long enough for each field. Keep `.env` out of Git.

Email and the assistant are optional. You can register, book, and simulate payment without them.

To build the image and get it running:
```sh
docker compose up --build --wait
```

Open [http://localhost:8080](http://localhost:8080). The site proxies API calls to the gateway. If 8080 is taken, set `FRONTEND_PORT` in `.env`.

On a fresh database, log in as Account ID `1` with `ADMIN_PASSWORD`. Use **Admin → Machines** to add a washer or dryer before the first reservation.

```sh
docker compose ps
docker compose logs <service>
docker compose down          # keeps database volumes
```

You can stop the image from the docker desktop UI or if you want to stop and remove the containers enter in the terminal:
```
docker compose down
```

The PostgreSQL and MySQL data volume persists between restarts. To wipe the database and start fresh:
```
docker compose down -v
```

If you want to force a full clean rebuild of everything (e.g. after Dockerfile changes):
```
docker compose build --no-cache
docker compose up
```

### Connect to PostgreSQL with pgAdmin

For the Docker database on your own computer, use host `127.0.0.1`, port `15432`, maintenance database `laundromat`, and username `postgres`. Use the `POSTGRES_PASSWORD` from the `.env` used to initialize the database. If Compose is already running, run `docker compose up -d postgres` to apply the port mapping. If port 15432 is taken, set `POSTGRES_HOST_PORT` in `.env` before running that command.

To share one database across different networks, connect the host and teammates through an approved private network. With Tailscale Serve, run `tailscale serve --bg --tcp=15432 tcp://127.0.0.1:15432` on the host after granting teammates access. Teammates then use the host's Tailscale address in pgAdmin on port 15432 with their database credentials. Keep the host online while teammates are connecting.

### Connect to MySQL with MySQL Workbench

Use host `127.0.0.1`, port `13306`, and username `laundry_app`. Use the `MYSQL_APP_PASSWORD` from the `.env` used to initialize the Docker database. Select `laundromat` for machine records or `notification_db` for notification records.

If Compose is already running, run `docker compose up -d mysql` to apply the port mapping and keep the existing data. If port 13306 is taken, set `MYSQL_HOST_PORT` in `.env` before running that command.

### Configure project email

Signup, reservation, cycle-complete, and password-reset messages are sent from Notification Service. For a shared demo, only the person running that service needs SMTP settings. Testers register with their own inbox.

In the root `.env`:

```dotenv
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=absolutelandry12@gmail.com
MAIL_PASSWORD=your_project_gmail_app_password
MAIL_FROM=absolutelandry12@gmail.com
```

Use a Gmail app password without spaces. Recreate or restart Notification Service after changing mail settings.

**Check it:** register and look for the welcome mail and your Account ID. **Forgot password?** sends a six-digit code. A successful simulated payment sends a confirmation; it also appears on **Notifications**.

### Configure the Laundry Assistant

Set `GEMINI_API_KEY` in the root `.env` (Compose) or in the environment of `advancefeature-service`. The default model is `gemini-3.5-flash-lite`. Keep the key out of frontend files and Git.

With Compose, restart after adding the key. For a standalone Java 21 + Maven run from the repo root:

**macOS (zsh)**

```zsh
read -rs 'GEMINI_API_KEY?Gemini API key: '
export GEMINI_API_KEY
mvn -pl advancefeature-service spring-boot:run
```

**Windows (PowerShell 7.2 or later)**

```powershell
$env:GEMINI_API_KEY = Read-Host "Gemini API key" -MaskInput
mvn -pl advancefeature-service spring-boot:run
```

The assistant listens on `8086`. Start API Gateway as well (`mvn -pl api-gateway spring-boot:run`) so the site on Live Server can reach `/api/assistant/chat` through `8081`. Try **Hello** and **Fees** on the Laundry Assistant page.

### Standalone Maven (one service)

Need Java 21 and Maven. Each service has its own database and `application.properties` defaults for local ports.

| Service | Port | Database |
| --- | --- | --- |
| api-gateway | 8081 | none |
| account-service | 8082 | Postgres |
| machine-service | 8083 | MySQL |
| reservation-service | 8084 | Postgres |
| payment-service | 8085 | Postgres |
| advancefeature-service | 8086 | none |
| notification-service | 8087 | MySQL |

Set the same `JWT_SECRET` (at least 32 characters) on Account, Gateway, Machine, Reservation, Payment, and Notification. Set the same `INTERNAL_RESERVE_API_KEY` on Account, Machine, Reservation, Payment, and Notification. Set the same `INTERNAL_ACCOUNT_NOTIFICATION_API_KEY` on Account and Notification (registration and password-reset mail).

Example (Notification Service on macOS), after creating `notification_db` and putting SMTP plus DB settings in `notification-service/.env`:

```zsh
(
  set -a
  source notification-service/.env
  set +a
  mvn -pl notification-service spring-boot:run
)
```

From the repo root, `mvn -pl <module> spring-boot:run` starts one module. Point the frontend at the gateway: with Live Server, open `frontend/index.html` (CORS defaults include `http://localhost:5500`).

After a successful simulated payment, Reservation Service emails confirmation once the booking is committed. Machine Service stores the reservation’s account when the cycle starts and emails when the cycle finishes.
