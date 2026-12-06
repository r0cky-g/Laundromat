# Laundromat

## Run the Laundry Assistant locally

You need Java 21, Maven, and a Gemini API key. Create a key in [Google AI Studio](https://aistudio.google.com/apikey).

From the repository root, start the backend in the same terminal where you set the key.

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

Paste your key at the prompt and press Enter. Keep it out of frontend files and Git. The backend listens on `127.0.0.1:8085` and uses `gemini-3.5-flash-lite` by default.

Keep the backend running. In VS Code, open `frontend/index.html` with Live Server, then click **Laundry Assistant**. Try asking **How long does a typical wash cycle take?**

## Run email notifications locally

Only the person running Notification Service needs SMTP credentials. To test with Gmail, enable 2-Step Verification on the sender's Google account and create a [Google App Password](https://myaccount.google.com/apppasswords). Remove the spaces used to group its characters when you enter it.

Create a local MySQL database named `notification_db` and give your database user access to it. Flyway creates the notification table when the service starts. Create `notification-service/.env` with the following variables and replace the placeholders:

```dotenv
NOTIFICATION_DB_URL=jdbc:mysql://localhost:3306/notification_db
NOTIFICATION_DB_USERNAME=notification_service
NOTIFICATION_DB_PASSWORD='your_mysql_password'
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your_gmail@gmail.com
MAIL_PASSWORD=your_gmail_app_password
MAIL_FROM=your_gmail@gmail.com
```

Use the same Gmail address for `MAIL_USERNAME` and `MAIL_FROM`. Git ignores `.env`. Keep real passwords and app passwords in local configuration.

Spring Boot reads these settings from environment variables. On macOS, load your local file and start the service from the repository root:

```zsh
(
  set -a
  source notification-service/.env
  set +a
  mvn -pl notification-service spring-boot:run
)
```

On Windows, set the same variables in your PowerShell session or IDE run configuration before starting the module with Maven.

A reservation confirmation email was tested with Gmail. The service also has methods for cancellation, cycle completion, and password reset emails. These methods still need HTTP endpoints and calls from the corresponding services before they can run automatically from the app.
