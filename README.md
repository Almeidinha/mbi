# MBI backend

MBI is a Java/Spring Boot backend for a business intelligence application. It stores BI definitions and access metadata in MySQL, connects to external business databases through JDBC, builds SQL from indicator definitions and filters, and processes results into tabular or multidimensional JSON for a separate frontend.

This guide covers the current backend, configuration, API and development workflow. Detailed review findings and implementation history are in [Maintenance history](docs/MAINTENANCE.md).

## Project structure and request flow

The root `pom.xml` builds four Maven modules. Maven orders them by dependency:

- **mbi-model**: JPA entities for companies, users, groups, connections (called tenants), indicators, fields, filters, permissions, panels, and related metadata.
- **mbi-cube**: in-memory cube processing, metrics, dimensions, calculations, totals, and JSON/HTML/Excel rendering. Uses Apache POI and a bundled Bestcode math parser.
- **mbi-data**: repositories, application services, DTOs, MapStruct mappers, authentication/JWT services, JDBC connection management, SQL/filter builders, and legacy BI utilities. Depends on model and cube.
- **mbi-web**: executable Spring Boot application (`com.msoft.mbi.MbiApplication`), HTTP controllers, security filter chain, configuration, Liquibase migrations, and the application-context test.

Typical analysis execution:

1. Sign in with an existing BI user. Spring Security authenticates the password using BCrypt and returns a JWT.
2. Send the JWT as `Authorization: Bearer <token>` on protected requests.
3. Create/select a saved database connection and an indicator definition, including fields, SQL clauses, filters, and permissions.
4. An analysis table request loads or accepts an `IndicatorDTO`, resolves its connection, maps it to an `Indicator`, generates SQL, and runs that SQL through `JdbcTemplate` against the external database.
5. The cube engine processes the result set and returns an object containing `table` and `indicator`.

The MySQL **metadata database** is distinct from an external **reporting database**. A tenant record holds reporting connection details. Connection, user/group/area, and indicator operations enforce company ownership; company administrators do not bypass that boundary. Ordinary users need a user or group indicator grant to read, and a write grant for supported layout edits.

## Current toolchain

- Java **25 LTS** is the build and runtime baseline; verification uses Temurin **25.0.5.1**.
- Spring Boot **4.2.0** manages most Spring, Hibernate, Jackson, logging, test, and JDBC dependency versions.
- The checked-in Maven wrapper bootstrap is **3.3.4** and uses Maven **3.10.2**. A global Maven installation is optional.
- MySQL is required for application startup and the existing context test. Compose pins MySQL **8.0.36**.
- Docker with Compose is optional. The supplied full-stack Compose configuration also needs a separate frontend checkout.
- Keep both licensed vendor JARs available in the project-local Maven repository: `libs/com/ddtek/jdbc/openedgejdbc/1.0/openedgejdbc-1.0.jar` and `libs/com/bestcode/mathparser/1.0/mathparser-1.0.jar`. They are consumed as ordinary dependencies (`com.ddtek.jdbc:openedgejdbc:1.0`, `com.bestcode:mathparser:1.0`) through the `mbi-local-libs` file repository declared in the parent POM; the web module packages both in `BOOT-INF/lib`. Build from the repository root so `maven.multiModuleProjectDirectory` resolves the repository path.

