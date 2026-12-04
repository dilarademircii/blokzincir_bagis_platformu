# Blokzincir BaÄŸÄ±ÅŸ Takip Platformu â€” Backend

Spring Boot backend for managing donation campaigns, wallet-based authentication,
institution applications, expenses, audit records, reports, and Sepolia donation
verification. This repository does not include a frontend or production
deployment configuration.

## Requirements

- Java 21
- PostgreSQL (a fresh application database for a new local installation)
- Internet access to the configured Ethereum Sepolia JSON-RPC endpoint for
  blockchain-backed operations

The Maven wrapper is included; a separate Maven installation is not required.

## Local configuration

Set configuration in the process environment or a local, untracked environment
file. Never put passwords, JWT secrets, RPC credentials, wallet private keys, or
seed phrases in source files or commit them.

Required application variables:

| Variable | Purpose |
| --- | --- |
| `DB_USERNAME` | PostgreSQL application user |
| `DB_PASSWORD` | PostgreSQL application user's password |
| `JWT_SECRET` | Secret used to sign JWTs; use a strong, randomly generated value |
| `BLOCKCHAIN_RPC_URL` | Sepolia JSON-RPC URL; keep provider credentials private |

`BLOCKCHAIN_PRIVATE_KEY` is an optional configuration property in
`application.yaml`. The regular application flows should not require a private
key; do not set one unless a separately reviewed feature explicitly requires
server-side signing. Never use a production wallet key for local development.
`BLOCKCHAIN_EXPENSE_CONTRACT_ADDRESS` is a separate, optional setting for the
new expense registry. Leave it unset until that contract has been reviewed and
deployed; the existing donation contract address remains unchanged.

The local datasource defaults to `localhost:5432/blokzincir_bagis_db`, and the
HTTP server listens on port `8081`. The configured contract is the existing
Sepolia deployment `0x1E857D23Af68ec39a39b3336f071AA5967A6724d` on chain ID
`11155111`. The contract source, ABI, and network information are documented in
[`blockchain/README.md`](blockchain/README.md).

Start the application from the repository root:

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway applies migrations on startup and Hibernate uses `ddl-auto: validate`;
Hibernate does not create or update the schema. Review the datasource target and
existing Flyway history before first startup. Do not point a local run at a
database containing data you need to preserve unless its schema and migration
history have been explicitly checked.

## Database migrations

Migrations are under `src/main/resources/db/migration` and are applied in
version order by Flyway. The current sequence is V1 through V14. Existing
migration files are versioned schema history: do not edit or delete them to
repair a database. Add a new forward-only migration for future schema changes.

## Tests

PostgreSQL integration tests require a dedicated database named
`blokzincir_bagis_test_db` and a separate login named
`blokzincir_bagis_test_user`. Create them using a PostgreSQL administrator
account; these commands do not touch the development database:

```powershell
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U postgres -d postgres
```

At the `psql` prompt, create the dedicated role and database. `\password`
prompts securely instead of putting the password in SQL or shell history:

```sql
CREATE ROLE blokzincir_bagis_test_user LOGIN;
\password blokzincir_bagis_test_user
CREATE DATABASE blokzincir_bagis_test_db OWNER blokzincir_bagis_test_user;
\connect blokzincir_bagis_test_db
GRANT CONNECT ON DATABASE blokzincir_bagis_test_db TO blokzincir_bagis_test_user;
GRANT USAGE, CREATE ON SCHEMA public TO blokzincir_bagis_test_user;
```

If your PostgreSQL administrator is not named `postgres` or the server is not
on `localhost:5432`, use the correct local administrator and connection
settings. If either dedicated name already exists, inspect it rather than
dropping or altering it blindly. The test login needs access only to this
database and schema so Flyway can create its migration history and application
objects.

In the same PowerShell session that will run Maven, set the connection values.
The password is entered as a hidden prompt and is not printed:

