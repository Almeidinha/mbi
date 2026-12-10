# MBI backend

MBI is a Java/Spring Boot backend for a business intelligence application. It stores BI definitions and access metadata in MySQL, connects to external business databases through JDBC, builds SQL from indicator definitions and filters, and processes results into tabular or multidimensional JSON for a separate frontend.

This guide describes the current code. The security fixes below have been implemented without changing Java, Spring, or library versions. The original review backlog is retained as historical context; the delivered-fixes section identifies what changed and what remains.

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

- Java **17** is the declared baseline. Use JDK 17 for the existing build.
- Spring Boot **3.2.5** manages most Spring, Hibernate, Jackson, logging, test, and JDBC dependency versions.
- The checked-in Maven wrapper uses Maven **3.8.4**. A global Maven installation is optional.
- MySQL is required for application startup and the existing context test. Compose pins MySQL **8.0.36**.
- Docker with Compose is optional. The supplied full-stack Compose configuration also needs a separate frontend checkout.
- Keep both bundled JARs available: `mbi-data/src/main/resources/libs/openedge.jar` and `mbi-cube/src/main/resources/JbcParser-1.0.jar`. Their current `system` dependency configuration has runtime packaging problems described below.

On macOS, select the baseline JDK before building:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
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

Select the Spring profile at **runtime** using `SPRING_PROFILES_ACTIVE` or `--spring.profiles.active=...`. The Maven `dev`, `prod`, and `docker` profiles only set `activatedProperties`; nothing in the checked-in configuration consumes it. Consequently, `-Pprod` alone does not select the production Spring profile.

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

From the repository root with JDK 17, run the database-independent checks:

```bash
bash mvnw test
```

The database-backed context and security integration tests are opt-in and skipped by default, so this command does not touch your development database. Run the full suite with Docker:

```bash
bash scripts/test-integration.sh
```

That script creates a disposable MySQL 8.0.36 container, selects a temporary localhost port, generates test keys, runs `verify` with the `test` profile and `MBI_INTEGRATION_TEST=true`, then removes only its own container and anonymous data volume. It tests real Liquibase migrations, JPA mappings, service transactions, and the HTTP security/controller stack through MockMvc. It does not use your existing MySQL server or development volume. JDK 17, Docker, and OpenSSL are prerequisites.

Do not manually enable the integration flag against a development or production database: the suite writes fixtures and runs migrations. Application startup itself also runs migrations and the credential transition described above.

To build an executable artifact without running that database-dependent test:

```bash
bash mvnw clean package -DskipTests
java -jar mbi-web/target/mbi-web-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

Skipping tests is a packaging check, not evidence that the API works. For production-style configuration, supply deployment credentials and use `--spring.profiles.active=prod`. The `.jar` extension is required. The default URL is `http://localhost:8081` in dev or `http://localhost:5000` in prod/docker.

The current executable archive has a known vendor-library classpath issue, so successful packaging does not establish that cube calculations or OpenEdge connections can execute.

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
- OpenEdge is supplied as a local system JAR, which is not on the executable JAR's runtime classpath as currently packaged.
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

Run `MbiApplication` from the IDE with JDK 17 and these environment settings:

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

MySQL's health check authenticates and selects the configured database before the backend starts. Compose's `--wait` verifies MySQL health and that the backend container is running; it is not an HTTP-readiness assertion for Spring. Check backend startup logs or an authenticated API request before relying on it. The backend image runs as a non-root OS user, using a Java 17 JRE and a separate Maven build stage. `.dockerignore` and explicit source copies exclude credentials, Git metadata, and host build outputs. BuildKit caches Maven downloads between builds.

The container uses Spring Boot's `PropertiesLauncher` to load the bundled OpenEdge and Bestcode JARs from `/app/lib`. This fixes their classpath for this image; the underlying `systemPath` Maven dependencies and ordinary `java -jar` packaging still need the proposed repository-level fix. No source reload is configured in this image workflow: rerun `docker compose up -d --build back-end` after code changes.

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

Verification includes real MySQL filter execution and cube rendering, literal injection-shaped data, date/decimal WHERE+HAVING bindings, saved-filter round trips, exact row boundaries, explicit allocation/output failures, concurrency permit release, monotonic deadlines, and cancellation/cleanup of a blocked JDBC statement. Final Java 17 verification passed **85 checks** (7 cube, 52 data, 26 web; no failures or errors), and the Docker backend image built successfully. Java, Spring Boot, and all dependency versions remain unchanged. Run `bash scripts/test-integration.sh` with JDK 17 and Docker; it creates and removes a disposable database and does not use the existing development database.

## Delivered security fixes (2026-12-09)

