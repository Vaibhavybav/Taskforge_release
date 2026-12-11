# TaskForge Project Report

## 1. Project Overview

**TaskForge** is a distributed background job processing and orchestration platform built with Java, Spring Boot, Spring Cloud, RabbitMQ, PostgreSQL, Docker Compose, and React.

The platform allows users to:

- Create immediate and scheduled jobs
- Persist jobs in PostgreSQL
- Dispatch jobs through RabbitMQ
- Execute jobs using multiple worker instances
- Retry failed jobs
- Prevent duplicate execution
- Monitor execution history and statistics
- Manage jobs through a React dashboard

## 2. Technology Stack

| Area | Technology |
|---|---|
| Backend language | Java |
| Backend framework | Spring Boot 3.4.5 |
| Service discovery | Netflix Eureka |
| API routing | Spring Cloud Gateway |
| Messaging | RabbitMQ |
| Persistence | PostgreSQL |
| ORM | Spring Data JPA / Hibernate |
| Frontend | React + TypeScript + Vite |
| Build system | Maven |
| Deployment | Docker and Docker Compose |

## 3. System Architecture

```text
                         +----------------------+
                         |   React Frontend     |
                         |   Host 5174 / 5173   |
                         +----------+-----------+
                                    |
                                    v
                         +----------------------+
                         |    API Gateway       |
                         |      Port 8090       |
                         +----------+-----------+
                                    |
              +---------------------+---------------------+
              |                                           |
              v                                           v
   +----------------------+                    +----------------------+
   |     Job Service      |                    | Monitoring Service   |
   |      Port 8081       |                    |      Port 8084       |
   |   taskforge_jobs     |                    | taskforge_monitoring |
   +----------+-----------+                    +----------^-----------+
              ^                                           |
              |                                           |
   +----------+-----------+                    +-----------+----------+
   |  Scheduler Service   |                    |      RabbitMQ        |
   |      Port 8082       +------------------->|  Job and event queues|
   +----------------------+                    +-----------+----------+
                                                          |
                                                          v
                                             +------------------------+
                                             |  Execution Service      |
                                             |  Two worker instances   |
                                             |   taskforge_execution   |
                                             +------------------------+

                 Eureka Service Registry - Container port 8761 (host port 8762)
```

Each state-owning service has its own database and does not directly access another service's database.

## 4. Implemented Services

### 4.1 Service Registry

Location: `service-registry`

Responsibilities:

- Runs Eureka Server
- Registers and discovers backend services
- Provides service health information

URL:

```text
http://localhost:8762
```

### 4.2 API Gateway

Location: `api-gateway`

Responsibilities:

- Provides a single entry point for frontend requests
- Routes requests to services
- Uses Eureka service discovery
- Handles frontend CORS configuration

Routes:

```text
/api/jobs/**       -> Job Service
/api/monitoring/** -> Monitoring Service
/api/scheduler/**  -> Scheduler Service
```

### 4.3 Job Service

Location: `job-service`

Responsibilities:

- Create jobs
- Retrieve jobs
- Update jobs
- Delete jobs
- Maintain job lifecycle status
- Atomically claim jobs for execution

Job statuses:

```text
PENDING
SCHEDULED
RUNNING
COMPLETED
FAILED
```

Main endpoints:

```text
GET    /api/jobs
GET    /api/jobs/{id}
POST   /api/jobs
PUT    /api/jobs/{id}
DELETE /api/jobs/{id}
```

Internal scheduling endpoints:

```text
GET  /api/jobs/internal/dispatchable
POST /api/jobs/internal/{id}/claim
```

Database:

```text
taskforge_jobs
```

### 4.4 Scheduler Service

Location: `scheduler-service`

Responsibilities:

1. Poll the Job Service for jobs ready to run.
2. Atomically claim each job.
3. Publish a dispatch message to RabbitMQ.
4. Include job ID, execution ID, payload, retry count, and timestamp.

The atomic claim prevents multiple scheduler instances from dispatching the same job.

### 4.5 Execution Service

Location: `execution-service`

Responsibilities:

