# MBI backend

MBI is a Java/Spring Boot backend for a business intelligence application. It stores BI definitions and access metadata in MySQL, connects to external business databases through JDBC, builds SQL from indicator definitions and filters, and processes results into tabular or multidimensional JSON for a separate frontend.

This guide describes the current Java 25/Spring Boot 4.2 backend, security fixes, reporting limits and cleanup. The original review backlog is retained as historical context; the delivered-fixes sections identify what changed and what remains.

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
- Keep both bundled JARs available: `mbi-data/src/main/resources/libs/openedge.jar` and `mbi-cube/src/main/resources/JbcParser-1.0.jar`. They remain local licensed `system` dependencies; the web module explicitly packages both in `BOOT-INF/lib`.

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

For analysis creation, consult `AnalysisInput`: it includes `connectionId`, `name`, `tableType` (1 default, 2 multidimensional), `defaultDisplay`, `biAreaByArea`, `fields`, `biSearchClause`, `biFromClause`, `biWhereClause`, and `permissions`. Nested DTOs determine the exact JSON shape. There is no generated OpenAPI contract in this repository; do not assume generic CRUD payloads fit all routes.

## External database support

`DatabaseType` declares MySQL, SQL Server, Oracle, PostgreSQL, DB2, Informix, and OpenEdge. Driver availability is narrower than that list:

- Maven includes MySQL, SQL Server, and Oracle JDBC dependencies.
- OpenEdge is supplied as a local system JAR and included in the executable JAR's runtime classpath.
- PostgreSQL, DB2, and Informix drivers are not declared in the POMs. Their enum entries alone do not make those connections operational.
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

```bash
docker compose up -d --wait mysqldb
```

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

The container starts the executable archive with `java -jar /app/app.jar`; OpenEdge and Bestcode are included in `BOOT-INF/lib`. Local `systemPath` declarations remain until licensed artifacts can be published to an authorized repository. No source reload is configured in this image workflow: rerun `docker compose up -d --build back-end` after code changes.

### Optional frontend

Set `MBI_FRONTEND_PATH` to the separate frontend checkout (default `../../mbi-front-end`, resolved relative to the main Compose file). That checkout must contain its Dockerfile and `.env.docker`; configure its API base URL for the backend host port.

```bash
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build
```

The frontend defaults to `http://localhost:3000`. `FRONTEND_LOCAL_PORT` overrides its host port. This external repository is not verified by the backend's build.

### Stop and preserve data

```bash
docker compose down
```

MySQL data persists in the named `db` volume. Adding `-v` deletes that data; do not use it to resolve credential issues unless the data is disposable. MySQL initialization variables create the database/root credentials only for a fresh volume; changing `.env` does not reset an existing database password. This stack creates its own database container/volume and does not automatically use a MySQL server already running at host port 3306.

## Parameterized queries and report limits (2026-12-10)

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

Verification includes real MySQL filter execution and cube rendering, literal injection-shaped data, date/decimal WHERE+HAVING bindings, saved-filter round trips, exact row boundaries, explicit allocation/output failures, concurrency permit release, monotonic deadlines, and cancellation/cleanup of a blocked JDBC statement. Final Java 17 verification passed **85 checks** (7 cube, 52 data, 26 web; no failures or errors), and the Docker backend image built successfully. That reporting batch preceded the toolchain upgrade described below. Run `bash scripts/test-integration.sh` with JDK 25 and Docker; it creates and removes a disposable database and does not use the existing development database.

## Delivered security fixes (2026-12-09)

