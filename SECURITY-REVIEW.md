# Bootstrap CLI Security Review

Review date: 2026-12-04

## Findings

| # | Severity | File | Lines | Finding | Confidence |
|---|----------|------|-------|---------|------------|
| 1 | ⚪ LOW | `src/main/java/com/proje/blokzincirbagisplatformu/BlokzincirBagisPlatformuApplication.java`; `src/main/resources/application.yaml` | 20–31; 3–6, 31–36 | Bootstrap uses the full Spring application context. Unrelated required configuration and application bean initialization can prevent the CLI from reaching its runner. | 9/10 |

No exploitable security vulnerability was identified in the reviewed CLI changes.

## Security and architecture checks

- `BlokzincirBagisPlatformuApplication.main` recognizes the exact `--admin-bootstrap` argument before creating the Spring context. It selects `WebApplicationType.NONE`, removes the mode argument before passing the remaining arguments to Spring, and adds a highest-priority bootstrap-mode property.
- `SchedulingConfiguration` enables scheduling only when `app.admin-bootstrap-mode=false`; the property defaults to false only in bootstrap mode and to scheduling-enabled for normal startup. The scheduled services are still instantiated as ordinary beans, but their `@Scheduled` methods are not activated in bootstrap mode.
- `AdminBootstrapCommandLineRunner` is conditional on bootstrap mode. Normal startup does not invoke it. The reviewed source contains no other application runners or scheduled components beyond the blockchain reconciliation and event scanning jobs.
- After bootstrap mode completes, `main` calls `SpringApplication.exit(context)` and passes its result to `System.exit`. The runner exposes exit code 0 on success and 1 on handled failures, so the context is closed and the result is propagated to the operating system.
- Missing or blank `BOOTSTRAP_ADMIN_SECRET` is rejected before prompting or calling `AdminBootstrapService`. A mismatch is rejected before `createChallenge`. The operator input is compared with the environment value using `MessageDigest.isEqual`.
- Secret and signature are not written to the CLI’s output or error messages. Exceptions are converted to generic CLI errors rather than logged. The signed challenge is intentionally printed so the operator can sign it. Java `String` copies cannot be explicitly cleared from memory; input arrays and encoded byte arrays are cleared where possible.
- The secret is not independently verified against a separate trusted source. The environment value serves as the expected value and the operator is prompted to re-enter it; this is a confirmation gate, not independent identity proof.
- The reviewed CLI changes do not modify `SecurityConfig`, JWT handling, or wallet-login methods. Normal mode retains servlet startup and scheduling.
- Bootstrap starts the broader application context, including database migration/configuration and unrelated integration beans. In particular, the regular configuration requires `DB_PASSWORD`, `JWT_SECRET`, and `BLOCKCHAIN_RPC_URL`. Missing or invalid unrelated configuration can stop bootstrap before the runner starts. This is the LOW-severity operational concern above; a future minimal bootstrap context/profile could reduce this coupling.

## Diff summary

The CLI-related working-tree changes reviewed:

- Modified `src/main/java/com/proje/blokzincirbagisplatformu/BlokzincirBagisPlatformuApplication.java` for pre-context mode selection and process exit.
- Added `src/main/java/com/proje/blokzincirbagisplatformu/config/SchedulingConfiguration.java` for conditional scheduling.
- Added `src/main/java/com/proje/blokzincirbagisplatformu/cli/AdminBootstrapCommandLineRunner.java`.
- Added `src/test/java/com/proje/blokzincirbagisplatformu/BlokzincirBagisPlatformuApplicationModeTest.java`.
- Added `src/test/java/com/proje/blokzincirbagisplatformu/cli/AdminBootstrapCommandLineRunnerTest.java`.

The worktree also contains other bootstrap implementation and test-database changes from earlier tasks. They were not part of this CLI review and are not included in this review-summary commit.

## Test coverage and limitations

The existing tests cover mode selection, runner conditionality, scheduling configuration in isolated application contexts, missing/blank/wrong secrets, successful service invocation, and generic failure output. The previously run focused suites reported 22 passing tests.

The tests do not exercise an actual forked process to verify OS exit codes and context shutdown end-to-end, run the complete application context in bootstrap mode against PostgreSQL, or prove that scheduled service methods make no external calls in that full context. No tests were rerun as part of this read-only review.
