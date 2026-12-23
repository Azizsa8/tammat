# Tammat Core

The claims record every party's app connects to (docs/decisions/ADR-0002-separate-connected-apps.md).
It owns the claim state, the legal clocks, the audit log and the event feed, in its own `DATA_DIR`.
No other app reads that folder: they call the API in `packages/contracts/openapi.yaml`.

- Run: `DATA_DIR=./data PORT=8090 node server.mjs`
- Test: `npm test` (starts Core on a random port with a temp folder)
- Add a party: `DATA_DIR=./data node admin.mjs org:create --type insurer --name "Demo Insurer" --code INS-A`
  prints its key once. Put the key in that app's own server settings, never in a browser or the repo.

Settings (environment): `CASH_ROUTE=on` offers cash settlement (off in the pilot),
`DRIVER_APP_URL` for the link texted to drivers, `CORS_ORIGINS` for driver web apps,
`ALLOW_LOCAL_WEBHOOKS=on` for development only.

The workflow each action follows is `docs/design/claims-workflow.md`. The one product rule still
waiting for the product owner is `driverAcceptanceRequired()` in `lib/machine.mjs`.
