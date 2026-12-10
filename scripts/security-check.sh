#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

# Pin both the scanner and generator. Reports/cache never enter the source snapshot.
scanner='aquasec/trivy:0.77.0@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36'
reports="$PWD/target/security"
cache="${TRIVY_CACHE_DIR:-${TMPDIR:-/tmp}/mbi-trivy-cache}"
snapshot=$(mktemp -d "${TMPDIR:-/tmp}/mbi-security.XXXXXX")
trap 'rm -rf "$snapshot"' EXIT
mkdir -p "$reports" "$cache"
rm -f "$reports/dependencies.json" "$reports/source.json"

bash mvnw -B -ntp -DskipTests package \
  org.cyclonedx:cyclonedx-maven-plugin:2.9.3:makeAggregateBom \
  -DincludeTestScope=false -DoutputFormat=json -DoutputName=bom
cp target/bom.json "$reports/bom.json"

# Include current tracked and untracked non-ignored files, excluding local .env,
# generated outputs and symlinks. Never mount the developer's checkout/secrets.
python3 - "$snapshot" <<'PY'
from pathlib import Path
import shutil,subprocess,sys
root=Path.cwd()
destination=Path(sys.argv[1])
for raw in subprocess.check_output(['git','ls-files','-z','--cached','--others','--exclude-standard']).split(b'\0'):
    if not raw: continue
    relative=Path(raw.decode())
    source=root/relative
    if source.is_symlink() or not source.is_file(): continue
    target=destination/relative
    target.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(source,target)
PY

scan() {
  docker run --rm --read-only --cap-drop=ALL --security-opt=no-new-privileges \
    --user "$(id -u):$(id -g)" --tmpfs /tmp \
    --mount "type=bind,src=$cache,dst=/cache" \
    --mount "type=bind,src=$reports,dst=/reports" \
    --mount "type=bind,src=$snapshot,dst=/src,readonly" \
    "$scanner" "$@" --cache-dir /cache --no-progress --exit-code 1 --severity HIGH,CRITICAL
}
status=0
scan sbom --format json --output /reports/dependencies.json /reports/bom.json || status=1
scan fs --offline-scan --scanners secret,misconfig --format json --output /reports/source.json /src || status=1
# Print identifiers and file/line locations, never matched secret values.
python3 - "$reports" <<'PY'
import json,sys
from pathlib import Path
for name in ['dependencies','source']:
    p=Path(sys.argv[1])/(name+'.json')
    if not p.exists():
        print(name+': scanner did not produce a report')
        continue
    report=json.loads(p.read_text())
    findings=0
    for result in report.get('Results') or []:
        for kind in ['Vulnerabilities','Misconfigurations','Secrets']:
            for issue in result.get(kind) or []:
                findings+=1
                print(name,issue.get('Severity'),issue.get('VulnerabilityID') or issue.get('ID') or issue.get('RuleID'),result.get('Target'),issue.get('PkgName',''))
    print(name+': '+str(findings)+' HIGH/CRITICAL findings')
PY
exit "$status"
