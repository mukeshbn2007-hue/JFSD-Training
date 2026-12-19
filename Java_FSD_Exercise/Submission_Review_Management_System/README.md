# Submission Review Management System (FSD-11)

## Project overview
A full-stack application where **contributors** submit entries and **reviewers** approve or reject them.
A contributor may resubmit an entry **at most two times**; every further attempt is rejected by the backend.
All data lives in MongoDB, and the status shown in the UI is always read back from the database.

## Tech stack
| Layer | Technology |
|-------|-----------|
| Backend | Java 17, Spring Boot 3.4, Spring Security, Spring Data MongoDB, JJWT (JWT), Bean Validation, springdoc OpenAPI (Swagger UI) |
| Database | MongoDB (Atlas or local) |
| Frontend | React 18, React Router 6, Vite |
| Tests | JUnit 5, MockMvc, in-memory MongoDB wire-protocol server (`mongo-java-server`) |

## User roles and permissions
| Capability | CONTRIBUTOR | REVIEWER |
|-----------|:-----------:|:--------:|
| Register / log in | yes | yes |
| Submit an entry | yes | no (403) |
| View own submissions and status | yes | no |
| Resubmit own entry (max 2 times) | yes | no (403) |
| View all submissions | no (403) | yes |
| Approve / reject a submission | no (403) | yes |

Roles are enforced twice: on every API with `@PreAuthorize` (backend) and with role-guarded routes (frontend).

## Business rules
* **Max two resubmissions per entry.** `resubmissionCount` is stored on the entry. The check and the increment happen in **one atomic MongoDB `findAndModify`** whose filter contains `resubmissionCount < 2`, so concurrent requests cannot exceed the limit. The 3rd attempt returns `409 Conflict`.
* An entry can be resubmitted while it is `PENDING` or `REJECTED`; an `APPROVED` entry cannot. Resubmitting resets it to `PENDING` and clears the previous review.
* A contributor can only resubmit/view their **own** entries (403 otherwise).
* A submission can only be reviewed while `PENDING`; a second review returns `409`.

## API endpoints
Base path `/api`. All endpoints except register/login/health require `Authorization: Bearer <JWT>`.

| Method | Endpoint | Role | Description |
|--------|----------|------|-------------|
| POST | `/api/auth/register` | public | `{name,email,password,role}` -> `{token,user}` |
| POST | `/api/auth/login` | public | `{email,password}` -> `{token,user}` |
| GET | `/api/auth/me` | any | current user |
| GET | `/api/health` | public | health check |
| POST | `/api/submissions` | CONTRIBUTOR | create entry `{title,description}` |
| GET | `/api/submissions/my` | CONTRIBUTOR | own entries with current status |
| PUT | `/api/submissions/{id}/resubmit` | CONTRIBUTOR | resubmit `{title,description}` (max 2) |
| GET | `/api/submissions?status=PENDING` | REVIEWER | all entries, optional status filter |
| PATCH | `/api/submissions/{id}/review` | REVIEWER | `{decision: APPROVED\|REJECTED, comment}` |
| GET | `/api/submissions/{id}` | owner or REVIEWER | one entry |

**Swagger UI:** `https://srms-backend-jdvz.onrender.com/swagger-ui.html` (local: `http://localhost:8080/swagger-ui.html`). Call `POST /api/auth/login`, copy the `token`, click **Authorize** and paste it to try the protected endpoints. OpenAPI JSON is at `/v3/api-docs`.

Error codes: `400` validation, `401` missing/invalid token, `403` wrong role or not the owner, `404` not found, `409` resubmission limit / already reviewed / duplicate email.

## Database schema (MongoDB)
**`users`**
| Field | Type | Notes |
|-------|------|-------|
| `_id` | ObjectId | |
| `name` | string | |
| `email` | string | unique index, stored lower-case |
| `passwordHash` | string | BCrypt |
| `role` | `CONTRIBUTOR` \| `REVIEWER` | |
| `createdAt` | date | |

**`submissions`**
| Field | Type | Notes |
|-------|------|-------|
| `_id` | ObjectId | |
| `title`, `description` | string | |
| `contributorId`, `contributorName` | string | owner |
| `status` | `PENDING` \| `APPROVED` \| `REJECTED` | indexed |
| `resubmissionCount` | int | 0..2 |
| `reviewComment`, `reviewedBy`, `reviewedAt` | string/string/date | set on review |
| `createdAt`, `updatedAt` | date | |

## Environment variables
Backend (see `backend/.env.example`):

| Variable | Required | Description |
|----------|:--------:|-------------|
| `MONGODB_URI` | yes (prod) | e.g. `mongodb+srv://user:pass@cluster/submission_review` (defaults to local MongoDB) |
| `JWT_SECRET` | **yes** | random string, at least 32 characters; the app refuses to start without it |
| `JWT_EXPIRATION_MS` | no | default 86400000 (24h) |
| `CORS_ALLOWED_ORIGINS` | yes (prod) | comma-separated frontend origins |
| `PORT` | no | default 8080 |

Frontend (see `frontend/.env.example`): `VITE_API_URL` = backend base URL.

## Run locally
Prerequisites: JDK 17+, Maven 3.9+, Node 18+, MongoDB running on `localhost:27017` (or an Atlas URI).

```bash
# 1. Backend
cd backend
export JWT_SECRET="a-random-string-of-at-least-32-characters"
export MONGODB_URI="mongodb://localhost:27017/submission_review"   # optional locally
mvn spring-boot:run            # http://localhost:8080

# 2. Frontend (new terminal)
cd frontend
cp .env.example .env           # VITE_API_URL=http://localhost:8080
npm install
npm run dev                    # http://localhost:5173
```

Try it: register one CONTRIBUTOR and one REVIEWER, submit an entry, reject it as the reviewer, resubmit as the contributor. The third resubmission is refused.

### Tests
```bash
cd backend
JWT_SECRET=test-secret-test-secret-test-secret-123 mvn test
```
The integration tests start an in-memory MongoDB-compatible server, so no database installation is needed. They cover JWT protection, role-based access, the two-resubmission limit (including 8 concurrent requests -> exactly 2 succeed), ownership and duplicate registration.

## Deployment
* **Backend:** `backend/Dockerfile` (Render / Railway / any Docker host). Set `MONGODB_URI`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS` as environment variables.
* **Frontend:** `npm run build`, deploy `dist/` to Vercel / Netlify with `VITE_API_URL` set to the backend URL (SPA rewrites included).

## Live links
* Frontend: https://jfsd-training.vercel.app
* Backend: https://srms-backend-jdvz.onrender.com

## Folder structure
```
Submission_Review_Management_System/
├── README.md
├── backend/    Spring Boot API (controller, service, repository, model, security, config, dto, exception)
└── frontend/   React app (pages, components, api client, auth context)
```
