# Virtual Banking System — Modern Web Application Upgrade

A secure, high-performance, deployment-ready **Virtual Banking Web Application** built by upgrading and modernizing an existing Java Swing & MySQL desktop project into a modern **Spring Boot 3 + PostgreSQL + Tailwind CSS** architecture.

---

## 🌟 Key Features

* 🔐 **Secure Authentication**: JWT-based stateless authentication with BCrypt password hashing.
* 💳 **Account Management**: Auto-generated 10-digit account numbers, real-time balance tracking, and configurable withdrawal limits (`wlimit`).
* 💵 **Instant Deposits & Withdrawals**: Account credit/debit with validation against available balances and withdrawal limits.
* 💸 **Atomic Peer-to-Peer Transfers**: High-concurrency `@Transactional` fund transfers ensuring database consistency (rollback on failure).
* 📖 **Digital Passbook Ledger**: Historical record statement with search, date filtering, and credit/debit transaction type categorization.
* ⚙️ **Profile Settings**: Self-service profile updates (username, password, email, phone, gender).
* 🛡️ **Admin Management Console**: Dedicated administrator portal with balance range filtering (`min` and `max` balance ranges).
* 🎨 **Tailwind CSS Fintech UI**: Responsive dark/light theme options, banking card components, glassmorphism panels, and toast notifications.

---

## 🛠️ Technology Stack

| Layer | Technology |
| :--- | :--- |
| **Backend Framework** | Java 17+, Spring Boot 3.2.3, Spring Web, Spring Data JPA, Hibernate |
| **Security** | Spring Security 6, BCrypt Password Encoder, JSON Web Tokens (JWT) |
| **Database** | PostgreSQL |
| **Build Automation** | Apache Maven (`pom.xml`) |
| **Frontend UI** | HTML5, CSS3, JavaScript (ES6+), Tailwind CSS |

---

## 🔄 Modern Architecture & Historical Migration

This application is a modern, enterprise **Spring Boot 3 + PostgreSQL Web Platform**. The legacy desktop Swing prototype has been fully modernized, consolidated, and retired:

| Historical Desktop Concept | Modern Web Architecture & Page | Production Implementation |
| :--- | :--- | :--- |
| `Landing.java` | `index.html` | Public entrance & portal navigation |
| `Elogin.java` | `login.html` & `POST /api/auth/login` | Authenticate customer against PostgreSQL with JWT |
| `Nlogin.java` | `register.html` & `POST /api/auth/register` | Register new user + auto-create banking account & debit card |
| `Alogin.java` & `Adashboard.java` | `admin.html` & `GET /api/admin/users` | Admin console with strict RBAC `ROLE_ADMIN` protection |
| `Home.java` | `dashboard.html` & `GET /api/accounts` | Real-time balance dashboard and financial operations |
| `Deposit.java` | `deposit.html` & `POST /api/accounts/deposit` | `@Transactional` account credit + transaction ledger record |
| `Withdraw.java` | `deposit.html?tab=withdraw` & `POST /api/accounts/withdraw` | `@Transactional` account debit + withdrawal limit validation |
| `Transfer.java` | `transfer.html` & `POST /api/transfers` | Atomic P2P credit & debit transfer with persistent idempotency |
| `Passbook.java` | `passbook.html` & `GET /api/transactions` | Filtered transaction statement history & CSV export |
| `Profile.java` | `profile.html` & `PUT /api/users/profile` | Update profile attributes (phone, email, password) |

---

## 📂 Project Structure

```
javamainprokject/
├── pom.xml
├── README.md
├── .gitignore
└── src/
    ├── main/
    │   ├── java/com/virtualbanking/
    │   │   ├── VirtualBankingApplication.java
    │   │   ├── config/ (SecurityConfig, JwtAuthenticationFilter, CorsConfig, WebMvcConfig)
    │   │   ├── controller/ (Auth, Account, Transfer, Transaction, Card, Notification, Pin, Search, Admin, User)
    │   │   ├── dto/ (Login, Register, Transfer, Deposit, Withdraw, Card, Pin, etc.)
    │   │   ├── entity/ (User, Account, Transaction, Card, Notification, IdempotencyRecord, Role, TransactionType)
    │   │   ├── exception/ (GlobalExceptionHandler, InsufficientBalance, PinLocked, etc.)
    │   │   ├── repository/ (User, Account, Transaction, Card, Notification, IdempotencyRecord)
    │   │   ├── service/ (Auth, Account, Transfer, Transaction, Card, Notification, Pin, Admin, User)
    │   │   └── util/ (JwtTokenProvider)
    │   └── resources/
    │       ├── application.yml (Master configuration with environment variable overrides)
    │       ├── application-postgresql.yml (Production profile)
    │       ├── schema-postgresql.sql (Database schema & performance indexes)
    │       └── static/
    │           ├── *.html (Customer portal, Admin console, Auth, PIN setup)
    │           ├── css/ (styles, bank, customer-pages, admin, landing, auth, pin)
    │           ├── js/ (api.js, ops.js, pin.js)
    │           └── images/ (Curated high-resolution brand photography)
    └── test/java/com/virtualbanking/
        ├── VirtualBankingApplicationTests.java
        └── service/TransactionPinServiceTest.java
```