- Enforced company ownership and indicator read/write grants across the exposed service paths. User, group, connection, permission, and SQL-authoring changes require administrators; favorite toggles target only the current user. Shared groups cannot be edited by one company's administrator. New analyses and permission changes are transactional.
- Blocked debug routes and repository-export bypasses, restricted CORS origins, and hardened JWT account-state/signature/expiry failures. Successful API response structures and existing routes are retained where possible.
- Removed shared profile signing keys/passwords, made new/reset user passwords explicit and BCrypt-hashed, disabled legacy shared-default accounts, and added one-time seed-admin bootstrap. Passwords are excluded from DTO/entity/projection responses and sensitive `toString()` output.
- Added AES-GCM connection-password storage with a startup transition for legacy plaintext, approved reporting hosts/driver options, read-only SQL checks and JDBC execution, query timeouts, and deterministic metadata connection/result-set cleanup. Per-call Hikari pools were replaced with unpooled JDBC connections; bounded shared pooling remains future work; report and cube limits are now implemented below.
- Fixed regex replacement of filter values containing dollars/backslashes and rejected invalid numeric text instead of treating it as SQL. Narrowed partial-totalization payload fields to `FieldDTO` so deserialization cannot traverse an internal engine/ObjectMapper graph; this also fixed an existing HTTP 415 error on indicator DTO requests.

Compatibility changes are intentional: denied access returns 403, authentication failures return 401, credentials are no longer returned, user creation requires a password, and SQL/connection authoring is administrator-only. Foreign or invisible IDs return 403 rather than revealing record existence. The unused `userEmail` header is no longer required for user creation; identity always comes from authentication.

The security suite covers access isolation, user/group grants, permission escalation, JWT signature/expiry/account state, CORS, credential serialization/encryption, JDBC resources, explicit password creation, legacy-secret migration, bootstrap idempotence, and analysis/permission rollback. Final verification: **55 checks passed** in `bash scripts/test-integration.sh` (37 data-module checks and 18 web-module checks, including 12 database-backed checks). The default `bash mvnw test` passed **43 database-independent checks** and skipped the 12 opt-in database checks. The Docker configuration validates with the required keys, and the rebuilt Java 17 container passed an isolated live HTTP/JDBC smoke test: bootstrap login, rejection of the old default password, anonymous 401, authenticated health UP, blocked debug access, secret-free connection creation, encrypted storage, metadata retrieval, and rejection of an unapproved reporting host. All disposable test containers/volumes were removed; the pre-existing development database was not used by these tests. That security batch preceded the toolchain upgrade described below. The local `.env` file is preserved on disk but removed from tracking and ignored; only `.env.example` belongs in source control. Historic credentials in Git history need operator rotation; repository configuration changes cannot revoke them.

## Initial validation before security fixes (2026-12-09)

This was a source/configuration review across the modules, compilation, database-backed context tests, fresh-database migrations, repeat startup, packaging, and archive inspection. It was not a live penetration test, an exhaustive dead-code proof, a dependency vulnerability scan, or a benchmark.

- `bash mvnw -B verify` with the machine's default **Java 25.0.2** failed compiling `mbi-model`: Lombok-generated accessors were not available. This is evidence that the existing toolchain cannot simply be run under Java 25 unchanged; explicit annotation-processor setup and compatible Lombok must be tested.
- `verify` with **Java 17** initially failed because MySQL was unavailable, then because the committed dev credentials were rejected. With working local credentials supplied only through environment overrides, the next run confirmed `Unknown database 'biserver'`, reproducing the bootstrap flaw described above.
- A temporary JDBC URL containing `createDatabaseIfNotExist=true` created the local `biserver` database, and Liquibase successfully applied **214 changesets**. Hibernate schema validation and the application-context test passed. The full reactor reported **BUILD SUCCESS**: **1 test, 0 failures, 0 errors**.
- A second Java 17 `verify` run used the normal project JDBC URL with only credential environment overrides. It also passed; Liquibase reported **0 changesets run, 214 previously applied**. This validates fresh-database migrations, repeat startup, JPA schema validation, and packaging under the current Java 17 stack. It does not exercise live HTTP routes or external reporting/cube execution. No database credentials were written to repository configuration.
- `package -DskipTests` with Java 17 passed for all modules and produced the executable web JAR.
- Compilation reported ignored Lombok builder initializers, unchecked operations, and numerous unmapped MapStruct target properties. Maven warned about both project-local `systemPath` dependencies.
- Archive inspection found the vendor JARs only as resource JARs inside `mbi-data`/`mbi-cube`; neither was present as an independent `BOOT-INF/lib` dependency. Spring Boot does not automatically add arbitrary JAR resources nested inside dependency JARs to the classpath.
- The web archive resolved Jackson **2.15.4**, Hibernate Validator **8.0.1.Final**, Hibernate ORM **6.4.4.Final**, and SQL Server JDBC **12.4.2.jre11**. These differ in places from versions pinned in library-module POMs; assess both standalone module compilation and final application resolution.
- Before the Docker fixes, `docker compose config --quiet` failed because the external frontend environment file was absent and warned about the obsolete top-level `version`. After separating the optional frontend and fixing the main configuration, base Compose validation passes with the required environment variables.
- The updated Docker image built successfully. An isolated Compose project with a fresh disposable database volume and dynamically allocated localhost ports started successfully; MySQL became healthy, Liquibase applied **214 changesets**, and Spring listened on container port **5000**. The container ran as UID **999** (`mbi`) without the source build tree or an `.env` file in `/app`.
- Container HTTP smoke checks confirmed anonymous protected access was denied (**403**), the seeded demo login returned a JWT, authenticated `GET /api/v1/indicator/list` returned **200**, and authenticated `/actuator/health` returned **200 / UP**. The summary-list route returned its existing **404** for no indicators. No actual reporting query or populated cube was exercised.
- Both vendor classes were loadable through the container launcher: Bestcode `MathParserFactory` resolved, and the OpenEdge driver executed its own main method, reporting **5.1.4.000142**. This establishes classpath availability, not external-server compatibility or a safe library upgrade target.
- The optional frontend override passed Compose structure validation with environment-file resolution disabled; its external checkout, environment file, build, and application were not available for a runtime test. The isolated smoke-test containers and disposable database volume were removed afterward; the pre-existing local MySQL database was not used by this container test.