- Consume RabbitMQ job messages
- Create durable execution records
- Ignore duplicate execution IDs
- Execute jobs
- Update job status
- Retry failed jobs
- Publish execution events

Two execution worker replicas are configured in Docker Compose.

Database:

```text
taskforge_execution
```

### 4.6 Monitoring Service

Location: `monitoring-service`

Responsibilities:

- Consume execution events
- Store execution history
- Store failure details
- Provide job history
- Provide status statistics

Endpoints:

```text
GET /api/monitoring/history
GET /api/monitoring/history/{jobId}
GET /api/monitoring/statistics
```

Database:

```text
taskforge_monitoring
```

## 5. Messaging Design

RabbitMQ exchange:

```text
taskforge.jobs
```

Queues:

```text
taskforge.execution
taskforge.monitoring
```

Routing keys:

```text
job.dispatch
execution.event
```

The dispatch message contains:

- Job ID
- Unique execution ID
- Job type
- Job payload
- Maximum retries
- Current attempt
- Dispatch timestamp

## 6. Reliability Features

### Duplicate protection

Each dispatch has a unique execution ID. The Execution Service checks the execution database before processing a message.

### Atomic job claiming

The Job Service changes a job to `RUNNING` using a conditional database update. Only one caller can successfully claim it.

### Retry handling

Failed jobs are republished while the current attempt is below `maxRetries`. After the retry limit is reached, the job is marked `FAILED`.

### Durable messaging

RabbitMQ exchange and queues are configured as durable resources.

## 7. Frontend Dashboard

Location: `frontend`

The dashboard provides:

- Job creation form
- Immediate or scheduled execution
- Retry configuration
- Job queue listing
- Status badges
- Status statistics
- Automatic refresh every five seconds
- Error display

Frontend URL:

```text
http://localhost:5173
```

## 8. Docker Deployment

Docker Compose starts:

- PostgreSQL
- RabbitMQ
- Eureka
- API Gateway
- Job Service
- Scheduler Service
- Two Execution Service workers
- Monitoring Service
- React frontend

Start the platform:

```powershell
docker compose up -d
```

Stop the platform:

```powershell
docker compose down
```

If port `8080` is already occupied:

```env
GATEWAY_PORT=18090
VITE_API_BASE_URL=http://localhost:18090
```

Then run:

```powershell
docker compose up -d
```

## 9. Validation Results

The following validations passed:

```text
Maven clean verify                  PASSED
Maven test                          PASSED
Docker Compose configuration        PASSED
Backend Docker image builds         PASSED
React production build              PASSED
```

Runtime health checks passed:

```text
Eureka health endpoint              HTTP 200
API Gateway health endpoint         HTTP 200
Job API                            HTTP 200 after Eureka registration
Monitoring API                     HTTP 200
React frontend                     HTTP 200
```

End-to-end tests passed:

```text
Successful job execution            COMPLETED
Failed job with retry               FAILED after configured attempts
Execution history                   Recorded successfully
Monitoring statistics               Returned successfully
```

## 10. Current URLs

```text
Frontend:       http://localhost:5174
API Gateway:    http://localhost:18090
Eureka:         http://localhost:8762
RabbitMQ UI:    http://localhost:15673
```

Default RabbitMQ credentials:

```text
Username: taskforge
Password: taskforge
```

## 11. Important Project Files

```text
pom.xml
docker-compose.yml
Dockerfile.java-service
docker/postgres/init.sql
README.md

service-registry/
api-gateway/
job-service/
scheduler-service/
execution-service/
monitoring-service/
frontend/
```

## 12. Remaining Production Improvements

The development stack is operational. The following items remain for a production deployment:

- Add per-user authorization and role-based permissions
- Add user and tenant management
- Add comprehensive unit and integration test coverage
- Add distributed tracing
- Add centralized logging and alerting
- Add production secret management
- Add Kubernetes deployment manifests
- Add stronger validation for job payloads and job types
- Add API rate limiting

## 13. Conclusion

TaskForge currently provides a working distributed job-processing workflow:

