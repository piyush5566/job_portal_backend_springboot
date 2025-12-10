# Job Portal Backend (Spring Boot)

This is a secure, modular backend for a Job Portal application built with Spring Boot, Spring Security (JWT), JPA, and H2 database. It supports user registration, authentication, job management, application management, and cloud storage (Azure Blob Storage or Google Cloud Storage) for profile pictures.

## Features

- **User Registration & Login** (JWT-based authentication)
- **Profile Management** (view, update, upload profile picture)
- **Job Management** (Comprehensive CRUD operations for jobs)
- **Job Filtering** (by company, location, and type)
- **Application Management** (apply to jobs, view applications)
- **Role-based Application Filtering** (job seekers see their own, employers see their job applications)
- **H2 Database** (in file mode, for development)
- **Cloud Storage** integration for file uploads (supports Azure Blob Storage and Google Cloud Storage)
- **Centralized CORS configuration** for frontend integration
- **Secure endpoints** with role-based access control
- **Standardized Error Handling** with ErrorResponse DTO

## Tech Stack

- Java 17
- Spring Boot 3.x
- Spring Security (JWT)
- Spring Data JPA
- H2 Database
- Azure Blob Storage SDK
- Google Cloud Storage SDK
- Maven

## Getting Started

### Prerequisites

- Java 17+
- Maven 4+

### Configuration

#### Dotenv Support (.env files)

For local development, you can use `.env` files to manage environment variables easily. The application automatically loads `.env` files in the following priority order (later files override earlier ones):

1. `.env` - Base configuration file
2. `.env.local` - Local overrides (gitignored, for personal settings)
3. `.env.{profile}` - Profile-specific files (e.g., `.env.dev`, `.env.prod`)

**Setup:**

1. Copy `.env.example` to `.env` in the project root directory
2. Fill in your actual values (never commit `.env` with real credentials)
3. The application will automatically load these variables on startup

**Example `.env` file:**

```bash
STORAGE_PROVIDER=azure
AZURE_STORAGE_CONNECTION_STRING=your_connection_string_here
AZURE_STORAGE_CONTAINER_NAME=your_container_name_here
JWT_SECRET=your_jwt_secret_here
REDIS_PASSWORD=your_redis_password_here
```

**Note:** `.env` files are for **development only**. In production, always use environment variables set directly in your deployment platform or secrets management system.

#### Environment Variables (Required for Production)

**IMPORTANT**: The following sensitive configuration values must be set via environment variables and should NEVER be stored in `application.properties` or committed to version control:

- `REDIS_PASSWORD` - Redis password (REQUIRED in production profiles)
- `JWT_SECRET` - JWT signing secret key (REQUIRED in production)
- `STORAGE_PROVIDER` - Storage provider selection: "azure" or "gcs" (default: "azure")
- **For Azure Blob Storage:**
  - `AZURE_STORAGE_CONNECTION_STRING` - Azure Blob Storage connection string
  - `AZURE_STORAGE_CONTAINER_NAME` - Azure Blob Storage container name
- **For Google Cloud Storage:**
  - `GCS_PROJECT_ID` - Google Cloud project ID
  - `GCS_BUCKET_NAME` - GCS bucket name
  - `GCS_SERVICE_ACCOUNT_KEY_PATH` - Path to service account JSON key file (optional)
  - `GCS_SERVICE_ACCOUNT_JSON` - Service account JSON content as environment variable (optional)
  - `GCS_USE_ADC` - Use Application Default Credentials (true/false, default: false)

**Setting Environment Variables:**

**Option 1: Using .env file (Recommended for Development)**

1. Copy `.env.example` to `.env`
2. Fill in your values in the `.env` file
3. The application will automatically load them

**Option 2: Direct Environment Variables**

**Linux/macOS:**

```bash
export REDIS_PASSWORD=your_redis_password_here
export JWT_SECRET=your_jwt_secret_here
export STORAGE_PROVIDER=azure  # or "gcs" for Google Cloud Storage
export AZURE_STORAGE_CONNECTION_STRING=your_connection_string_here
export AZURE_STORAGE_CONTAINER_NAME=your_container_name_here
# For Google Cloud Storage (if using GCS):
# export GCS_PROJECT_ID=your-project-id
# export GCS_BUCKET_NAME=your-bucket-name
# export GCS_SERVICE_ACCOUNT_KEY_PATH=/path/to/service-account-key.json
```

**Windows (PowerShell):**