## Original review backlog (historical baseline)

This section records the original findings. Several security/correctness items have now been addressed above; remaining upgrades, performance work, and broader cleanup are not implemented by this security batch.

### Priority 0: authorization and secrets

1. **Enforce company ownership and permissions on every operation.** `BITenantServiceImpl.findAll/findById/update/patch/deleteById` and `BIIndServiceImpl` use unscoped repository operations. `SecurityConfiguration` requires authentication but defines no role checks for protected CRUD routes; no method authorization was found. A connection UUID or indicator ID is not an access check. Scope repository queries to the authenticated company and enforce read/write/admin permissions, including POST table DTO overrides, filters, metadata, user/group edits, and delete operations. Add negative tests using users from different companies and groups.
2. **Stop returning secrets.** `ConnectionController` serializes `BITenantEntity`, including its password. `BIUserController` returns an entity on `/email/` and `BIUserSummary` (which includes `getPassword()`) on `/summary/email`. Use separate request/response DTOs, never return password hashes or reporting passwords, and avoid credential-bearing generated `toString()` methods. Encrypt retrievable reporting credentials using managed keys or store secret references.
3. **Rotate committed secrets and remove hardcoded account passwords.** `.env` is tracked and not ignored; profile files contain database credentials and signing keys. `BIUserServiceImpl.save` assigns the same fixed BCrypt hash to new users. Move secrets to deployment configuration, ignore local secret files, rotate any credentials used beyond local development, and introduce a one-time invitation/password-set flow. The legacy `EncryptionBase64.encryptionRSA` is Base64 encoding, not RSA encryption.
4. **Constrain SQL execution and outbound connections.** `AnalysisServiceImpl.getTableAsJson` executes generated SQL from saved or request-supplied definitions; SQL clauses and reporting connection URLs are client-editable. Parameterize filter values, validate SQL structure/identifiers, restrict query-authoring privileges and database destinations, and use read-only reporting accounts. `TextCondition.applyValues` uses `replaceFirst` with an unescaped replacement string, so `$` and backslashes in values also risk substitution errors. Prepared statements do not by themselves make arbitrary SQL fragments safe.

### Priority 1: runtime correctness and resource management