- Enforced company ownership and indicator read/write grants across the exposed service paths. User, group, connection, permission, and SQL-authoring changes require administrators; favorite toggles target only the current user. Shared groups cannot be edited by one company's administrator. New analyses and permission changes are transactional.
- Blocked debug routes and repository-export bypasses, restricted CORS origins, and hardened JWT account-state/signature/expiry failures. Successful API response structures and existing routes are retained where possible.
- Removed shared profile signing keys/passwords, made new/reset user passwords explicit and BCrypt-hashed, disabled legacy shared-default accounts, and added one-time seed-admin bootstrap. Passwords are excluded from DTO/entity/projection responses and sensitive `toString()` output.
- Added AES-GCM connection-password storage with a startup transition for legacy plaintext, approved reporting hosts/driver options, read-only SQL checks and JDBC execution, query timeouts, and deterministic metadata connection/result-set cleanup. Per-call Hikari pools were replaced with unpooled JDBC connections; bounded shared pooling remains future work; report and cube limits are now implemented below.
- Fixed regex replacement of filter values containing dollars/backslashes and rejected invalid numeric text instead of treating it as SQL. Narrowed partial-totalization payload fields to `FieldDTO` so deserialization cannot traverse an internal engine/ObjectMapper graph; this also fixed an existing HTTP 415 error on indicator DTO requests.

Compatibility changes are intentional: denied access returns 403, authentication failures return 401, credentials are no longer returned, user creation requires a password, and SQL/connection authoring is administrator-only. Foreign or invisible IDs return 403 rather than revealing record existence. The unused `userEmail` header is no longer required for user creation; identity always comes from authentication.

The security suite covers access isolation, user/group grants, permission escalation, JWT signature/expiry/account state, CORS, credential serialization/encryption, JDBC resources, explicit password creation, legacy-secret migration, bootstrap idempotence, and analysis/permission rollback. Final verification: **55 checks passed** in `bash scripts/test-integration.sh` (37 data-module checks and 18 web-module checks, including 12 database-backed checks). The default `bash mvnw test` passed **43 database-independent checks** and skipped the 12 opt-in database checks. The Docker configuration validates with the required keys, and the rebuilt Java 17 container passed an isolated live HTTP/JDBC smoke test: bootstrap login, rejection of the old default password, anonymous 401, authenticated health UP, blocked debug access, secret-free connection creation, encrypted storage, metadata retrieval, and rejection of an unapproved reporting host. All disposable test containers/volumes were removed; the pre-existing development database was not used by these tests. No Java, Spring, or dependency versions were changed. The local `.env` file is preserved on disk but removed from tracking and ignored; only `.env.example` belongs in source control. Historic credentials in Git history need operator rotation; repository configuration changes cannot revoke them.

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

## Upgrade assessment (checked 2026-12-09)

Updating this project is worthwhile, but “latest of every artifact” is not a compatible dependency strategy. Use a supported Spring Boot BOM, update independent libraries deliberately, and test each database/serialization boundary. No version changes have been applied or validated by an upgraded build in this review.

### Java and Spring