On macOS, select the baseline JDK before building:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
export PATH="$JAVA_HOME/bin:$PATH"
java -version
bash mvnw -version
```

Use `bash mvnw` on Unix because the checked-in script may not be executable. On Windows, use `mvnw.cmd` instead. Maven requires access to dependency repositories on the first build.

## Configure the application

`mbi-web/src/main/resources/application.properties` explicitly activates the Spring `dev` profile. Profile defaults are:

- `dev`: metadata database at `localhost:3306/biserver`; HTTP port **8081**.
- `prod`: metadata database at `localhost:3306/biserver`; HTTP port **5000**.
- `docker`: metadata database at `mysqldb:3306/biserver`; HTTP port **5000**.

Select the Spring profile at **runtime** using `SPRING_PROFILES_ACTIVE` or `--spring.profiles.active=...`. The ineffective Maven `dev`, `prod`, and `docker` profiles have been removed; use the runtime Spring profile, not `-Pprod`.

Override committed defaults through environment variables, for example:

```bash
export SPRING_PROFILES_ACTIVE=dev
export SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/biserver'
export SPRING_DATASOURCE_USERNAME='mbi_local'
# Set these through your local secret store or secure shell environment:
export SPRING_DATASOURCE_PASSWORD='<your-local-database-password>'
export TOKEN_SIGNING_KEY='<base64-encoded-random-key>'
export MBI_CONNECTION_ENCRYPTION_KEY='<separate-persistent-base64-key>'
export SERVER_PORT=8081
```

Generate a random HS256 signing key with `openssl rand -base64 32` and supply its output as `TOKEN_SIGNING_KEY`. Keep the same key across application instances that validate the same tokens. Do not reuse committed keys for a real deployment.

Important configuration details:

- `token.signing.key` reads `TOKEN_SIGNING_KEY`; a valid key is required at startup. Tokens currently expire after **24 hours**. The unused `jwt.auth.*` settings and committed profile signing keys were removed. Signing-key changes invalidate existing tokens.
- A plain `.env` file is not automatically read by Spring Boot. Compose reads it for interpolation and injects it into the backend via `env_file`.
- `SERVER_PORT` is the standard override. The Compose `PORT` variable has no explicit binding in this application; the current default `dev` profile still uses 8081 unless overridden.
- `DB_SCHEMA` can override `db.schema`, but changing it alone is insufficient: many entity mappings and the initial Liquibase changelog hardcode `biserver`. Keep that database name until the mappings and migrations are made configurable.
- Supporting modules also contain `application.properties` files. Consolidating application configuration in `mbi-web` would avoid classpath resource ambiguity.

## Prepare the metadata database

Create a local MySQL database named `biserver` and an application user with the permissions needed for the initial Liquibase DDL and seed data. Supply those credentials using the overrides above. Use an isolated development database for tests.

At startup, `SchemaInit` obtains a datasource connection and executes `create schema if not exists <db.schema>`, then Liquibase runs `db/changelog/db.changelog-master.xml`. The master includes the initial schema and initial data changelogs. JPA validates the schema in `dev` and `prod`; the `docker` file specifies `none`, while Compose overrides it to `validate`.

The database must already be reachable. Because the JDBC URL selects `biserver` before `SchemaInit` can execute, this hook cannot reliably bootstrap an absent database on its own. Provision the database first. Do not edit an already-applied Liquibase changeset; add a new changeset and test migration against a backup or disposable instance.

The initial data includes a demo company, user groups, interface metadata, and an administrator user (`bidemo@gmail.com`). A new Liquibase changeset disables every account still using the historical shared default-password hash. Established non-default passwords are preserved.

For initial administration, set `MBI_BOOTSTRAP_ADMIN_PASSWORD` to a password with at least 12 characters and at most 72 UTF-8 bytes before starting the application. It activates the seeded administrator only while that account still has the historical hash; later restarts never overwrite an established password. Other disabled default-password accounts must have their password reset and be reactivated by a company administrator. Public signup remains disabled.

Reporting connection passwords are encrypted at rest using AES-256-GCM. Supply a **separate, persistent** `MBI_CONNECTION_ENCRYPTION_KEY`, generated with `openssl rand -base64 32`. Startup encrypts legacy plaintext records and verifies existing ciphertext. Back up this key alongside the database through your secret-management process. Replacing or losing it makes stored credentials unreadable; automatic key rotation/rekeying is not implemented. API responses never include these passwords. Database credentials already exposed in source/history must still be rotated by the operator.

## Build, test, and run locally

From the repository root with JDK 25, run the database-independent checks:

```bash
bash mvnw test
```

The database-backed context and security integration tests are opt-in and skipped by default, so this command does not touch your development database. Run the full suite with Docker:

```bash
bash scripts/test-integration.sh
```

That script creates a disposable MySQL 8.0.36 container, selects a temporary localhost port, generates test keys, runs `verify` with the `test` profile and `MBI_INTEGRATION_TEST=true`, then removes only its own container and anonymous data volume. It tests real Liquibase migrations, JPA mappings, service transactions, and the HTTP security/controller stack through MockMvc. It does not use your existing MySQL server or development volume. JDK 25, Docker, and OpenSSL are prerequisites.

Do not manually enable the integration flag against a development or production database: the suite writes fixtures and runs migrations. Application startup itself also runs migrations and the credential transition described above.

To build an executable artifact without running that database-dependent test:

```bash
bash mvnw clean package -DskipTests
java -jar mbi-web/target/mbi-web-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