5. **Manage reporting datasources.** `ConnectionManager` creates a new datasource for every call. With the current Hikari dependency this creates independent pools without an owner that closes them, risking accumulating pools, threads, and connections. Introduce a bounded registry keyed by connection ID/configuration version, close pools on eviction/update/shutdown, and measure pool use under concurrency. Set query timeouts, row/cell limits, fetch sizes, and cancellation behavior; the analysis path currently sets none.
6. **Fix database-type derivation and missing drivers.** Derive `DatabaseType` consistently for value 0 and newly created/updated connections. Validate supported types and report missing drivers before query execution.
7. **Repair vendor dependency packaging.** Publish the licensed OpenEdge and Bestcode artifacts to an authorized Maven repository (or deliberately replace them), remove `systemPath`, and test `java -jar` execution of both affected features. They must be normal runtime dependencies, not nested resource files. Confirm vendor licensing and Java support first.
8. **Make analysis writes atomic.** `createAnalysis` saves the indicator and then separate permission collections without a service transaction. A later failure can leave partial data. Put metadata mutations within transactional use-case boundaries and test rollback. Keep long-running reporting queries outside those metadata write transactions.
9. **Handle authentication failures properly.** Return actual 401/403 statuses rather than an HTTP 200 error envelope; implement or remove public signup. Catch malformed/expired JWT failures at the filter boundary and return a consistent 401 response. JWT authentication must recheck disabled-account state: `isTokenValid` currently checks only username/expiry and the filter constructs an authenticated token directly.
10. **Replace silent success/null behavior.** Filter controller errors return `null`; multiple CRUD services return null/empty placeholders; missing analysis IDs can be dereferenced before a 404 is produced. Establish explicit not-found/domain errors and centralized `ProblemDetail` responses. Several create handlers declare 201 but return `ResponseEntity.ok`, producing 200 instead. Correct mutation-via-GET and PATCH semantics as well.
11. **Define update semantics.** `AnalysisServiceImpl.updateAnalysis` updates the table type and selected existing-field properties, but does not update the name, SQL clauses, permissions, or connection. Null field lists and null field IDs can fail. Separate metadata edits from display-layout edits, validate inputs, preserve server-owned company fields, and add optimistic locking for concurrent edits.
12. **Fix request binding and validation.** Replace WebSocket `@PathParam` in `DatabaseInfoController` with MVC `@RequestParam`. Add `@Valid`, nested constraints, bounded collection/string sizes, and typed IDs. Remove the unused `javax.validation` API and consistently use Jakarta validation with the Boot validation starter.

### Priority 2: configuration, maintainability, and performance