---

## ⚙️ Environment Variables & Setup

Configuration is environment-variable driven. Override all insecure development placeholders locally (via `.env` or shell exports) and in production:

| Variable | Description | Local Dev Default / Requirement |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `postgresql` |
| `PORT` | Server port | `8080` |
| `DB_URL` | PostgreSQL JDBC Connection URL | `jdbc:postgresql://localhost:5432/virtualbank` |
| `DB_USERNAME` | Database username | `postgres` |
| `DB_PASSWORD` | Database password | `change-me` (**must be set locally and in production**) |
| `DDL_AUTO` | Hibernate schema DDL mode | `update` |
| `JWT_SECRET` | Secret key for HS256 JWT signing | Insecure dev placeholder (**must be overridden with a long, unique 64+ char random secret**) |
| `JWT_EXPIRATION_MS` | JWT validity duration in ms | `86400000` (24 hours) |
| `APP_ADMIN_PASSWORD` | Bootstrap password for seeded `admin` user (`app.admin.password`) | `change-me-admin-password` (**must be overridden locally and in production**) |
| `APP_CORS_ALLOWED_ORIGINS` | Comma-separated allowed CORS origins (`app.cors.allowed-origins`) | `http://localhost:8080,http://127.0.0.1:8080,http://localhost:3000,http://localhost:5173` |

---

## 🚀 How to Run Locally

### 1. Database Setup
Ensure PostgreSQL is running locally and create the database:
```sql
CREATE DATABASE virtualbank;
```

### 2. Build & Run Application
```bash
# Build with Maven
mvn clean package

# Run Spring Boot App
mvn spring-boot:run
```

Alternatively, set environment variables explicitly (see `.env.example`):
```bash
export DB_URL=jdbc:postgresql://localhost:5432/virtualbank
export DB_USERNAME=postgres
export DB_PASSWORD=your_database_password
export JWT_SECRET=your_long_unique_64_plus_char_random_jwt_secret
export APP_ADMIN_PASSWORD=your_strong_admin_password
mvn spring-boot:run
```

### 3. Open in Browser
Visit `http://localhost:8080` in your web browser.

---

## 📡 REST API Summary

* `POST /api/auth/register` — Register a new customer
* `POST /api/auth/login` — Authenticate and obtain JWT token
* `GET /api/users/profile` — Get logged-in user profile
* `PUT /api/users/profile` — Update profile field
* `GET /api/accounts` — Get current account details & balance
* `POST /api/accounts/deposit` — Deposit money into account
* `POST /api/accounts/withdraw` — Withdraw money from account
* `POST /api/transfers` — Peer-to-peer fund transfer
* `GET /api/transactions` — Query passbook transaction history
* `GET /api/admin/users` — Admin portal: List/filter users by balance

---

## 🔒 Default Admin Credentials
* **Username**: `admin`
* **Password**: Configured via `APP_ADMIN_PASSWORD` environment variable (`app.admin.password`; uses an insecure development placeholder `change-me-admin-password` if unset — override it locally and in production)
*(Auto-seeded on startup if not present)*

---

## 🌐 Deployment Instructions

The application is built with a **Deployment-First Architecture**:
1. Build executable jar: `mvn clean package -DskipTests`
2. Deploy to Docker / AWS / Render / Railway / Heroku.
3. Configure cloud PostgreSQL URL (`DB_URL`), `DB_USERNAME`, `DB_PASSWORD`, a long unique `JWT_SECRET`, `APP_ADMIN_PASSWORD`, and `APP_CORS_ALLOWED_ORIGINS`.
