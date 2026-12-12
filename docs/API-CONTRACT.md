# API contract capture

The HTTP contract is generated at runtime by springdoc-openapi:

- OpenAPI JSON: `GET /v3/api-docs`
- Swagger UI: `/swagger-ui/index.html`

`SecurityIntegrationTest.openApiContractIsExposed` asserts that the document is
served and still contains the core routes, so accidental route removals fail CI.

## Snapshot and diff before changing endpoints

Capture the current document from a running instance (or from the test suite):

```bash
curl -s http://localhost:8081/v3/api-docs | python3 -m json.tool > docs/openapi.snapshot.json
```

After a change, regenerate and diff:

```bash
git diff docs/openapi.snapshot.json
```

Review every removed path, removed field and changed type as a potential
breaking change for the frontend. Keep snapshots out of the request path; they
are review artifacts, not runtime configuration.

## Rules for compatible changes

- Additive only within `/api/v1`: new paths, new optional request fields, new
  response fields.
- Never rename or remove a field or path without coordinating the frontend
  release; deprecate first (see the API versioning section in the README).
- Pages use the stable `PageResult` envelope (`content`, `page`, `size`,
  `totalElements`, `totalPages`, `first`, `last`).
