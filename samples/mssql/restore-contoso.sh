#!/usr/bin/env bash
# Restores a Contoso BI backup (.bak) into the samples MSSQL container.
#
# 1. Download a Contoso BI sample database (e.g. ContosoRetailDW.bak or ContosoDW.bak)
#    from Microsoft's SQL Server samples.
# 2. Copy it into samples/mssql/backups/
# 3. Start the container:  docker compose -f docker-compose.samples.yml --profile mssql up -d --wait
# 4. Run:                 bash samples/mssql/restore-contoso.sh [file.bak] [database-name]
#
# The logical file names inside the backup are detected automatically, so any
# Contoso/SQL Server sample .bak works. The database name defaults to the file name.
set -euo pipefail
cd "$(dirname "$0")/../.."

SA_PASSWORD="${MSSQL_SA_PASSWORD:-MbiDev!Passw0rd}"
container=$(docker compose -f docker-compose.samples.yml --profile mssql ps -q mssql)
if [[ -z "$container" ]]; then
  echo "MSSQL samples container is not running. Start it with:" >&2
  echo "  docker compose -f docker-compose.samples.yml --profile mssql up -d --wait" >&2
  exit 1
fi

bak="${1:-$(ls samples/mssql/backups/*.bak 2>/dev/null | head -1 || true)}"
if [[ -z "$bak" || ! -f "$bak" ]]; then
  echo "No .bak file found. Put a Contoso backup in samples/mssql/backups/ or pass its path." >&2
  exit 1
fi
bak_name=$(basename "$bak")
database="${2:-${bak_name%.bak}}"
# Keep the identifier safe for T-SQL bracketed names.
database=$(printf '%s' "$database" | tr -c 'A-Za-z0-9_' '_')

sqlcmd_path=/opt/mssql-tools18/bin/sqlcmd
if ! docker exec "$container" test -x "$sqlcmd_path"; then
  sqlcmd_path=/opt/mssql-tools/bin/sqlcmd
fi
run_sqlcmd() {
  docker exec -i "$container" "$sqlcmd_path" -S localhost -U sa -P "$SA_PASSWORD" -C -b "$@"
}

echo "Reading backup file list from /backups/${bak_name}..."
file_list=$(run_sqlcmd -h -1 -W -s '|' \
  -Q "SET NOCOUNT ON; RESTORE FILELISTONLY FROM DISK = N'/backups/${bak_name}'")

moves=""
database_lc=$(printf '%s' "$database" | tr '[:upper:]' '[:lower:]')
while IFS='|' read -r logical _ type _; do
  [[ -z "${logical:-}" ]] && continue
  case "${type:-}" in
    D) extension=mdf ;;
    L) extension=ldf ;;
    *) continue ;;
  esac
  # Reuse the original file names only when they belong to the target database;
  # otherwise prefix with the target name so files of another database are not in use.
  base="${logical%_log}"
  base_lc=$(printf '%s' "$base" | tr '[:upper:]' '[:lower:]')
  if [[ "$base_lc" == "$database_lc" ]]; then
    physical="${logical}.${extension}"
  else
    physical="${database}_${logical}.${extension}"
  fi
  moves+=", MOVE N'${logical}' TO N'/var/opt/mssql/data/${physical}'"
done <<< "$file_list"

if [[ -z "$moves" ]]; then
  echo "Could not read the backup file list. Is ${bak_name} a valid SQL Server backup?" >&2
  exit 1
fi

echo "Restoring ${bak_name} as database [${database}]..."
run_sqlcmd -Q "RESTORE DATABASE [${database}] FROM DISK = N'/backups/${bak_name}' WITH REPLACE, STATS = 10${moves}"
echo "Restored. Query it with:"
echo "  docker exec -it ${container} ${sqlcmd_path} -S localhost -U sa -P '<password>' -C -Q \"SELECT name FROM [${database}].sys.tables\""
