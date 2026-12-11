# TaskForge

TaskForge is a distributed background-job platform built with Spring Boot microservices, RabbitMQ, PostgreSQL, and React.

## Architecture

```text
React -> API Gateway -> Eureka-discovered services
                         |-> Job Service (taskforge_jobs)
                         |-> Scheduler Service -> RabbitMQ -> Execution Service
                         |-> Monitoring Service (taskforge_monitoring)
```

Each state-owning service has its own schema/database and communicates through REST or versioned RabbitMQ events. Execution workers are stateless and can be scaled horizontally.

## Repository layout

| Module | Responsibility | Default port |
|---|---|---:|
| `service-registry` | Eureka discovery | 8762 on host (8761 in Docker) |
| `api-gateway` | Single frontend/API entry point | 8080 |
| `job-service` | Job CRUD and lifecycle state | 8081 |
| `scheduler-service` | Polls due jobs and publishes dispatch messages | 8082 |
| `execution-service` | Consumes and executes jobs with retries | 8083 |
| `monitoring-service` | Execution history, failures, and statistics | 8084 |
| `frontend` | React dashboard | 5174 on host (5173 in Docker) |

## Local development

Prerequisites: JDK 21, Maven 3.9+, Docker Desktop, Node.js 20+.

```powershell
Copy-Item .env.example .env
docker compose up -d postgres rabbitmq
mvn clean verify
```

The Compose default gateway host port is 8090. If that port is also in use, change `GATEWAY_PORT` and `VITE_API_BASE_URL` together in `.env` (for example, use 18090).
Set `FRONTEND_ORIGIN` to the browser origin used to open the dashboard; Compose defaults to `http://localhost:5174`.
If host ports 8761, 8080, 5432, 5672, or 5173 are already in use, Compose defaults to alternate host ports 8762, 8090, 55432, 5673, and 5174 respectively. Override the matching port variables in `.env` if needed.

Start the services in separate terminals (or use the Docker profile once service images are built):

```powershell
mvn -pl service-registry spring-boot:run
mvn -pl api-gateway spring-boot:run
mvn -pl job-service spring-boot:run
mvn -pl scheduler-service spring-boot:run
mvn -pl execution-service spring-boot:run
mvn -pl monitoring-service spring-boot:run
cd frontend; npm install; npm run dev
```

Swagger/OpenAPI is exposed by each API service at `/swagger-ui.html`. Actuator health is available at `/actuator/health`.

## API conventions

`POST /api/jobs` creates a job. A job has a `name`, `type`, `payload`, optional `scheduledAt`, and `maxRetries`. Supported lifecycle states are `PENDING`, `SCHEDULED`, `RUNNING`, `COMPLETED`, and `FAILED`.

RabbitMQ messages use the `taskforge.job.dispatch.v1` event contract and include a unique execution ID. Consumers acknowledge only after durable state is written; duplicate execution IDs are ignored.

## Authentication

The gateway and user service require a signed bearer token for API requests. Create an account with `POST /api/users/auth/register` using `username`, `email`, `displayName`, and a password of at least 12 characters, or sign in with `POST /api/users/auth/login` using `usernameOrEmail` and `password`. Both endpoints return an HS256 access token that expires after one hour. Send it as `Authorization: Bearer <accessToken>` on subsequent requests.

Set the same random `JWT_SECRET` value (at least 32 UTF-8 bytes) for the gateway and user service. Compose requires it; copy `.env.example` to `.env` for local development and replace the example secret before using real accounts. Passwords are stored as BCrypt hashes. The existing user CRUD endpoints are authenticated, and the user-service also validates tokens for defense in depth.

This is an authentication foundation. Per-user job/history ownership, role-based permissions, token revocation, rate limiting, and account recovery still need implementation before production use.

## Configuration

All credentials and environment-specific URLs are environment variables. `.env.example` contains safe development defaults; never commit production secrets.
