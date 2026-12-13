# Sample reporting databases

Development databases to point MBI indicators at (these are *reporting*
databases, not the metadata database). All services live in
[`docker-compose.samples.yml`](../docker-compose.samples.yml) behind Compose
profiles, so you can start just the one you need:

```bash
docker compose -f docker-compose.samples.yml --profile postgres up -d --wait
docker compose -f docker-compose.samples.yml --profile mssql up -d --wait
docker compose -f docker-compose.samples.yml --profile mysql up -d --wait
# stop (keeps data in named volumes)
docker compose -f docker-compose.samples.yml --profile postgres down
```

Then create a connection in MBI (ADMIN only) pointing at `localhost` and add
`localhost` to `MBI_REPORTING_ALLOWED_HOSTS`. Ports bind to `127.0.0.1` only.
Override any setting with environment variables (all have development
defaults in the compose file).

## Provided databases

### SQL Server (MSSQL) - Contoso BI / demo

| | |
|---|---|
| Port | `1433` (`MSSQL_LOCAL_PORT`) |
| User / password | `sa` / `MbiDev!Passw0rd` (`MSSQL_SA_PASSWORD`) |
| JDBC URL | `jdbc:sqlserver://localhost:1433;databaseName=ContosoRetailDW;encrypt=false;trustServerCertificate=true` |
| Database type | MSSQL |

The container needs at least ~2 GB of RAM. After it is healthy:

```bash
# Built-in tiny demo dataset (database mbi_demo):
bash samples/mssql/init-demo.sh

# Contoso BI: download a .bak (e.g. ContosoRetailDW.bak) from Microsoft's
# SQL Server samples, put it in samples/mssql/backups/, then:
bash samples/mssql/restore-contoso.sh
```

`restore-contoso.sh` detects the logical file names inside the backup, so any
Contoso/SQL Server sample `.bak` works. The `.bak` files are git-ignored.

### PostgreSQL - demo dataset

| | |
|---|---|
| Port | `5432` (`POSTGRES_LOCAL_PORT`) |
| Database / user / password | `mbi_demo` / `mbi` / `mbi` |
| JDBC URL | `jdbc:postgresql://localhost:5432/mbi_demo` |
| Database type | POSTGRE |
| Driver | not bundled - add `org.postgresql:postgresql` to `mbi-data`/`mbi-web` |

On first start, `samples/postgres/init/01-mbi-demo.sql` creates the schema
`mbi_demo` with `product`, `customer` and `sale` tables and a few rows.

### MySQL - demo dataset

| | |
|---|---|
| Port | `3308` (`SAMPLE_MYSQL_LOCAL_PORT`) - avoids the metadata MySQL on 3306/3307 |
| Database / user / password | `mbi_demo` / `root` / `mbi` |
| JDBC URL | `jdbc:mysql://localhost:3308/mbi_demo?allowPublicKeyRetrieval=true` |
| Database type | MYSQL |

On first start, `samples/mysql/init/01-mbi-demo.sql` seeds the same demo dataset.

Reset a sample database by removing its volume, e.g.:

```bash
docker compose -f docker-compose.samples.yml --profile postgres down -v
```

## Other supported databases

MBI's `DatabaseType` enum also includes Oracle, DB2, Informix and OpenEdge.
Those cannot be shipped as ready-to-use containers here:

- **Oracle**: `container-registry.oracle.com/database/express:21.3.0-xe` is
  public but large and requires accepting Oracle's license/login. Use it with
  the Oracle JDBC driver (`jdbc:oracle:thin:@//localhost:1521/XEPDB1`).
- **DB2**: IBM publishes `icr.io/db2_community/db2`, gated by license
  acceptance and requiring several GB of memory.
- **Informix**: no freely redistributable image; an Informix instance is
  required from IBM Passport Advantage.
- **OpenEdge**: proprietary Progress product; use an existing OpenEdge
  installation. The bundled `openedgejdbc` driver in `libs/` only provides
  the client.

For the JDBC drivers that are not bundled (PostgreSQL, DB2, Informix), add the
driver dependency to the module POMs before connecting.
