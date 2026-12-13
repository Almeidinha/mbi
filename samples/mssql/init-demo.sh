#!/usr/bin/env bash
# Seeds the demo dataset into the samples MSSQL container.
# Usage: bash samples/mssql/init-demo.sh
set -euo pipefail
cd "$(dirname "$0")/../.."

SA_PASSWORD="${MSSQL_SA_PASSWORD:-MbiDev!Passw0rd}"
container=$(docker compose -f docker-compose.samples.yml --profile mssql ps -q mssql)
if [[ -z "$container" ]]; then
  echo "MSSQL samples container is not running. Start it with:" >&2
  echo "  docker compose -f docker-compose.samples.yml --profile mssql up -d --wait" >&2
  exit 1
fi

sqlcmd_path=/opt/mssql-tools18/bin/sqlcmd
if ! docker exec "$container" test -x "$sqlcmd_path"; then
  sqlcmd_path=/opt/mssql-tools/bin/sqlcmd
fi

docker exec -i "$container" "$sqlcmd_path" -S localhost -U sa -P "$SA_PASSWORD" -C \
  < samples/mssql/demo.sql
echo "Demo dataset (mbi_demo) seeded."