Skipping tests is a packaging check, not evidence that the API works. For production-style configuration, supply deployment credentials and use `--spring.profiles.active=prod`. The `.jar` extension is required. The default URL is `http://localhost:8081` in dev or `http://localhost:5000` in prod/docker.

The executable archive includes both vendor libraries as runtime dependencies. `java -jar` and Docker use the same self-contained archive.

## Use the HTTP API

Sign in using an existing account with a known password:

```bash
curl -i -X POST http://localhost:8081/api/v1/auth/signin \
  -H 'Content-Type: application/json' \
  --data '{"email":"<existing-user-email>","password":"<user-password>"}'
```

On success, the response contains `authToken` and `email`. Copy `authToken` into an environment variable named `MBI_AUTH_TOKEN`, then:

```bash
curl http://localhost:8081/api/v1/indicator/summary/list \
  -H "Authorization: Bearer $MBI_AUTH_TOKEN"

curl http://localhost:8081/api/v1/analysis/1/table \
  -H "Authorization: Bearer $MBI_AUTH_TOKEN"
```

Replace `1` with an existing indicator ID. A new metadata database does not necessarily contain a runnable analysis or reporting connection.

Key routes (all except the authentication routes require authentication under the current filter chain):

- `POST /api/v1/auth/signin`: authenticate. The successful `authToken`/`email` envelope is preserved; failures return HTTP **401** with a generic error. Invalid, expired, deleted-user, or disabled-user bearer tokens also return 401.
- `POST /api/v1/auth/signup`: disabled (403 for authenticated callers); it no longer returns a misleading empty success.
- `/api/v1/connection`: connection creation; `/list` lists connections and `/{id}` supports lookup/update/patch/delete using UUID IDs. Connection requests bind to `BITenantEntity`; these routes require ADMIN authority and company ownership. Passwords are write-only; omitting a password on PUT/PATCH retains the existing secret.
- `/api/v1/database`: external database metadata. `POST /tables` and `POST /tables/full` accept `TablesRequest` with `tenantId` and `tableNames`. GET routes bind MVC query parameters. Metadata routes require ADMIN authority and an approved connection in the caller's company.
- `POST /api/v1/analysis/new`: save an analysis using `AnalysisInput`; `PUT /{id}` updates part of an existing definition.
- `GET /api/v1/analysis/{id}`: retrieve the indicator DTO. `GET /{id}/table` executes its saved definition. `POST /{id}/table` accepts an optional `IndicatorDTO` override for administrators, with a matching path/body indicator ID. Non-administrators use saved definitions; arbitrary SQL/connection overrides are denied.
- `/api/v1/indicator`: indicator lists, summaries, definitions, and sequence settings. The sequence-changing route currently uses GET and should be changed.
- `/api/v1/filters`: retrieve, build, remove, and save filter definitions. See `FilterBuilderInput` and `FiltersDTO` for request shapes.
- Additional controllers manage users, groups, areas, interfaces/actions, analysis fields, indicator assignments, and dimension/metric restrictions.
- `/api/v1/test/**` and implicit Spring Data REST repository endpoints are blocked. Only explicit API routes and authenticated actuator health are allowed.

For analysis creation, consult `AnalysisInput`: it includes `connectionId`, `name`, `tableType` (1 default, 2 multidimensional), `defaultDisplay`, `biAreaByArea`, `fields`, `biSearchClause`, `biFromClause`, `biWhereClause`, and `permissions`. Nested DTOs determine the exact JSON shape. OpenAPI documentation is generated by springdoc and available at `/v3/api-docs` (JSON) and `/swagger-ui/index.html` (UI) when the application is running; do not assume generic CRUD payloads fit all routes.

## External database support

`DatabaseType` declares MySQL, SQL Server, Oracle, PostgreSQL, DB2, Informix, and OpenEdge. Driver availability is narrower than that list:

- Maven includes MySQL, SQL Server, and Oracle JDBC dependencies.
- OpenEdge is supplied from the project-local Maven repository (`libs/`) and included in the executable JAR's runtime classpath.
- PostgreSQL, DB2, and Informix drivers are not declared in the POMs. Their enum entries alone do not make those connections operational.

Disposable sample databases (SQL Server with Contoso BI support, PostgreSQL, MySQL) for development and example indicators are documented in [samples/README.md](samples/README.md).
- MySQL enum value **0** now resolves correctly for newly submitted and reloaded connections; the transient type is derived from the stored numeric value.

Use reporting credentials restricted by the database server to the required read-only data. Connection and SQL authoring require ADMIN authority; ordinary users cannot submit arbitrary table DTO overrides or persist filter SQL. `MBI_REPORTING_ALLOWED_HOSTS` is an exact, comma-separated host allowlist set by the operator; empty disables reporting connections. Network JDBC URLs must match the selected driver; user-info, multi-host URLs, and unsupported driver properties are rejected. The current validator requires Oracle service URLs in `jdbc:oracle:thin:@//host:port/service` form. SQL guards reject comments, multiple statements, known writes/file operations, and common delay functions; JDBC requests read-only connections with a configurable `mbi.reporting.query-timeout-seconds` (default 30). These are defense-in-depth controls, not a general SQL sandbox. Trusted reporting authors and database-enforced read-only grants remain required. Dynamic filter and macro values now use typed JDBC parameters, and report execution/cube rendering have explicit resource limits described below. Administrator-authored SQL structure still requires trusted authors and database-enforced read-only privileges.

## Docker development

The main `docker-compose.yml` is self-contained for the backend and MySQL. The frontend lives in an optional `docker-compose.frontend.yml` override, so an absent frontend checkout no longer blocks backend commands.

### Configure once

For a new checkout, copy `.env.example` to `.env`. If `.env` already exists, preserve it and add missing settings instead of overwriting it. Set `MYSQLDB_ROOT_PASSWORD` to the password for the selected Compose database volume. For a fresh local database, `root` is a development default in the example. Keep `MYSQLDB_DATABASE=biserver` because the current entity mappings/migrations hardcode that name.

Generate a signing key and set it in your local `.env`, or export it in your development terminal:

```bash
export TOKEN_SIGNING_KEY="$(openssl rand -base64 32)"
# Generate the encryption key ONCE for a new database, then persist it securely.
export MBI_CONNECTION_ENCRYPTION_KEY="$(openssl rand -base64 32)"
export MBI_BOOTSTRAP_ADMIN_PASSWORD='<your-initial-admin-password>'
docker compose config --quiet
```

Persist both keys outside source control. Keep the signing key across restarts if existing login tokens should remain valid; the encryption key must remain the same for the database. Do not regenerate that key when reusing an existing volume. Compose fails early when the signing key, persistent encryption key, or database password is missing. These are local-development settings; the backend and database published ports bind only to `127.0.0.1`.

### MySQL in Docker, backend in IntelliJ

Start only the database (no backend image build, no signing keys required):

```bash
docker compose -f docker-compose.db.yml up -d --wait
docker compose -f docker-compose.db.yml down
```

`docker-compose.db.yml` defines just the MySQL service. It shares the same named `db` volume and port as the main Compose file, so existing local data carries over; run only one of the two stacks at a time. It binds to `127.0.0.1` and defaults the root password to the development value `root` when `MYSQLDB_ROOT_PASSWORD` is not set. An existing volume keeps its original password.

Run `MbiApplication` from the IDE with JDK 25 and these environment settings:

- `SPRING_PROFILES_ACTIVE=dev`
- `SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3307/biserver?allowPublicKeyRetrieval=true&sslMode=DISABLED`
- `SPRING_DATASOURCE_USERNAME=root`
- `SPRING_DATASOURCE_PASSWORD`: the same value as `MYSQLDB_ROOT_PASSWORD`
- `TOKEN_SIGNING_KEY`: the same generated signing key
- `MBI_CONNECTION_ENCRYPTION_KEY`: the persistent credential encryption key
- `MBI_BOOTSTRAP_ADMIN_PASSWORD`: only for initial seeded-admin activation
- `MBI_REPORTING_ALLOWED_HOSTS`: the reporting database hostnames you explicitly approve

