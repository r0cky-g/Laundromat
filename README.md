# Laundromat

## Start the whole project with Docker Compose

Install Docker with the Compose plugin and start Docker. From the repository root, copy
`.env.example` to `.env` (`cp .env.example .env` on macOS/Linux or
`Copy-Item .env.example .env` in PowerShell). In `.env`, fill in the database passwords,
`ADMIN_PASSWORD`, `JWT_SECRET`, and both internal API keys. Generate a separate random
value for each required setting. On macOS/Linux, `openssl rand -hex 32` generates a value
suitable for every required field. Keep `.env` local.

To enable email, use the [project email settings](#configure-project-email) in the
root `.env`. To enable the Laundry Assistant, follow the
[shared Gemini setup](#configure-the-laundry-assistant). You can test registration,
booking, and simulated payment before enabling either integration.

Start all services, both databases, and the website:

```sh
docker compose up --build --wait
```

Open [http://localhost:8080](http://localhost:8080). The website also proxies API requests
to the gateway. If that port is taken, change `FRONTEND_PORT` in `.env` and use that port
in your browser. The database and backend ports are available on the Compose network.

On a fresh database, log in as the built-in administrator with Account ID `1` and the
`ADMIN_PASSWORD` from `.env`. Use **Admin → Machines** to add a washer or dryer before
creating the first reservation. The admin password is used when the account is created.

Use `docker compose ps` to check startup and `docker compose logs <service>` for details.
`docker compose down` stops the project and keeps the data volumes.

The standalone Maven and Live Server instructions below are for running individual
services outside Docker.

## Configure the Laundry Assistant

The team uses a Gemini API key created under the project Google account. The person
running the Assistant Service sets the shared key as `GEMINI_API_KEY` in the Git-ignored
root `.env`. Anyone using that shared running site can open the Laundry Assistant directly.

If you run your own backend, use the same team key in its server environment. For a
standalone run with Java 21 and Maven, start the backend from the repository root in
the same terminal where you set the key.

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

Paste your key at the prompt and press Enter. Keep it out of frontend files and Git. The backend listens on `127.0.0.1:8086` and uses `gemini-3.5-flash-lite` by default.

Keep the assistant service running and start API Gateway in a separate terminal at the repository root.

```sh
mvn -pl api-gateway spring-boot:run
```

In VS Code, open `frontend/index.html` with Live Server and click **Laundry Assistant**. The page sends requests through Gateway on port `8081`. Try **Hello** and **Fees** to check that the assistant replies and explains the 30-minute minimum.

## Configure project email

Absolute Laundry sends signup, reservation, cycle completion, and password reset emails from
`absolutelandry12@gmail.com`. Each message goes to the customer's registered email
address. For a shared demo, only the person running Notification Service needs the
project Gmail app password. Anyone testing in the browser can register with their own
email address and receive messages from the project mailbox.

### Docker Compose

Use these settings in the repository root `.env`:

```dotenv
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=absolutelandry12@gmail.com
MAIL_PASSWORD=your_project_gmail_app_password
MAIL_FROM=absolutelandry12@gmail.com
```

Replace the password placeholder with the project's Gmail app password, without the
spaces used to group it. Keep the actual password in the Git-ignored `.env`.
Compose passes these settings to Notification Service. If email is already configured
there, use the existing values.

### Standalone Maven

Notification Service listens on port `8087` by default. Create a local MySQL database
named `notification_db` and give your database user access to it. Flyway creates the
notification table at startup. Add the same SMTP settings above to
`notification-service/.env` along with these settings:

```dotenv
NOTIFICATION_DB_URL=jdbc:mysql://localhost:3306/notification_db
NOTIFICATION_DB_USERNAME=notification_service
NOTIFICATION_DB_PASSWORD='your_mysql_password'
INTERNAL_ACCOUNT_NOTIFICATION_API_KEY=replace_with_a_shared_secret
```

On macOS, load the file and start the service from the repository root:

```zsh
(
  set -a
  source notification-service/.env
  set +a
  mvn -pl notification-service spring-boot:run
)
```

On Windows, set the same variables in your PowerShell session or IDE run configuration
before starting the module with Maven.

For signup and password reset, set the same `INTERNAL_ACCOUNT_NOTIFICATION_API_KEY` in the
Account Service environment. Account Service calls Notification Service at
`http://localhost:8087` by default. Set `NOTIFICATION_SERVICE_URL` in the Account
Service environment if Notification Service uses a different address.

### Test a notification in the browser

Register with an email you can check. Your Account ID appears on the signup page and in
the **Welcome to Absolute Laundry** email. To test password reset, open **Forgot password?**
on the login page, enter your Account ID, and look for the six-digit code in your inbox.
To check a reservation confirmation, book a machine, complete a simulated successful
payment, and look for the confirmation in your inbox and on the **Notifications** page.

## Connect reservation and cycle notifications

Set the same random `INTERNAL_RESERVE_API_KEY` in the Account, Machine, Reservation, Payment, and Notification Service environments. This key protects service-to-service calls for bookings and notifications. Registration and password reset use `INTERNAL_ACCOUNT_NOTIFICATION_API_KEY` as described above.

Set the same random `JWT_SECRET` (at least 32 bytes) in Account Service, API Gateway, Machine Service, Reservation Service, Payment Service, and Notification Service. Log in through the frontend and open **Notifications** to see the signed-in account's delivery history.

Run the services with their usual databases. After a successful simulated payment, Reservation Service sends an asynchronous notification after committing the reservation. Machine Service records the reservation's account when the cycle starts and sends a separate notification after the cycle finishes. An already-running cycle from before this change has no stored recipient and finishes without sending a completion email.
