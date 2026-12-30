# GymPR release readiness

This is an engineering baseline, not a declaration that GymPR is production-ready or a public open-source license grant. Keep the existing Kotlin/Compose and Express/Prisma architecture. No license is added; rights remain with their respective holders. Repository visibility and permissions are separate decisions.

## CI and delivery gates

The CI workflow runs on pull requests and main pushes with read-only workflow permissions. It uses a disposable PostgreSQL service with test-only credentials, canonical migrations, Prisma generation, existing fake-database regression tests plus a real constraint/rollback/HTTP smoke test and a high-severity production-dependency audit. Android checks use the checked-in wrapper, the declared Java/SDK toolchain, lint, unit tests and debug assembly. The backend container is built and a non-root runtime and HTTP health endpoint checked. No runner accesses a production database, payment provider or secret.

After checks succeed, manually dispatch the workflow on main to build an **unsigned** Android release-candidate AAB and checksum. The artifact is review-only and expires after seven days. Production signing, Play Console distribution, backend image publication and deployment require separately configured environments, protected credentials, a reviewed release commit and maintainer approval. The backend image is built, not pushed. The release candidate is not a signed or deployable production guarantee.

## Database migration adoption

The initial migration describes the existing canonical schema. Apply it on a **fresh, disposable** PostgreSQL environment using `npx prisma migrate deploy`. Do not apply it blindly to an existing installation: the maintainer must inspect schema drift, back up data, test a rehearsal copy and confirm an appropriate baseline or reviewed migration plan. Never run demo seeds against production.

## Maintainer configuration (no paid upgrade required for this workflow)

- Enable Actions on the fork and require the successful backend, Android and container check names on main where branch protection is available.
- Restrict main updates to reviewed pull requests; require code-owner review only once authorized maintainers are defined. Do not expose secrets to fork PRs.
- Enable dependency alerts and private security reporting where available. Review third-party workflow pins and dependency upgrades as part of maintenance.
- Use an isolated staging database, separate credentials, production HTTPS API URL, audited secrets, backup/restore rehearsal and operator-owned deployment target.
- Keep real payment processing disabled until sandbox provider integration, authenticated signed events, replay/idempotency, entitlements and reconciliation tests pass.

## Remaining release blockers

This baseline does not repair all 11 application issues. In particular, a green schema smoke check does not prove complete authorization, media proof, QR attendance, payment, mobile lifecycle or privacy readiness. Close production blockers only with real database, API and physical-device evidence; run Android instrumented tests before shipping. Release only after security review, real user journeys, authorization-denial tests, migration rollback and observability are verified.