The IDE-run backend listens on **8081** by default. If `MYSQLDB_LOCAL_PORT` is customized, use that port in its JDBC URL. TLS is disabled only for this local Docker database. This workflow supports normal IDE breakpoints and avoids rebuilding an image for each code change.

### Backend and MySQL in Docker

```bash
docker compose up -d --build --wait
docker compose logs -f back-end
```

The backend listens at `http://localhost:5000` (override host port with `SPRING_LOCAL_PORT`), explicitly uses the `docker` profile, and connects to `mysqldb:3306`. Host access to MySQL defaults to **3307**. Legacy `.env` variables `MYSQLDB_USER`, `MYSQLDB_DOCKER_PORT`, and `SPRING_DOCKER_PORT` are no longer used; the local stack deliberately uses root for initial schema DDL and fixed container ports.

MySQL's health check authenticates and selects the configured database before the backend starts. Compose's `--wait` verifies MySQL health and that the backend container is running; it is not an HTTP-readiness assertion for Spring. Check backend startup logs or an authenticated API request before relying on it. The backend image runs as a non-root OS user, using a Java 25 JRE and a separate Maven build stage. `.dockerignore` and explicit source copies exclude credentials, Git metadata, and host build outputs. BuildKit caches Maven downloads between builds.

The container starts the executable archive with `java -jar /app/app.jar`; OpenEdge and Bestcode are included in `BOOT-INF/lib` as regular dependencies resolved from the project-local Maven repository (`libs/`). No source reload is configured in this image workflow: rerun `docker compose up -d --build back-end` after code changes.

### Optional frontend

Set `MBI_FRONTEND_PATH` to the separate frontend checkout (default `../../mbi-front-end`, resolved relative to the main Compose file). That checkout must contain its Dockerfile and `.env.docker`; configure its API base URL for the backend host port.

```bash
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build
```

The frontend defaults to `http://localhost:3000`. `FRONTEND_LOCAL_PORT` overrides its host port. This external repository is not verified by the backend's build.

If the frontend checkout is a sibling of this repository, set `MBI_FRONTEND_PATH=../mbi-front-end` (the default assumes a different layout).

#### Frontend on host (frontend development)

For frontend work with hot reload, run only the backend and database in Docker and start the frontend on the host:

```bash
docker compose up -d --build --wait   # MySQL + backend on localhost:5000
# then, in the frontend checkout:
#   npm install && npm run dev
```

Point the frontend's `.env` at `http://localhost:5000/api/v1` (or `http://localhost:8081/api/v1` if the backend runs from your IDE). Use the full `docker-compose.frontend.yml` stack above only when you need to test the whole application containerized.


### Stop and preserve data

```bash
docker compose down
```

MySQL data persists in the named `db` volume. Adding `-v` deletes that data; do not use it to resolve credential issues unless the data is disposable. MySQL initialization variables create the database/root credentials only for a fresh volume; changing `.env` does not reset an existing database password. This stack creates its own database container/volume and does not automatically use a MySQL server already running at host port 3306.

## Reporting and resource limits

All reporting execution now goes through `ReportingQueryCompiler`, `BoundQuery`, and `ReportExecutor`. Dimension filters, metric WHERE filters, metric HAVING filters, date macros, and authenticated-user macros produce ordered placeholders and typed `setString`, `setBigDecimal`, or `setDate` bindings. Parameter values are never substituted into SQL text. The compiler resolves filter fields against the indicator's canonical fields and accepts only known operators, connectors, and aggregate functions.

SQL identifiers, expressions, and administrator-authored FROM/WHERE/fixed clauses remain SQL structure; JDBC parameters cannot represent them. Their static literals are not reinterpreted as dynamic filter parameters. Existing read-only SQL and destination restrictions still apply. Unbound placeholders in structural SQL are rejected, while a quoted literal `'?'` is preserved. Legacy restriction objects that have no supported execution mapping fail closed instead of being silently dropped. `getSqlExpression()` remains a deprecated display helper; application services no longer execute its interpolated output.