13. **Consolidate configuration.** Keep common settings in web, use runtime profiles explicitly, remove ineffective Maven profile properties and unused `jwt.auth.*`/`dev.local.url` settings, bind typed validated configuration, restrict CORS to configured frontend origins (currently any origin with credentials), and disable verbose SQL logging in production. Give migration DDL and runtime DML separate privilege models. Fix the duplicated `.properties` segment in message bundle filenames so `spring.messages.basename=messages/messages` can resolve them.
14. **Control repository API exposure.** `spring-boot-starter-data-rest` is present with public Spring Data repositories. Its default repository detection can expose additional repository endpoints beyond the written controllers, still subject to the coarse authenticated-only rule. Explicitly disable exports or remove Data REST if unused; inspect the actual route inventory after startup.
15. **Reduce module coupling without speculative abstractions.** The parent declares security, JWT, devtools, Lombok, and test dependencies for every module, including cube. Move dependencies to their owning modules and versions to dependency management; use Boot's BOM for its supported stack. Remove redundant explicit JUnit/Mockito declarations supplied by the test starter. Keep the cube independent of Spring/security and extract SQL generation/execution/rendering responsibilities from broad BI classes using small cohesive interfaces where implementations really differ.
16. **Address mapping/build warnings deliberately.** Share MapStruct configuration and make unmapped targets errors once intentional omissions are marked. Review warnings for lost filter/permission data. Add `@Builder.Default` only to values that must survive builder creation (not mechanically to every field); `HTMLTable`, `HTMLStyle`, and `CellProperty` currently trigger warnings. Replace raw collections and unsafe casts with typed collections. Align Java release configuration: parent targets 17, cube declares 16, data repeats source/target 17; use a common release/toolchain policy.
17. **Optimize measured hotspots.** Reuse Boot's configured `ObjectMapper`; `AnalysisServiceImpl` currently constructs one per table request. Replace eager `Optional.orElse(serviceCall())` with `orElseGet` in analysis/filter DTO fallbacks to avoid unnecessary repository lookups. Remove Set/List conversion chains, double-brace map initialization, and repeated permission-list scans where simple typed loops suffice. Paginate list endpoints, use projections/fetch plans for JPA relationship-heavy reads, and measure N+1 queries. Startup confirms Open EntityManager in View is enabled by default; establish explicit read transactions and DTO fetch plans before disabling it to prevent hidden serialization-time queries. Bound result and cube cardinality before adding caching; include company/permissions in any future cache key. Benchmark SQL time separately from cube processing and rendering.
18. **Remove or quarantine legacy/debug paths after reachability checks.** `JdbcPage` and inactive `DataSourceManager` have no references outside their own source files; `JdbcPage` also has null paging methods and incorrect last-page arithmetic. `RestAuthenticationEntryPoint` is an unreferenced alternate component with an uninjected resolver. These are candidates, not proven safe deletions: check framework discovery and external consumers. Gate/remove `TestController` and `TestService` from production. Inventory null-returning CRUD stubs and unused exception/utility wrappers. Do not delete `ConnectionBean`, the math parser, POI, or Gson just because newer alternatives exist: source references remain.
19. **Build meaningful regression coverage before refactoring.** Add isolated tests for JWT failure/expiry/disabled users, company/permission enforcement, secret-free serialization, MySQL enum value 0, filter quoting/macros and date boundaries, decimal rounding/totals, cube outputs, and transactional rollback. Use disposable MySQL integration tests for Liquibase and JPA validation, and packaged-JAR tests for vendor class loading. Capture representative existing frontend request/response contracts before changing endpoints.
20. **Add repeatable quality checks.** CI should run the pinned JDK/wrapper build, unit/integration tests, formatting, static analysis (for example SpotBugs), dependency/secret scanning, and container checks. None of those dedicated lint/security gates is currently configured in the POMs. Introduce tools with a reviewed baseline rather than mixing a repository-wide formatting rewrite into behavioral fixes.

## Modernized toolchain (2026-12-10)