- **Java 17 → Java 25 LTS** is the preferred long-lived target to evaluate. Java 27 is the latest feature release shown by Oracle; latest feature release and latest LTS are different choices. Java 21 can serve as an intermediate step. Newer JDKs offer runtime/GC improvements and virtual threads for blocking I/O, but cube CPU/memory costs and database connection limits remain. Benchmark throughput, latency, memory, and GC before claiming a performance gain. Virtual threads require explicit configuration and load testing; an upgrade alone does not enable them. See [Oracle Java releases](https://www.oracle.com/java/technologies/java-se-glance.html) and [Java downloads/LTS](https://www.oracle.com/java/technologies/downloads/).
- **Spring Boot 3.2.5 → 4.2.x** is the current target family to evaluate; official 4.2.0 release notes are published. First establish a green baseline, migrate through the latest 3.5.x as directed by the Boot 4 migration guide, then address 4.0 and subsequent minor migration notes. Benefits include maintained dependencies/security fixes, framework improvements, observability, and startup improvements. The primary project risks are Jackson 3 package/API changes, Hibernate/JPA behavior and SQL generation, Security configuration API changes, modular starter/test changes, and Liquibase compatibility. This project already uses Jakarta persistence/servlet APIs, so it is not a fresh Boot 2-to-3 migration. Sources: [Boot 4 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide), [Boot 4.2 release notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.2-Release-Notes), [Jackson 3 migration](https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring/).
- Upgrade the Maven wrapper **3.8.4 → 3.10.2** (current stable per Apache), refresh wrapper checksums, and align the Docker build toolchain. Maven 4 remains a preview on the checked download page and is not the proposed baseline. See [Apache Maven downloads](https://maven.apache.org/download.cgi).

### Dependency inventory and disposition

- **Spring starters, Spring Security, Hibernate ORM, Jackson core/databind/modules, Liquibase, Actuator/Micrometer, logging, JUnit, Mockito, and Maven lifecycle plugins:** upgrade as the selected Boot parent/BOM set. Do not independently force their newest major versions. Remove the explicit Jackson annotations **2.13.3** and Hibernate Validator **8.0.0.Final** pins in model after checking the managed equivalents. The final current web archive already resolves 2.15.4/8.0.1.Final respectively, demonstrating differing module/application resolution. Jackson 3 requires reviewing imports and direct `ObjectMapper` construction, including JJWT integration. Hibernate Validator's standalone latest is **9.2.0.Final**, but use the Boot-compatible version; [Hibernate release information](https://hibernate.org/validator/releases/).
- **Lombok:** currently inherited from Boot; the published changelog lists **1.18.48** with Java 27 support. Ensure explicit annotation processing is configured in every module using Lombok when moving to a modern JDK; data already declares processor paths, model/cube/web do not. Keep `lombok-mapstruct-binding` **0.2.0** until its compatibility is tested, rather than inventing a newer version. [Lombok changelog](https://projectlombok.org/changelog).
- **MapStruct 1.6.0.Beta1 → 1.6.3**, latest stable on its reference page. Update the API and processor together, inspect generated mapping changes, and verify Lombok interoperability. [MapStruct reference guide](https://mapstruct.org/documentation/reference-guide/).
- **JJWT 0.11.5 → 0.13.0**, latest on the official release page. Keep API/impl/Jackson modules aligned; make implementation and serializer runtime dependencies where appropriate. Adapt parser/builder calls and test signatures, key decoding, expiry, invalid tokens, and chosen Jackson compatibility. [JJWT releases](https://github.com/jwtk/jjwt/releases).
- **Commons Lang 3.14.0 → 3.22.0**, shown by the current project page; prefer the Boot-managed version if supplied by the selected BOM. Test utility behavior used in SQL/filter paths. [Commons Lang](https://commons.apache.org/proper/commons-lang/).
- **Gson 2.10.1 → 2.15.0**, latest on the official release page. It is still imported by legacy BI classes. Consolidate on Jackson only after checking actual usages and preserving JSON contracts. [Gson releases](https://github.com/google/gson/releases).
- **Apache POI 5.2.5 → 6.0.0**, latest stable listed by Apache. Excel HSSF rendering actively uses it; review API changes and compare exported workbook styles, formulas, totals, and memory use. POI is not an unused dependency. [POI downloads](https://poi.apache.org/download.html).
- **MySQL Connector/J 8.3.0 → 26.10.0**, current recommended series on the vendor page. Prefer a compatible Boot-managed driver and verify the actual MySQL server version, TLS/authentication, timezone handling, metadata queries, and streaming behavior. Driver upgrades and database-server upgrades are separate operations. [Connector/J guide](https://dev.mysql.com/doc/connector-j/en/), [release notes](https://dev.mysql.com/doc/relnotes/connector-j/en/).
- **SQL Server JDBC:** currently Boot-managed, resolved as **12.4.2.jre11**; the vendor release page lists **13.6.0**. Select the JRE-compatible artifact and test TLS defaults, certificates, result types, and metadata queries against deployed servers. [Microsoft JDBC releases](https://learn.microsoft.com/en-us/sql/connect/jdbc/release-notes-for-the-jdbc-driver?view=sql-server-ver16).
- **Oracle JDBC ojdbc10 19.22.0.0:** evaluate the current **26ai (23.26.4.0)** driver family and appropriate JDK artifact using Oracle's compatibility matrix. This is not an automatic coordinate/version substitution; deployed Oracle server support determines the choice. [Oracle JDBC downloads](https://www.oracle.com/database/technologies/appdev/jdbc-downloads.html).
- **javax.validation:validation-api 2.0.1.Final:** remove if the source usage audit remains empty, rather than upgrading the obsolete namespace. The current application already contains Jakarta Validation as well; use Boot's Jakarta validation starter.
- **OpenEdge `1.0` and Bestcode mathparser `1.0`:** these are local Maven labels, not reliable vendor release identifiers. Latest versions and JDK certification cannot be established from these POMs. Identify artifact provenance/vendor support and licensing, fix packaging, and run compatibility tests; replace only with regression coverage.
- **MySQL container 8.0.36 and Maven/OpenJDK Docker image:** choose maintained vendor-supported tags/digests after testing backup/restore, migrations, collation/SQL-mode behavior, and the selected JDK. Do not combine a destructive database major upgrade with application dependency modernization.

### Suggested implementation order

1. Establish isolated tests and a working packaged runtime; fix vendor dependencies and connection-type/pool lifecycle defects.
2. Close authorization/secret exposure/default-password issues and make configuration reproducible.
3. Make writes transactional, validate inputs, stabilize HTTP/error contracts, and capture cube/SQL behavior in tests.
4. Normalize dependency ownership and BOM management; upgrade independent libraries in small batches and scan the resolved dependency graph for vulnerabilities.
5. Move through the documented Boot migration path and evaluate Java 25 LTS with compatible processors/drivers. Verify migrations and frontend contracts on disposable databases.
6. Remove proven-unused code and optimize measured query/cube bottlenecks. Compare representative outputs and performance after each change.