The existing API routes and successful `table`/`indicator` response envelope are preserved. Saved filter strings are parsed as the historical filter grammar, not executed as SQL. Parsing preserves escaped apostrophes, quoted commas, and `AND`/`OR` inside string values. Null optional metric/dimension restriction lists are treated as empty rather than failing cube initialization.

For new filter requests, `ConditionDTO.parameterValues` is an optional array of exact strings. Prefer it when a value contains semicolons, leading quotes, or significant whitespace. For example, a condition may contain `"parameterValues": ["O'Brien", "A AND B"]`; numeric and date fields convert those strings to typed JDBC values. The old `value` property remains supported: semicolons separate list values, and the unquoted legacy value `null` means IS NULL. With `parameterValues: ["null"]`, a text field instead matches the literal string `null`. `valuesMap`, `valueCount`, and `sqlValue` are legacy display metadata and do not control execution.

Text `like`, `notlike`, and `like%` operators preserve explicit `%`/`_` patterns; otherwise they build contains/not-contains/prefix patterns in the bound value. Dates accept strict `yyyy-MM-dd` or `dd/MM/yyyy`. Numeric filters reject invalid/non-finite values and extreme exponents; supported precision is at most 38 digits, with at most 18 fractional digits.

Default execution limits can be changed through the named environment variables in `.env.example` (Compose forwards them explicitly):

- `MBI_REPORTING_MAX_ROWS=10000`: maximum rows returned by SQL, after database-side filtering/grouping. JDBC requests one extra sentinel row; exceeding the limit fails the entire report, so totals are never silently computed from a truncated result.
- `MBI_REPORTING_MAX_DIMENSIONS=20000`: maximum pooled cube dimension nodes, including hierarchy nodes.
- `MBI_REPORTING_MAX_METRIC_CELLS=100000`: maximum reserved metric slots across coordinate maps, including totals and cells materialized during calculation/rendering. This bounds sparse-to-dense cube expansion.
- `MBI_REPORTING_MAX_OUTPUT_CELLS=200000`: maximum rendered cells/header slots; row/column spans contribute their logical area.
- `MBI_REPORTING_MAX_OUTPUT_CHARACTERS=5000000`: total rendered header/data text characters, rather than serialized JSON bytes.
- `MBI_REPORTING_MAX_VALUE_CHARACTERS=16384`: maximum individual materialized text value. Raw JDBC LOB objects are rejected; use an explicit bounded projection for LOB reporting.
- `MBI_REPORTING_TIMEOUT_MILLIS=30000`: cooperative deadline covering compilation, query execution, cube processing, and rendering. A scheduled JDBC cancellation complements deadline checks inside row ingestion, allocation, comparison, and rendering.
- `MBI_REPORTING_MAX_CONCURRENT=4`: reports allowed concurrently per application instance, including rendering. Additional work fails immediately rather than entering an unbounded queue.
- `MBI_REPORTING_FETCH_SIZE=256`: preferred fetch batch, automatically capped at the result-row sentinel limit for driver compatibility. MySQL uses cursor fetch and server-prepared statements to avoid eagerly buffering the entire report result.
- `MBI_REPORTING_QUERY_TIMEOUT_SECONDS=30`: JDBC statement timeout. It is capped by the remaining report deadline. Increase both time settings when a longer-running report is intentionally allowed.

Configuration uses positive values; invalid execution limits fail startup. The processing deadline is capped at one hour. Fixed compiler/input safeguards also apply: 128 top-level fields, 500 filter nodes per tree, depth 32, 2,000 bound parameters, 65,536 SQL characters, and bounded expression expansion. Calculated/order-field cycles and unknown references are rejected before recursive SQL/metadata construction. Decimal display positions must be between 0 and 18.

An exceeded limit returns an error body with `error` and a stable `code`, without a partial table:

- HTTP **413**: row, dimension, metric-cell, output, field, query, filter, or value limit (`REPORT_ROW_LIMIT`, `REPORT_DIMENSION_LIMIT`, `REPORT_CELL_LIMIT`, `REPORT_OUTPUT_LIMIT`, etc.).
- HTTP **408**: deadline, JDBC timeout, or cancellation (`REPORT_TIMEOUT` / `REPORT_CANCELLED`).
- HTTP **429**: concurrent report capacity exhausted (`REPORT_CONCURRENCY_LIMIT`).
- HTTP **400**: invalid filter types/operators, unsafe structural SQL, or unsupported saved filter grammar.

