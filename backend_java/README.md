# PathMate Backend (Java 21 / Spring Boot 3.4)

Production-grade Spring Boot API service for the PathMate SCE Freshers Portal.

## Prerequisites
- Java 21 LTS (`java -version`)
- PostgreSQL / Supabase connection string (`DATABASE_URL`)

## Configuration
Copy `.env.example` to `.env` (or set environment variables directly). If `backend_java/.env` is not present, the application automatically falls back to `../backend/.env` if available.

```env
PORT=5000
DATABASE_URL=postgresql://postgres:password@db.project.supabase.co:5432/postgres
JWT_SECRET=pathmate-production-auth-secret-2026
GEMINI_API_KEY=...
```

## Run Locally
```powershell
.\mvnw.cmd spring-boot:run
```

## Build Production JAR
```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target\pathmate-backend-1.0.0.jar
```

## API Documentation & Health
- Swagger UI: `http://localhost:5000/swagger-ui.html`
- OpenAPI JSON: `http://localhost:5000/v3/api-docs`
- Actuator Health: `http://localhost:5000/actuator/health`
