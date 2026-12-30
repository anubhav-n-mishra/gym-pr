BEGIN;
ALTER TABLE "Gym" ADD COLUMN "bookingCapacity" INTEGER NOT NULL DEFAULT 0
  CHECK ("bookingCapacity" BETWEEN 0 AND 1000);
CREATE INDEX "Booking_gymId_dateTime_status_idx" ON "Booking"("gymId","dateTime","status");
CREATE INDEX "Booking_memberId_dateTime_idx" ON "Booking"("memberId","dateTime");
-- Fail atomically if historical confirmed duplicates need operator review.
CREATE UNIQUE INDEX "Booking_active_member_slot_key"
  ON "Booking"("gymId","memberId","dateTime") WHERE status = 'confirmed';

CREATE TABLE "AuthSession" (
  id TEXT PRIMARY KEY,
  "userId" TEXT NOT NULL REFERENCES "User"(id) ON DELETE CASCADE ON UPDATE CASCADE,
  "refreshHash" TEXT NOT NULL UNIQUE,
  "expiresAt" TIMESTAMP(3) NOT NULL,
  "revokedAt" TIMESTAMP(3)
);
CREATE INDEX "AuthSession_userId_expiresAt_idx" ON "AuthSession"("userId","expiresAt");
-- The unique email constraint rejects any normalization collision.
UPDATE "User" SET email = lower(trim(email)) WHERE email <> lower(trim(email));
COMMIT;