Try narrower filters or fewer dimensions before increasing a limit. These are logical resource budgets, not an exact JVM heap quota or a hard interrupt of arbitrary driver/native code. JDBC connection establishment, HTTP request parsing, and driver-specific network buffering need deployment/server limits as well. Read-only database accounts remain required. Real JDBC/reporting regression tests cover MySQL; other vendor drivers still need integration validation before deployment.

## Pagination and concurrent edits

Existing list routes keep returning their original arrays. New company-scoped endpoints are `GET /api/v1/{indicator,user,group,area,connection}/page?page=0&size=25`. Pages are zero-based, ordered by ID ascending, and limited to 100 items. Invalid bounds return 400. The JSON envelope contains `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`. Indicator totals include only records the current user can access; connection pages require ADMIN.

Editable metadata exposes an additive `version` number. Send the version you read when updating analyses, users, groups, connections, areas or individual analysis fields. Saved-filter updates accept the indicator version in `FiltersDTO.version`. A stale update returns **409** with `code: "STALE_VERSION"`; reload the resource and reconcile your changes before retrying. Successful updates return the new version where the route returns a body. Filter and field edits also invalidate the parent indicator version.

For compatibility, existing clients may omit `version`. Hibernate still rejects overlapping stale database writes, but detecting an edit made since the user's earlier read requires the client to send its version. New resources must omit versions. Existing GET-based sequence changes and list response shapes are retained.

Liquibase adds version columns and catalog indexes on startup. Back up production metadata before deploying the migration; do not roll back to an application that ignores versions while clients are editing. Pagination does not impose a new cap on legacy list routes, so migrate large-list frontend screens to the new page endpoints.

## Automated checks

Run `bash scripts/test-integration.sh` for the complete suite against disposable MySQL. Run `bash scripts/security-check.sh` for dependency, secret and Docker configuration checks; Java 25, Docker, Python 3 and network access are required. The script generates a resolved compile/runtime CycloneDX SBOM and scans it with pinned Trivy, then scans a snapshot of tracked/non-ignored source files. Local ignored `.env` files and build outputs are excluded. HIGH/CRITICAL findings or scanner failures produce a nonzero exit status. Reports stay in ignored `target/security`; treat secret-scan reports as sensitive. The scan covers the current working tree, not historical Git commits or a running deployment.

GitHub Actions runs tests and these scans on pushes, pull requests and weekly. A separate CodeQL job analyzes Java with security-extended queries. Actions are pinned to commit SHAs, checkout credentials are not persisted, and Dependabot proposes action/Maven/Docker updates. CodeQL must be available/enabled for the repository (private repositories may require GitHub Code Security). A local scan passing does not mean CodeQL has run or that proprietary vendor JARs have complete advisory coverage.

JPA reads and DTO construction run inside service transactions. Open EntityManager in View is disabled, so HTTP serialization performs no database reads. Indicator lists join their area/company data, related collections load in batches, and Hibernate rejects collection-fetch pagination. These changes address measured query behavior rather than promising a fixed performance percentage.

## API versioning

All API routes are prefixed with `/api/v1/`. This is the current stable version.

### Versioning policy

- **Breaking changes** (removing routes, changing request/response shapes, removing fields) increment the major version (`/api/v2/`).
- **Additive changes** (new routes, new optional fields, new query parameters) are released within the same major version.
- **Deprecation**: deprecated routes return a `Deprecation` HTTP response header and remain operational for at least one major version cycle. Clients should migrate before the deprecation window closes.
- **Content negotiation**: the API produces and consumes `application/json` by default. No custom media-type versioning is used.

### OpenAPI documentation

Machine-readable API documentation is generated at runtime:

- OpenAPI JSON: `GET /v3/api-docs`
- Swagger UI: `/swagger-ui/index.html`

These endpoints reflect the currently deployed code and are the authoritative source for request/response shapes.