```text
Create job
  -> Persist job
  -> Scheduler claims job
  -> RabbitMQ dispatches job
  -> Execution worker processes job
  -> Job status is updated
  -> Monitoring history is recorded
```

The core architecture and development deployment were validated before the authentication foundation was added. Remaining work includes production operations, per-user authorization, and expanded automated testing.

## 14. Additional Reliability Improvements

The following improvements were added after the initial runtime validation:

- Added structured HTTP 400 responses for bean-validation failures.
- Converted browser-local scheduled times to UTC ISO timestamps before API submission.
- Disabled JPA Open Session in View for execution and monitoring services.
- Added `restart: unless-stopped` to Compose services so the development stack recovers after daemon or host restarts.
- Revalidated the Maven backend build, React production build, and Docker Compose configuration.

## 15. Reliability Phase A Implementation

The dispatch path now uses a transactional outbox:

1. The Job Service atomically claims a due job and persists its dispatch event in the same transaction.
2. The Scheduler polls unpublished outbox events.
3. The Scheduler publishes each event to RabbitMQ with correlated publisher confirmation.
4. The outbox event is marked published only after RabbitMQ acknowledges it.
5. If the Scheduler stops after claiming a job, the pending outbox event remains available and is published after restart.

Retries also create new transactional outbox events instead of publishing directly from the execution worker. Execution records now track whether their monitoring event was published, allowing redelivery to complete event publication without re-executing a completed execution.

Monitoring history is protected by a unique execution ID constraint and duplicate-event check.

Phase A validation passed:

```text
Successful outbox dispatch              COMPLETED
Failure with retry outbox               FAILED after 2 attempts
Scheduler-stop outbox recovery          COMPLETED after restart
Maven clean verify                      PASSED
React production build                  PASSED
Docker Compose configuration             PASSED
```

## 16. Final Hardening Validation

The following reliability improvements are now implemented:

- Flyway migrations with safe baseline configuration for existing development schemas.
- JPA schema validation instead of automatic schema mutation.
- Durable RabbitMQ dead-letter exchanges and queues.
- Explicit rejection handling with disabled implicit requeue.
- Exponential retry delays capped at five minutes.
- Recovery of jobs left in `RUNNING` beyond the configured lease.
- Gateway protection for internal Job Service routes.
- Monitoring execution-history display in the React dashboard.

Final live validation performed:

```text
All Compose services running               PASSED
Eureka service registrations               PASSED
Gateway health                             HTTP 200
Job creation and execution                 COMPLETED
Monitoring history                         HTTP 200
Internal route external access             HTTP 404

## 17. Authentication Foundation

The API Gateway now validates signed HS256 bearer tokens for API routes, with registration and login left public. The User Service hashes passwords with BCrypt, issues one-hour JWTs, and validates tokens itself as a second boundary. The frontend provides registration and sign-in and keeps the access token in session storage. Compose requires one shared `JWT_SECRET` for both services, and the monitoring service port is no longer published directly to the host.

Validation after this change: the gateway and user-service Java modules compile with tests skipped, the React production build passes, and `docker compose config` accepts the updated Compose file. Automated tests and live runtime checks have not been run for this change. Production authorization remains incomplete: authenticated users are not yet restricted to their own jobs or histories, role-based permissions and token revocation are absent, and authentication rate limits and account recovery have not been added. The prior end-to-end validation results above describe the state before this authentication change.

## 18. Public Authentication Route Fix

A live POST check returned HTTP 401 for registration even though the gateway health check and CORS preflight passed. Both gateway and user-service security rules now permit the `/api/users/auth/**` route family. The two Java modules compile successfully with tests skipped; rebuild and recreate those images before retrying the registration request.

## 19. Gateway JWT Route Guard

A direct request to the User Service returned the expected validation response while the same request through the Gateway returned 401. JWT validation now runs in an explicit Gateway route filter, which bypasses only the public auth endpoints, CORS preflight, and health endpoint. The Gateway module compiles with tests skipped; rebuild the Gateway image and verify both public registration and protected API routes at runtime.
```