```powershell
$env:REDIS_PASSWORD="your_redis_password_here"
$env:JWT_SECRET="your_jwt_secret_here"
$env:STORAGE_PROVIDER="azure"  # or "gcs" for Google Cloud Storage
$env:AZURE_STORAGE_CONNECTION_STRING="your_connection_string_here"
$env:AZURE_STORAGE_CONTAINER_NAME="your_container_name_here"
# For Google Cloud Storage (if using GCS):
# $env:GCS_PROJECT_ID="your-project-id"
# $env:GCS_BUCKET_NAME="your-bucket-name"
# $env:GCS_SERVICE_ACCOUNT_KEY_PATH="C:\path\to\service-account-key.json"
```

**Docker:**

```bash
docker run -e REDIS_PASSWORD=your_password -e JWT_SECRET=your_secret ...
```

**Production Deployment:**

- Use your deployment platform's secrets management (e.g., Kubernetes secrets, Docker secrets, AWS Secrets Manager, etc.)
- Never hardcode secrets in configuration files
- The application will fail to start in production profiles if `REDIS_PASSWORD` is not set

#### Application Properties

Edit `src/main/resources/application.properties` for non-sensitive configuration. See `application.properties.example` for a template.

**Note**: `application.properties` is gitignored. Copy from `application.properties.example` and configure as needed.

### Build & Run

```bash
mvn clean package
mvn spring-boot:run
```

The server will start on port 8080 by default.

## Docker Compose (backend + frontend)

Run Postgres, Redis, the Spring Boot API, and the Vite frontend together via Compose.

1. From the repo root, copy the sample env file and edit secrets:
   ```bash
   cp compose.env.example .env
   ```
   - Set `JWT_SECRET` to a strong value.
   - Choose a storage provider with `STORAGE_PROVIDER` and fill Azure/GCS fields as needed.
   - `REDIS_PASSWORD` is required because Redis runs with `--requirepass`.
   - To allow your frontend origin, set `CORS_ALLOWED_ORIGINS` (comma-separated). Default allows localhost/127.0.0.1 on common dev ports.
   - For GCS:
     - Prefer `GCS_USE_ADC=true` when running on GCP with Workload Identity/attached SA.
     - Otherwise mount a key file: set `HOST_GCS_KEY_PATH=/abs/path/gcs-key.json`, ensure the volume mount in `docker-compose.yml` is uncommented, and set `GCS_SERVICE_ACCOUNT_KEY_PATH=/run/secrets/gcs-key.json`.
2. Build and start everything:
   ```bash
   docker compose up --build
   ```
3. Services:
   - API: http://localhost:${API_PORT:-8080}
   - Frontend: http://localhost:${WEB_PORT:-8081}
   - Postgres/Redis run internally; Postgres data persists in the `postgres_data` volume.

Compose files:
- Stack: [`../docker-compose.yml`](../docker-compose.yml)
- Env template: [`../compose.env.example`](../compose.env.example)

## API Testing

### Quick Start Guide

1. **Register a user** (as job seeker or employer)
2. **Login** to get your JWT token
3. **Create a job** (if registered as employer)
4. **Browse jobs** (public endpoint)
5. **Apply to a job** (if registered as job seeker)
6. **View applications** (filtered by your role)

### Example Workflow

```bash
# 1. Register as employer
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"username":"techcorp","email":"hr@techcorp.com","password":"Secure123","role":"employer"}'

# 2. Login
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"hr@techcorp.com","password":"Secure123"}' | jq -r '.token')

# 3. Create a job
curl -X POST http://localhost:8080/api/jobs \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"title":"Software Engineer","description":"Join our team","company":"TechCorp","location":"Remote","type":"Full-time"}'

# 4. Get all jobs (public)
curl -X GET http://localhost:8080/api/jobs

# 5. Register as job seeker
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"username":"john_doe","email":"john@example.com","password":"Secure123","role":"job_seeker"}'

# 6. Login as job seeker
TOKEN2=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"john@example.com","password":"Secure123"}' | jq -r '.token')

# 7. Apply to job (job ID from step 3)
curl -X POST http://localhost:8080/api/applications \
  -H "Authorization: Bearer $TOKEN2" \
  -H "Content-Type: application/json" \
  -d '{"jobId":1,"resume":"https://example.com/resume.pdf","status":"pending"}'

# 8. View my applications
curl -X GET http://localhost:8080/api/applications/my \
  -H "Authorization: Bearer $TOKEN2"
```

### Testing Tools

You can use any of these tools to test the API:

- **curl** (command line) - Examples provided above
- **Postman** - Import the endpoints and test with GUI
- **HTTPie** - `http POST localhost:8080/api/auth/login email=user@example.com password=pass123`
- **Browser** - For GET requests (public endpoints only)

### API Endpoints

**Base URL**: `http://localhost:8080`

All endpoints are prefixed with `/api`. Authentication is required for most endpoints using JWT Bearer tokens in the `Authorization` header.

#### Auth

- `POST /api/auth/login` — Login, returns JWT token (Public)
  - Request: `{ "email": "user@example.com", "password": "password123" }`
  - Response: `{ "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." }`

#### Users

- `POST /api/users` — Register new user (Public)
  - Request: `{ "username": "john_doe", "email": "john@example.com", "password": "SecurePass123", "role": "job_seeker" }`
  - Roles: `"job_seeker"` or `"employer"`
- `GET /api/users` — Get all users (Authenticated)
- `GET /api/users/profile` — Get current user profile (Authenticated)
- `PUT /api/users/profile` — Update profile (Authenticated)
  - Request: `{ "username": "new_username", "email": "new@example.com", "profilePicture": "path/to/picture" }`
- `POST /api/users/profile/picture` — Upload profile picture (Authenticated)
  - Request: Multipart form data with `file` field
- `GET /api/users/profile/picture/{filename}` — Get profile picture (Authenticated)

#### Jobs

- `GET /api/jobs` — List all jobs (Public)
  - Query parameters: `?company=TechCorp&location=Remote&type=Full-time`
  - Supports filtering by `company`, `location`, and `type`
- `GET /api/jobs/{id}` — Get job by ID (Public)
- `POST /api/jobs` — Create job (Authenticated - Employer only)
  - Request: `{ "title": "Software Engineer", "description": "...", "location": "San Francisco", "type": "Full-time" }`
  - Note: The `company` field is optional and will be ignored if provided. Company is automatically set to the authenticated employer's username
- `PUT /api/jobs/{id}` — Update job (Authenticated - Employer only, owner only)
  - Only the employer who created the job can update it
- `DELETE /api/jobs/{id}` — Delete job (Authenticated - Employer only, owner only)
  - Only the employer who created the job can delete it

#### Applications

- `GET /api/applications` — List applications (Authenticated)
  - Job seekers: see only their own applications
  - Employers: see applications for jobs they created
- `GET /api/applications/my` — Get current user's applications (Authenticated)
- `GET /api/applications/job/{jobId}` — Get applications for a specific job (Authenticated - Employer only)
  - Only employers who own the job can view its applications
- `POST /api/applications` — Apply to job (Authenticated)
  - Request: `{ "jobId": 1, "resume": "https://example.com/resume.pdf", "status": "pending" }`
  - Note: `userId` is automatically set from the authenticated user's JWT token
  - Prevents duplicate applications (same user + job)

#### H2 Console

- `GET /h2-console` — In-browser DB console (dev only, no /api prefix)

## Security

### Authentication

- JWT (JSON Web Token) authentication for all protected endpoints
- Passwords are hashed with BCrypt before storage
- Tokens are included in the `Authorization` header as: `Authorization: Bearer <token>`
- Token expiration: 24 hours (configurable in `application.properties`)

### Public Endpoints

- `POST /api/users` - User registration
- `POST /api/auth/login` - User login
- `GET /api/jobs` - List all jobs
- `GET /api/jobs/{id}` - Get job by ID

### Authenticated Endpoints

All other endpoints require a valid JWT token in the Authorization header.

### Role-Based Access Control

- **Employers** (`role: "employer"`):
  - Can create, update, and delete their own jobs
  - Can view applications for jobs they created
  - Company name is automatically set to their username when creating jobs (cannot be manually specified)
- **Job Seekers** (`role: "job_seeker"`):
  - Can create applications for jobs
  - Can view only their own applications
  - Cannot create or modify jobs

### Application Filtering

- Applications are automatically filtered based on user role:
  - Job seekers see only applications they submitted
  - Employers see applications for jobs they created
- Duplicate applications (same user + job) are prevented

### CORS Configuration

- CORS is enabled for local frontend ports: `localhost:3000`, `localhost:5173`, `localhost:8080`, `localhost:8081`, `localhost:8082`
- Adjust CORS origins in `WebConfig.java` as needed for production

### H2 Console

- H2 console is only accessible in development mode (no authentication required)

### IP Address Resolution and Trusted Proxy Configuration

