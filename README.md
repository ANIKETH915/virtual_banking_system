# VirtualBank

VirtualBank is a Java 17 Spring Boot banking application backed by PostgreSQL, paired with a standalone HTML, CSS, and vanilla JavaScript frontend. It implements HS256-signed JWT authentication, transaction PIN authorization, Docker container builds, and a decoupled Vercel frontend + Render backend + Neon PostgreSQL deployment architecture.

## Current Features

- Customer registration, sign-in, and password reset verification
- Account summary, balance visibility toggle, and customer profile editing
- Deposits and withdrawals with transaction PIN verification and duplicate-request protection
- Account-to-account money transfers with recipient lookup, review confirmation, and receipt view
- Transaction PIN creation (`pin-setup.html`) and authorization (`pin-authorize.html`)
- Virtual debit card management (details reveal, card freeze/unfreeze, payment/international/contactless toggles)
- Account freeze restrictions enforced across customer financial operations
- Transaction history passbook with filtering, receipt drawer, and CSV export
- Global search and notification popover
- Staff administration portal: overview dashboard, customer directory and dossier controls, accounts register, transactions ledger, audit statement view, account status monitor, and administrator identity page
- Responsive layout with persistent light/dark/system theme preference

## Technology Stack

- **Language & Runtime**: Java 17
- **Backend Framework**: Spring Boot 3.2.3
- **Security**: Spring Security 6, JJWT (`HS256`-signed JWTs), BCrypt password and PIN hashing
- **Persistence**: Spring Data JPA / Hibernate, PostgreSQL
- **Frontend**: HTML5, CSS3, vanilla JavaScript
- **Build & Packaging**: Maven, multi-stage Docker (`maven:3.9.9-eclipse-temurin-17` build stage, `eclipse-temurin:17-jre-jammy` runtime stage)
- **Hosting Targets**: Vercel (`frontend/`), Render (Docker backend), Neon (PostgreSQL)

## Architecture

- `frontend/` is a standalone static site deployed separately to **Vercel** (`frontend/vercel.json`).
- `src/main/java` is the **Render** Spring Boot REST API backend packaged via `Dockerfile`.
- **Neon** provides managed PostgreSQL storage.
- `frontend/js/env.js` selects `http://localhost:8080/api` when running on `localhost` or `127.0.0.1`, and the configured Render backend URL in production.
- Spring Boot runs strictly as an API server and health endpoint provider rather than serving frontend pages.

## Project Structure

```text
.
├── Dockerfile
├── .dockerignore
├── .env.example
├── pom.xml
├── frontend/
│   ├── vercel.json
│   ├── favicon.ico
│   ├── *.html                  # Customer, auth, PIN, and admin pages + 404.html
│   ├── css/                    # Page and shared stylesheets
│   ├── images/                 # Landing page media assets
│   └── js/
│       ├── env.js              # Local vs. production API base URL selector
│       ├── banking-api-client.js
│       ├── admin-operations.js
│       └── transaction-pin.js
└── src/
    └── main/
        ├── java/com/virtualbanking/
        │   ├── VirtualBankingApplication.java
        │   ├── config/         # Security, CORS, JWT filter, DB logger, production guard
        │   ├── controller/     # REST controllers (/api/**)
        │   ├── dto/            # Request and response payloads
        │   ├── entity/         # JPA entities
        │   ├── repository/     # Spring Data JPA repositories
        │   ├── service/        # Business logic services
        │   ├── exception/      # Custom exceptions and global handler
        │   └── util/           # JwtTokenProvider
        └── resources/
            ├── application.yml
            └── application-postgresql.yml
```

## Environment Variables

Configure these variables in your local environment or hosting provider (never commit a real `.env` file):

| Variable | Description | Requirements / Local Example |
| --- | --- | --- |
| `APP_ENVIRONMENT` | Runtime mode selector | `local` for development; set to `production` on Render to activate strict startup validation |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `postgresql` |
| `PORT` | HTTP server port | `8080` (Render sets `PORT` automatically) |
| `DB_URL` | PostgreSQL JDBC connection URL | Must start with `jdbc:postgresql://` (local: `jdbc:postgresql://localhost:5432/virtualbank`) |
| `DB_USERNAME` | PostgreSQL username | Required when `APP_ENVIRONMENT=production` (local default: `postgres`) |
| `DB_PASSWORD` | PostgreSQL password | Required non-placeholder value in production (set via secret store; never commit) |
| `DDL_AUTO` | Hibernate schema DDL mode | `update` |
| `JWT_SECRET` | Secret key used for HS256 JWT signing | Unique random non-placeholder value with at least 64 characters in production |
| `JWT_EXPIRATION_MS` | JWT validity duration in milliseconds | `86400000` (24 hours) |
| `APP_ADMIN_PASSWORD` | Default administrator bootstrap password | Non-placeholder value with at least 12 characters in production |
| `APP_CORS_ALLOWED_ORIGINS` | Comma-separated CORS allowed origins | In production, every origin must use `https://` with a valid non-localhost host and no path, query, or fragment (local: `http://localhost:3000,http://127.0.0.1:3000`) |

## Local Development

### Prerequisites

- Java 17
- Maven
- PostgreSQL

### Setup & Run

1. Copy the variable names from `.env.example` into your local environment or shell session and replace placeholder credentials with local values.
2. Start the backend API server from the project root:

   ```bash
   mvn spring-boot:run
   ```

   - Backend base URL: `http://localhost:8080`
   - Health endpoint: `http://localhost:8080/actuator/health`

3. Serve the frontend directory separately:

   ```bash
   cd frontend
   python -m http.server 3000
   ```

4. Open the application in your browser at:

   `http://localhost:3000/index.html`

## Verification Commands

```bash
mvn -q -DskipTests compile
mvn test
mvn -q -B -Dmaven.test.skip=true clean package
docker build -t virtualbank-backend .
```

## Deployment (Neon + Render + Vercel)

1. **Neon (Database)**: Create a PostgreSQL database and obtain its connection string using `sslmode=require`.
2. **Render (Backend)**: Deploy the repository root using the **Docker** runtime (`Dockerfile`). Set the health check path to `/actuator/health` and configure all required environment variables (`APP_ENVIRONMENT=production`, `SPRING_PROFILES_ACTIVE=postgresql`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `APP_ADMIN_PASSWORD`, and `APP_CORS_ALLOWED_ORIGINS`).
3. **Vercel (Frontend)**: Create a Vercel project with Root Directory set to `frontend`.
4. **Origin Wiring**:
   - Update `frontend/js/env.js` with your exact Render backend API origin (`https://<service>.onrender.com/api`) before your final Vercel deployment.
   - Set `APP_CORS_ALLOWED_ORIGINS` on Render to your exact Vercel HTTPS origin (`https://<project>.vercel.app`, with no path, query string, or fragment).

## Security Notes

- Customer login passwords and transaction PINs are hashed using **BCrypt**.
- Authentication tokens are **JWTs signed with HS256**, not encrypted payloads.
- When `APP_ENVIRONMENT=production`, `ProductionConfigurationGuard` fails startup if required variables are missing, contain placeholders (`change-me`, `replace-with`, `your-`, `example`), or fail length/URL/HTTPS-CORS checks.
- Only `/actuator/health` is exposed publicly (`show-details: never`, probes disabled); all other `/actuator/**` routes are denied by Spring Security.
- Never commit `.env` or real database, JWT, or administrator credentials.
- This is an educational/demo banking system and must not be presented as a regulated financial institution.

## License & Status

No license is currently specified (no `LICENSE` file is present in this repository). This project is intended strictly for educational use and portfolio demonstration.