```powershell
$env:TEST_DB_URL = "jdbc:postgresql://localhost:5432/blokzincir_bagis_test_db"
$env:TEST_DB_USERNAME = "blokzincir_bagis_test_user"
$securePassword = Read-Host "Test database password" -AsSecureString
$passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $env:TEST_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
}
```

In IntelliJ IDEA, add the same three variable names to the test Run/Debug
Configuration's **Environment variables** field; provide the password locally
and do not commit it. The test profile fails closed unless all variables are
present and the JDBC URL names exactly `blokzincir_bagis_test_db`. Before
running Maven, verify the login connects to that database and
`SELECT current_database()` returns exactly `blokzincir_bagis_test_db`. Do not
use the development database for tests. The test Spring profile runs Flyway
migrations and keeps Hibernate `ddl-auto: validate` enabled; Flyway `clean` is
disabled and tests do not reset the database.

Run the complete Maven test suite:

```powershell
.\mvnw.cmd test
```

Run a package build:

```powershell
.\mvnw.cmd verify
```

After verification, clear the password from the current shell:

```powershell
$env:TEST_DB_PASSWORD = $null
```

Tests use mocks/fakes for blockchain behavior and must not send real
transactions. A failed test or a missing test database configuration is not a
successful verification.

## API and authentication

- Swagger UI: `http://localhost:8081/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8081/v3/api-docs`
- API route and access contract: [`API_ENDPOINTS.md`](API_ENDPOINTS.md)

Authentication uses a signed wallet challenge followed by a JWT Bearer token.
The wallet nonce/verification flow is documented in the API contract. Current
roles are `BAGISCI`, `KURUM_YONETICISI`, `SISTEM_YONETICISI`, and `DENETCI`.

## Blockchain scope and external dependencies

The configured Sepolia contract and ABI support the existing donation flow.
The current deployed contract's `paraCek(address payable,uint256)` operation
does not identify an expense, campaign, recipient purpose, or proof, and has no
expense event. The separate `HarcamaKayitSozlesmesi` source and ABI provide an
on-chain proposal plus an independent approver record. Its `ExpenseRecorded`
event links the database expense ID, campaign, ETH amount, supplier wallet, and
the SHA-256 hash of the first evidence document.

This registry records an attestation; it does **not** hold, transfer, or prove
payment of ETH. The DB expense can only be marked complete after a matching
`ExpenseRecorded` event has passed the configured confirmation and canonical
block checks, but that status is not a payment receipt. Actual payout remains a
separate funds-transfer operation and is not implemented by this contract.
The contract has owner-managed institution-manager and expense-approver
allowlists. After a separately reviewed deployment, operators must configure
the approved institution managers and system-approver wallets through owner
transactions; the backend never signs or sends these transactions.

The wallet-driven flow is:

1. A verified manager for the campaign's institution requests
   `GET /api/harcamalar/{id}/blockchain/proposal` and submits its returned
   calldata from the manager's wallet.
2. A different, verified system administrator requests
   `GET /api/harcamalar/{id}/blockchain/approval` and submits its calldata.
3. The system administrator registers the mined approval transaction hash with
   `POST /api/harcamalar/{id}/blockchain/confirm`. The backend verifies the
   Sepolia receipt, contract address, sender, event payload, institution
   manager, campaign, amount, supplier, and evidence hash.
4. The event scanner ingests the event. The consumer waits for
   `blockchain.confirmations` and checks canonical block data before confirming
   the linked DB operation. A reorg never silently reverses a previously
   confirmed expense; it is marked non-canonical and requires manual
   reconciliation.

Set `BLOCKCHAIN_EXPENSE_CONTRACT_ADDRESS` and
`blockchain.expense-event-scan-start-block` only after a new contract deployment
is explicitly approved. The proposal and approval wallet transactions,
allowlist setup, any funding, and deployment are external operator actions and
are not performed by this backend.

## File uploads

Evidence and institution documents are stored beneath the configured local
upload directory (`uploads/kanit-belgeleri` by default). Keep this directory
private, backed up as appropriate for local development, and outside version
control. The API validates supported content and size; production-grade
object-storage deployment is not configured here.