- **IP Spoofing Protection**: The application prevents IP spoofing attacks by default. The `AuditLoggingFilter` uses `request.getRemoteAddr()` by default, which cannot be spoofed by clients.
- **Trusted Proxy Mode**: If your application is deployed behind a trusted reverse proxy or load balancer (nginx, Apache, AWS ALB, etc.), you can enable trusted proxy mode to correctly resolve client IP addresses from proxy headers.
- **Configuration**: Set `server.trusted-proxy.enabled=true` in `application.properties` or via the `SERVER_TRUSTED_PROXY_ENABLED` environment variable.
- **Security Note**: Only enable trusted proxy mode if:
  - Your application is behind a trusted reverse proxy/load balancer
  - The proxy properly sets and validates `X-Forwarded-For` or `X-Real-IP` headers
  - The proxy cannot be bypassed by clients
- **Default Behavior**: When `server.trusted-proxy.enabled=false` (default), the application always uses `request.getRemoteAddr()` for IP resolution, ensuring protection against IP spoofing even if malicious clients send fake headers.
- **Production Deployment**: For production deployments behind a proxy:
  ```properties
  server.trusted-proxy.enabled=true
  ```
  Ensure your reverse proxy is properly configured to set trusted headers and cannot be bypassed.

## API Usage Examples

### 1. Register a New User

```bash
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{
    "username": "john_doe",
    "email": "john@example.com",
    "password": "SecurePass123",
    "role": "job_seeker"
  }'
```

### 2. Login and Get JWT Token

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john@example.com",
    "password": "SecurePass123"
  }'
```

Response:

```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

Save the token for authenticated requests.

### 3. Get User Profile (Authenticated)

```bash
curl -X GET http://localhost:8080/api/users/profile \
  -H "Authorization: Bearer YOUR_JWT_TOKEN_HERE"
```

### 4. Get All Jobs (Public)

```bash
curl -X GET http://localhost:8080/api/jobs
```

With filters:

```bash
curl -X GET "http://localhost:8080/api/jobs?company=TechCorp&location=Remote&type=Full-time"
```

### 5. Create a Job (Authenticated - Employer only)

```bash
curl -X POST http://localhost:8080/api/jobs \
  -H "Authorization: Bearer YOUR_JWT_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Software Engineer",
    "description": "We are looking for a skilled software engineer...",
    "location": "San Francisco, CA",
    "type": "Full-time"
  }'
```

Note: The `company` field is optional and will be ignored if provided. It is automatically set to the authenticated employer's username.

### 6. Update a Job (Authenticated - Owner only)

```bash
curl -X PUT http://localhost:8080/api/jobs/1 \
  -H "Authorization: Bearer YOUR_JWT_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Senior Software Engineer",
    "description": "Updated description...",
    "location": "Remote"
  }'
```

### 7. Create Application (Authenticated)

```bash
curl -X POST http://localhost:8080/api/applications \
  -H "Authorization: Bearer YOUR_JWT_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "jobId": 1,
    "resume": "https://example.com/resume.pdf",
    "status": "pending"
  }'
```

Note: The `userId` is automatically set from the authenticated user's JWT token.

### 8. Get My Applications (Authenticated)

```bash
curl -X GET http://localhost:8080/api/applications/my \
  -H "Authorization: Bearer YOUR_JWT_TOKEN_HERE"
```

## Data Transfer Objects (DTOs)

The API uses DTOs (Data Transfer Objects) to structure requests and responses, preventing exposure of internal entity structure.

### Request DTOs

- **UserRegistrationDTO**: User registration

  ```json
  {
    "username": "string",
    "email": "string",
    "password": "string",
    "role": "job_seeker" | "employer"
  }
  ```

- **UserUpdateDTO**: Profile updates

  ```json
  {
    "username": "string (optional)",
    "email": "string (optional)",
    "profilePicture": "string (optional)"
  }
  ```

- **ApplicationRequestDTO**: Create application

  ```json
  {
    "jobId": 1,
    "resume": "string (optional)",
    "status": "string (optional, defaults to 'pending')"
  }
  ```

  Note: `userId` is automatically set from JWT token.

- **LoginRequest**: Login
  ```json
  {
    "email": "string",
    "password": "string"
  }
  ```

### Response DTOs

- **ApplicationResponseDTO**: Application data

  ```json
  {
    "id": 1,
    "userId": 1,
    "username": "string",
    "jobId": 1,
    "jobTitle": "string",
    "company": "string",
    "resume": "string",
    "status": "string"
  }
  ```

