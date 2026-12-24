# Mini Core Banking

A small Java 21 / Spring Boot 4 transfer API built to show two things:

1. **Concurrent requests and retries do not corrupt balances** (within the tested scenarios).
2. **When something goes wrong, the logs lead to the cause.**

It is a learning and portfolio project, not a banking system. There is no ledger.

## Run

Requires Java 21 and Docker.

```bash
./gradlew build          # runs the tests (they start PostgreSQL with Testcontainers)
docker compose up -d     # app, PostgreSQL, Prometheus, Grafana
docker compose down      # stop (data volumes are kept)
```

All ports are bound to `127.0.0.1`: API `8080`, Grafana `3000`, Prometheus `9090`, PostgreSQL `5433`.
Example requests are in [`test.http`](test.http).

## API

| Method and path | Purpose |
| --- | --- |
| `POST /accounts`, `GET /accounts`, `GET /accounts/{id}` | Create and read accounts |
| `POST /accounts/transfer` | Transfer (requires `idempotencyKey`) |
| `GET /transfers`, `GET /transfers/account/{id}` | Transfer history |
| `GET /transfers/reconciliation/failed` | Lists FAILED rows only; it does not reconcile balances |

## How a transfer stays correct

- Balances and history commit in one transaction.
- A transaction-scoped lock and a unique constraint on `idempotencyKey` make a retry return the stored result.
- Both accounts are locked in id order to avoid deadlocks between opposite transfers.
- Overflow, decimal amounts and negative balances are rejected (the last one also by a database constraint).
- A business rejection is stored as `FAILED`. A repeat of it returns **200 with `status=FAILED`**, so clients must read the status.

The two bugs found and fixed here are described in [Transfer Integrity Hardening](docs/integrity-hardening.md).

## Tracing a problem

Send `X-Request-ID` (or use the one returned in the response). Then:

```bash
docker compose logs app | grep <request-id>
```

Each transfer attempt logs its outcome, error code, transfer id and account ids.
Unexpected errors log the stack trace. Idempotency keys and owner names are not written by these log lines;
database error messages logged by libraries may include submitted values.
The request id is also stored in the transfer history.

Metrics (`bank_transfer_*`) and a Grafana dashboard are provisioned. There are no alerts.

![Grafana dashboard during a local test run of 25 transfers and some invalid requests](docs/images/dashboard.png)

## Limitations

- **No authentication or authorization.** Run it locally only; do not expose it to a network.
- Default passwords are for local development.
- No ledger, currency, or pagination.
- Infrastructure failures roll back and leave no history row.
- Readiness does not check the database; `/actuator/health` does.
- No cloud deployment.

## Documents

[Architecture](docs/ARCHITECTURE.md) · [Domain model](docs/DOMAIN_MODEL.md) · [Decisions](docs/adr) ·
[v1 review](docs/V1_REVIEW.md), the first prototype and the bug that started v2
