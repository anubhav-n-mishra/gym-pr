const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');

const router = express.Router();

const { z } = require('zod');
const { requireRole } = require('../middleware/auth');

const slot = z.object({
  gymId: z.string().uuid(),
  sessionType: z.string().trim().min(1).max(80),
  dateTime: z.string().datetime({ offset: true }).transform(value => new Date(value)),
}).strict();

router.put('/capacity/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const input = z.object({ capacity: z.number().int().min(0).max(1000) }).strict().safeParse(req.body);
  if (!input.success) return res.status(400).json({ error: 'Invalid capacity' });
  const { capacity } = input.data;
  const result = await prisma.gym.updateMany({
    where: { id: req.params.gymId, ownerId: req.user.id },
    data: { bookingCapacity: capacity },
  });
  if (!result.count) return res.status(404).json({ error: 'Gym not found' });
  res.json({ capacity });
});

router.post('/', requireAuth, async (req, res) => {
  const input = slot.safeParse(req.body);
  if (!input.success) return res.status(400).json({ error: 'Invalid booking details' });
  const { gymId, dateTime, sessionType } = input.data;
  const memberId = req.user.id;
  if (!Number.isFinite(+dateTime) || +dateTime % 3600000 || +dateTime > Date.now() + 90 * 86400000) {
    return res.status(400).json({ error: 'Select a whole UTC hour within 90 days' });
  }
  const [status, body] = await prisma.$transaction(async tx => {
    // Lock the same gym row that capacity edits update. READ COMMITTED
    // gives the count a new snapshot after any earlier holder commits.
    const [gym] = await tx.$queryRaw`SELECT "bookingCapacity" FROM "Gym" WHERE id = ${gymId} FOR UPDATE`;
    if (!gym) return [404, { error: 'Gym not found' }];
    const now = new Date();
    if (dateTime <= now) return [400, { error: 'Choose a future slot' }];
    const where = { gymId, dateTime, status: 'confirmed' };
    const existing = await tx.booking.findFirst({ where: { ...where, memberId } });
    if (existing) return [200, existing];
    if (!gym.bookingCapacity) return [503, { error: 'Bookings are paused' }];
    const [membership] = await tx.$queryRaw`
      SELECT id FROM "Membership" WHERE "gymId" = ${gymId} AND "memberId" = ${memberId}
      AND status = 'active' AND "startDate" <= ${now}
      AND ("endDate" IS NULL OR "endDate" >= ${new Date(+dateTime + 3600000)}) FOR SHARE`;
    if (!membership) return [403, { error: 'Active membership covering the full hour required' }];
    if (await tx.booking.count({ where }) >= gym.bookingCapacity) {
      return [409, { error: 'Slot is full' }];
    }
    return [201, await tx.booking.create({ data: { gymId, memberId, dateTime, sessionType } })];
  }, { isolationLevel: 'ReadCommitted' });
  res.status(status).json(body);
});

// GET /bookings/me
router.get('/me', requireAuth, async (req, res) => {
  const bookings = await prisma.booking.findMany({
    where: { memberId: req.user.id },
    include: { gym: { select: { id: true, name: true } } },
    orderBy: { dateTime: 'asc' },
  });
  res.json(bookings);
});

// PATCH /bookings/:id/cancel
router.patch('/:id/cancel', requireAuth, async (req, res) => {
  // Scope the mutation itself so a foreign id behaves like a missing one.
  const booking = await prisma.booking.update({
    where: { id: req.params.id, memberId: req.user.id },
    data: { status: 'cancelled' },
  }).catch(error => {
    if (error.code === 'P2025') return null;
    throw error;
  });
  if (!booking) return res.status(404).json({ error: 'Booking not found' });
  res.json(booking);
});

module.exports = router;