The build now targets **Java 25 LTS**, **Spring Boot 4.2.0**, and **Maven 3.10.2**. Docker uses the same Java/Maven versions and a non-root Temurin 25 runtime. Java 25 is the current LTS baseline; Java 27 is a newer feature release. Boot 4.2 supports both, but this project chooses the LTS lifecycle. See [Boot requirements](https://docs.spring.io/spring-boot/system-requirements.html) and the [migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide).

Boot's BOM owns the compatible Spring, Security, Hibernate, Jackson, Validator, Liquibase, JDBC and test stack. Outdated Jackson/Validator/MySQL pins, redundant JUnit/Mockito dependencies, and the unused `javax.validation` API were removed. Independent dependencies use MapStruct **1.6.3** (stable, not 1.7 beta), Lombok **1.18.48**, JJWT **0.13.0**, Commons Lang **3.22.0**, Gson **2.15.0**, POI **6.0.0**, and Oracle **ojdbc17 23.26.4.0.0**. Lombok processing is explicit in every module; MapStruct API and processor versions share one property. Mockito runs as a startup Java agent for compatibility with modern JDK instrumentation restrictions.

HTTP JSON now uses Jackson 3 (`tools.jackson`), retaining Jackson annotations and Boot's `spring.jackson.use-jackson2-defaults=true` for request/response compatibility. JJWT uses its Gson adapter and current signing/parser APIs, preserving HS256 signatures and 24-hour expiry without introducing Jackson 2 databind. Security provider construction, Boot auto-configuration imports and modular MVC/Liquibase/security test starters were migrated. Hibernate's stricter validation exposed a String/boolean mismatch in `BIGraphAlertPK.isMark`; its type now matches the entity. No database schema migration was needed for that Java mapping correction.

Benefits include maintained framework releases, accumulated dependency fixes, current JDK support, and a consistent build/runtime toolchain. Performance gains have not been benchmarked; virtual threads remain an explicit future decision. The MySQL server image stays **8.0.36** so this application migration does not also change database storage compatibility.

The bundled OpenEdge and Bestcode JARs remain unchanged: their local `1.0` Maven labels do not identify available vendor releases or license entitlement. The math parser has a Java 25 regression check; actual OpenEdge, Oracle and SQL Server connectivity still requires representative vendor servers and credentials. The subsequent cleanup described below embeds both vendor JARs and removes Docker’s extra classpath bridge. Verify those databases before deploying their reporting connections.

Run `bash scripts/test-integration.sh` with Java 25 and Docker for the full suite, including disposable MySQL migrations, authorization, rollback, reporting limits and typed SQL bindings. The script never uses the development database. Additional upgrade checks cover the bundled formula parser and POI workbook output. Build the deployable image with `docker build -t mbi:local .`.

Upgrade verification passed **87 tests** (9 cube, 52 data, 26 web), with no failures, errors or skips. The Maven 3.10.2/Java 25 Docker build passed; an isolated packaged-container smoke test passed anonymous 401, bootstrap sign-in, JWT authentication, and health UP. Disposable containers, volumes and network were removed. The resolved graph contains Jackson 3 databind without Jackson 2 databind.

## Review improvements and cleanup (2026-12-10)

- **Early input protection:** field validation now rejects indirect cycles, excessive depth and excessive expanded mapping work (including shared DAGs). The same checks run before report/analysis mapping and filter construction/saving. Filter trees, parameter arrays, legacy values and text lengths are bounded. Analysis fields are capped at 128 and permission lists at 1,000 entries.
- **Explicit filter failures:** malformed filter requests return the existing generic 400 error shape, and resource-limit failures retain their 413/code response. Build/remove failures no longer return null with HTTP 200. Successful payloads, including legacy `value`, remain compatible.
- **Lower overhead:** analysis responses reuse Boot's configured thread-safe ObjectMapper; redundant permission scans were removed. Batch metadata routes open one reporting connection per request and close each metadata ResultSet. Table batches accept up to 128 nonblank names of at most 512 characters; larger/invalid requests return 400. Returned list/map shapes and ordering are preserved.
- **Smaller runtime surface:** removed the denied TestController/TestService/TestRepository stack, unreferenced JdbcPage and DataSourceManager, the unused alternate authentication entry point, empty advice classes, unimplemented clause services, and unused broad CRUD/verification methods. Explicit security denials for debug/signup/unknown routes remain. Data REST was removed; repositories are no longer an alternate HTTP API. Spring Security/JWT/Commons dependencies now belong to data, devtools to web; cube has no production Spring/Security/JWT dependencies.
- **Configuration and rendering:** removed ineffective Maven profiles and obsolete properties, corrected message bundle filenames, validated and quoted schema identifiers before DDL, aligned renderer/entity builder defaults, initialized the Excel palette lazily, and closed workbooks/output streams after export.
- **Executable packaging:** the web module explicitly includes the existing local vendor JARs via Boot's `includeSystemScope`; duplicate JAR resources are excluded from data/cube archives. Docker uses ordinary `java -jar`, without `/app/lib` copies. This fixes distribution class loading without replacing or republishing proprietary artifacts. Maven system-scope warnings remain; a licensed repository migration is separate work.

This pass preserves successful API behavior; invalid/oversized requests now fail explicitly. It does not remove persisted legacy entities or database tables merely because controllers do not reference them. Pagination, optimistic locking, broader JPA fetch-plan/OSIV changes, production workload benchmarks, dedicated dependency/static-analysis CI, and vendor-server integration remain separate improvements requiring additional contract or deployment validation. No performance percentage or absence of vulnerabilities is claimed.

Cleanup verification: **101 tests passed** (9 cube, 62 data, 30 web; zero failures/errors/skips) using `bash scripts/test-integration.sh` on Java 25. The final Docker image built successfully and passed isolated anonymous-401, bootstrap-login, JWT and authenticated-health checks with its normal `java -jar` launcher. Archive inspection confirmed `mathparser-1.0.jar` and `openedgejdbc-1.0.jar` in `BOOT-INF/lib`; OpenEdge's driver main loaded and reported its version from the packaged image. This verifies class loading, not vendor-server connectivity. All disposable test containers/volumes/networks were removed; the existing development database was not used. `git diff --check` passed.
