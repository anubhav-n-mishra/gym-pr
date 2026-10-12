# Gym SaaS Backend

Node.js + Express + Prisma (PostgreSQL) API for the gym management / PR
leaderboard app. This is what both the iOS (SwiftUI) and Android
(Jetpack Compose) clients will talk to.

## Setup

1. Install dependencies:
   ```
   npm install
   ```

2. Set up Postgres and copy the env file:
   ```
   cp .env.example .env
   ```
   Fill in `DATABASE_URL` with your local/hosted Postgres connection
   string, and set `JWT_SECRET` to a long random string.

3. Run the migration to create tables from `prisma/schema.prisma`:
   ```
   npx prisma migrate dev --name init
   ```

4. Seed the fixed exercise catalog (Pushups, Pullups, Deadlift, Cindy, etc.):
   ```
   npm run seed
   ```

5. Start the server:
   ```
   npm run dev
   ```
   It listens on `http://localhost:4000` by default. Hit
   `GET /health` to confirm it's running.

## Routes overview

- `POST /auth/register`, `POST /auth/login`
- `GET /gyms`, `GET /gyms?lat=&lng=&radiusKm=` (nearby), `POST /gyms`
- `POST /members/enroll`, `GET /members/gym/:gymId`, `GET /members/me/memberships`
- `GET /exercises`
- `POST /pr-records`, `GET /pr-records/leaderboard?exerciseId=&gymId=`, `GET /pr-records/member/:memberId`
- `POST /attendance/check-in`, `GET /attendance/gym/:gymId`
- `POST /bookings`, `GET /bookings/me`, `PATCH /bookings/:id/cancel`
- `POST /payments/initiate`, `POST /payments/:id/confirm`, `GET /payments/me`

All routes except register/login/health/exercises/gyms(GET) expect
`Authorization: Bearer <token>` from the login/register response.

## Not yet wired up (intentionally left for you to add)

- **Video upload**: `pr-records` expects a `videoUrl` already pointing
  at object storage. Add an S3/R2 presigned-URL endpoint so the mobile
  app can upload the video directly, then call `POST /pr-records`
  with the resulting URL.
- **Payment gateway**: `/payments/initiate` just records a pending
  row. Wire it to Razorpay/Stripe's order-creation API, and point
  their webhook at `/payments/:id/confirm`.
- **Push notifications**: no FCM integration yet — add it when you
  want PR-achievement or booking-reminder notifications.

---

## Updates in this version

New tables: `MembershipPlan`, `JoinRequest`. Run a migration after copying the files:

```
npm install                       # adds express-async-errors
npx prisma migrate dev --name gym_hub
```
(If you use Supabase and the migration can't connect through the pooler, run it with the direct
connection string, or use `npx prisma db push` once.)

Then load demo data and start:

```
npm run seed:demo      # gyms, plans, members, PRs, attendance (safe to re-run)
npm run dev
```

Demo accounts (all `@gympr.app`): `demo@` / `demo1234` (member), `owner@` / `owner1234` (owner of Iron
District), `maya@` / `owner1234` (owner of two more gyms), `newbie@` / `demo1234` (pending request).

Set `DEMO_PAYMENTS=true` in `.env` to make fee payments succeed instantly (no gateway). Leave it unset
in production — payments then stay `pending` until a real gateway confirms them.

### New / changed endpoints

| Endpoint | Who | Notes |
|---|---|---|
| `GET /auth/me` | logged in | name, email, role of the token's user |
| `GET /gyms?search=` | anyone | search by name/address; each gym has `memberCount` and `topPr` |
| `GET /gyms/mine` | owner | gyms the owner owns |
| `GET /gyms/:id` | anyone | includes `plans` |
| `GET /plans/gym/:gymId`, `POST /plans` | anyone / owner | fee plans |
| `POST /join-requests` | member | `{ gymId, planId? }` — request to join |
| `GET /join-requests/me` | member | my requests |
| `GET /join-requests/gym/:gymId` | owner | pending requests |
| `PATCH /join-requests/:id/approve` / `reject` | owner | approve creates the membership |
| `GET /progress/me` | member | points, league, streak, achievements |
| `GET /attendance/me`, `GET /attendance/gym/:gymId` | member / owner | |
| `GET /payments/gym/:gymId` | owner | fee payments |

Behaviour changes worth knowing:
- **Check-in** needs an active, unexpired membership; one check-in per day.
- **Recording a PR** needs an active membership at that gym and must beat your current best on that exercise.
- **Payments**: the amount is taken from the member's membership on the server (not from the request), paying
  extends the membership by one plan period, and `/payments/:id/confirm` is owner-only.
- `/members/gym/:gymId` and `/attendance/gym/:gymId` are owner-only for their own gym.
- Errors thrown in async routes no longer crash the server (`express-async-errors`).

### Points and leagues

50 per PR + 10 per gym day + 100 per achievement. Tiers: Bronze 0, Silver 300, Gold 800, Platinum 1800,
Diamond 3500. Logic lives in `src/lib/progress.js` (plain functions, tested):

```
npm test
```
The exercise-badge numbers (100 pushups, 1000 kg) are measured from your logged PRs, since normal workouts
live in the on-phone log. Rank achievements need other people competing (3+ for the podium, 2+ for champion).
