# RecruitAI backend

The backend is one Java 21 / Spring Boot modular monolith with one MySQL 8.4 datasource and transaction manager. MySQL 8.4 stores relational data; original CV bytes stay in private filesystem storage.

## Run with XAMPP MySQL

Install JDK 21 and set `JAVA_HOME`. Start MySQL 8.4, export the values from [`.env.example`](../.env.example), then run from this directory:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS uses `./mvnw`. Set `AI_BASE_URL` to `http://localhost:1234` or the configured provider URL.

Normal startup uses only `classpath:db/migration-mysql`. Add `--spring.profiles.active=local-seed` to load the repeatable, synthetic local seed migration and synthetic PDF. That local profile disables Hibernate schema validation to accommodate XAMPP/MariaDB reporting JSON columns as `LONGTEXT`; Flyway still owns the schema. Never enable that profile in production.

Private CV storage defaults to `var/recruitai/cvs`. Configure it with `CV_STORAGE_ROOT`; never expose that directory through a static file server.

## Test and build

```powershell
.\mvnw.cmd verify
.\mvnw.cmd -Pintegration verify
```

The integration profile uses disposable MySQL 8.4 Testcontainers and intentionally requires Docker. The standard build uses synthetic fixtures and stub providers; it does not require a paid AI service.
