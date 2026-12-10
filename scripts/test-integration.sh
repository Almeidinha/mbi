#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

# JDK 25 and Docker are required. Never uses a developer's existing database.
container_id=""
cleanup() {
  if [[ -n "$container_id" ]]; then docker rm --force --volumes "$container_id" >/dev/null; fi
}
trap cleanup EXIT
container_id=$(docker run --detach --rm \
  --env MYSQL_ROOT_PASSWORD=integration-only \
  --env MYSQL_DATABASE=biserver \
  --publish 127.0.0.1::3306 mysql:8.0.36)
ready=false
for ((attempt=0; attempt<120; attempt++)); do
  if docker exec --env MYSQL_PWD=integration-only "$container_id" \
      mysql --protocol=TCP --host=127.0.0.1 --user=root --database=biserver --execute='SELECT 1' >/dev/null 2>&1; then
    ready=true
    break
  fi
  sleep 1
done
if [[ "$ready" != true ]]; then
  docker logs "$container_id"
  exit 1
fi
mysql_address=$(docker port "$container_id" 3306/tcp)
export SPRING_DATASOURCE_URL="jdbc:mysql://${mysql_address}/biserver?allowPublicKeyRetrieval=true&sslMode=DISABLED"
export SPRING_DATASOURCE_USERNAME=root
export SPRING_DATASOURCE_PASSWORD=integration-only
export SPRING_PROFILES_ACTIVE=test
export MBI_INTEGRATION_TEST=true
export TOKEN_SIGNING_KEY="$(openssl rand -base64 32)"
export MBI_CONNECTION_ENCRYPTION_KEY="$(openssl rand -base64 32)"
export MBI_REPORTING_ALLOWED_HOSTS=localhost
bash mvnw -B verify "$@"
