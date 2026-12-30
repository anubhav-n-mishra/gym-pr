# Member privacy and access

| Resource | Access |
| --- | --- |
| Public gym details and search | Gym information and member count. No individual performance highlights. |
| Global ranking | Signed-in accounts. Highest score per athlete, up to 50 entries. |
| Gym ranking | The gym owner and active members within their membership dates. |
| Record history | Only the signed-in account's own records. No proof locations. |
| Join queue and roster | Owner of that gym. Member summaries contain ID and name. |
| Booking list and cancellation | Booking holder only. A missing or unrelated booking returns 404. Creation requires current membership covering the whole slot and available capacity. |

Ranking labels are positions, not persistent identities. The caller can identify their own entry. Other entries carry rank placeholders for Android compatibility. The video URL field stays empty. Small groups and unusual scores may still allow inference. Scores have no verification or consent guarantee in this schema.

## Integration check

Use a disposable local PostgreSQL database with a name ending in `_test`. Set DATABASE_URL for that database only. From backend, run `npm ci`, `npm run prisma:generate`, provision the canonical schema, then run `npm test` and `node --test test/privacy.postgres.test.js`. The integration test starts Express on loopback, creates isolated accounts and records, and cleans up its fixtures.

## Booking policy

PUT /bookings/capacity/:gymId accepts an owner-only integer capacity from 0 to 1000. Zero pauses new bookings and is the default. Changes preserve existing reservations. POST /bookings accepts gymId, sessionType and dateTime (ISO timestamp with offset, on a whole UTC hour within 90 days). All types share the same hourly limit. A repeat reservation returns the existing confirmation. Only the booking holder may cancel, and repeated cancellation is safe.

Apply the unchanged initial schema from CI baseline bb3a5ff followed by 20261230010000_booking_sessions using prisma migrate deploy. Rehearse on a copy first. Duplicate active reservations or emails colliding after normalization abort the transaction. Resolve with the data owner before retrying. Review existing non-hourly reservations before enabling capacity. Roll back by restoring a verified pre-migration backup and the matching application release.

## Authentication and transport

Use a random JWT_SECRET of at least 32 bytes. Registration requires 12 non-padding characters or more and at most 72 UTF-8 bytes. Existing accounts must sign in again. Login and registration issue a 30-minute bearer and a single-use refreshToken. POST /auth/refresh rotates that token within a fixed seven-day session. POST /auth/logout and /auth/logout-all revoke one or all sessions. Expired or revoked session rows can be purged after expiry. AUTH_ATTEMPTS defaults to 20 per client IP per 15 minutes per process. Configure shared limits and trusted proxy handling before scaling out. Browser origins require explicit CORS_ORIGINS entries. Terminate TLS at the ingress and restrict direct API access.

Android targets API 36. Set GYMPR_API_URL via Gradle property or environment to an HTTPS origin ending in / (no path, credentials, query or port). Without it the app displays a configuration error. Manual release CI requires the repository variable. Android stores sessions only in memory. Process death requires sign-in. Offline logout clears the device session but remote revocation requires connectivity. The separate workout and diet stores still need per-account isolation.