- **JwtResponse**: Login response

  ```json
  {
    "token": "string"
  }
  ```

- **ErrorResponse**: Standardized error format
  ```json
  {
    "timestamp": "2024-01-01T12:00:00",
    "status": 400,
    "error": "Bad Request",
    "message": "Error message",
    "path": "/api/endpoint"
  }
  ```

## Development Notes

### DTOs

- All endpoints use DTOs for requests and responses to avoid exposing internal entity structure
- DTOs are located in `com.jobportal.dto` package

### Role-Based Access Control

- Access control is enforced at the service layer
- Employers can only modify jobs they created (company name matches their username)
- Application filtering is automatic based on user role

### Application Filtering Logic

- Job seekers: Applications filtered by `user.id == authenticated_user.id`
- Employers: Applications filtered by `job.company == authenticated_user.username`
- Duplicate applications (same user + job) are prevented

### JWT Configuration

- JWT secret key must be set via `JWT_SECRET` environment variable
- Token expiration is configured as `jwt.expiration.ms` (default: 86400000ms = 24 hours)
- **Important**: Use a strong, randomly generated secret key in production (at least 32 bytes)
- Never commit JWT secrets to version control

### Redis Configuration

- Redis connection settings are configured in `application.properties`
- **Redis password MUST be set via `REDIS_PASSWORD` environment variable**
- The password property has been removed from `application.properties` for security
- In production profiles, the application will fail to start if `REDIS_PASSWORD` is not set
- For development, Redis can run without a password (warning will be logged)

### Dotenv Configuration

The application supports loading environment variables from `.env` files for local development convenience.

**How it works:**

- `.env` files are automatically loaded before Spring Boot processes `application.properties`
- Variables from `.env` files are available via `${VAR:default}` syntax in `application.properties`
- Multiple `.env` files can be used with priority: `.env` → `.env.local` → `.env.{profile}`
- Later files override earlier ones
- `.env` files are gitignored and should never be committed with real credentials

**For production:** Always use environment variables set directly in your deployment platform, not `.env` files.

### Storage Provider Configuration

The application supports multiple cloud storage providers for file uploads (profile pictures, etc.). You can choose between Azure Blob Storage and Google Cloud Storage via the `STORAGE_PROVIDER` configuration property.

#### Selecting a Storage Provider

Set `STORAGE_PROVIDER=azure` (default) or `STORAGE_PROVIDER=gcs` in your environment variables or `application.properties`.

#### Azure Blob Storage

- Set `AZURE_STORAGE_CONNECTION_STRING` and `AZURE_STORAGE_CONTAINER_NAME` environment variables
- The connection string can be obtained from the Azure Portal
- Container name should be an existing container in your Azure Storage account

#### Google Cloud Storage

- Set `GCS_PROJECT_ID` and `GCS_BUCKET_NAME` environment variables
- **Authentication Options** (choose one):
  1. **Service Account JSON Key File**: Set `GCS_SERVICE_ACCOUNT_KEY_PATH` to the path of your service account JSON key file
  2. **Service Account JSON from Environment**: Set `GCS_SERVICE_ACCOUNT_JSON` environment variable with the JSON content
  3. **Application Default Credentials**: Set `GCS_USE_ADC=true` (for GCP environments like Cloud Run, GCE, App Engine, etc.)
- The service account must have appropriate permissions (Storage Object Admin or Storage Object Creator + Storage Object Viewer)

### Database

- H2 database is used for development (file-based at `./data/jobportaldb`)
- For production, use a persistent database (PostgreSQL, MySQL, etc.)
- H2 console is available at `/h2-console` (dev only)

### CORS

- CORS origins are configured in `WebConfig.java`
- Default allowed origins: `localhost:3000`, `localhost:5173`, `localhost:8080`, `localhost:8081`, `localhost:8082`
- Adjust for production deployment

### Error Handling

- Global exception handler (`GlobalExceptionHandler`) provides standardized error responses
- All errors follow the `ErrorResponse` DTO format
- Proper HTTP status codes are returned (400, 401, 403, 404, 409, 500)

### Secret Scanning

- CI/CD pipeline includes automated secret scanning to prevent plaintext secrets in property files
- Run local secret scan: `./scripts/check-secrets.sh`
- The scan checks for patterns like `password=`, `secret=`, `key=`, etc. that are not environment variable references
- Builds will fail if plaintext secrets are detected

## License

MIT
