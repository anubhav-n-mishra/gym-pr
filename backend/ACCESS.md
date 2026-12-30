# Member privacy and access

| Resource | Access |
| --- | --- |
| Public gym details and search | Gym information and member count. No individual performance highlights. |
| Global ranking | Signed-in accounts. Highest score per athlete, up to 50 entries. |
| Gym ranking | The gym owner and active members within their membership dates. |
| Record history | Only the signed-in account's own records. No proof locations. |
| Join queue and roster | Owner of that gym. Member summaries contain ID and name. |
| Booking list and cancellation | Booking holder only. A missing or unrelated booking returns 404. Creation returns 503 pending capacity controls. |

Ranking labels are positions, not persistent identities. The caller can identify their own entry. Other entries carry rank placeholders for Android compatibility. The video URL field stays empty. Small groups and unusual scores may still allow inference. Scores have no verification or consent guarantee in this schema.

## Integration check

Use a disposable local PostgreSQL database with a name ending in `_test`. Set DATABASE_URL for that database only. From backend, run `npm ci`, `npm run prisma:generate`, provision the canonical schema, then run `npm test` and `node --test test/privacy.postgres.test.js`. The integration test starts Express on loopback, creates isolated accounts and records, and cleans up its fixtures.
