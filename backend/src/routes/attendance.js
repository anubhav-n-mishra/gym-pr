const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');
const { getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// POST /attendance/check-in
// Body: { gymId } — the gymId is what the gym's QR code encodes; the member is
// taken from the JWT so a scanned QR can't be used to check someone else in.
// You must hold an active, unexpired membership at that gym.
router.post('/check-in', requireAuth, async (req, res) => {
  const { gymId } = req.body;
  if (!gymId) return res.status(400).json({ error: 'gymId is required' });

  const membership = await prisma.membership.findUnique({
    where: { gymId_memberId: { gymId, memberId: req.user.id } },
  });
  if (!membership) return res.status(403).json({ error: 'Join this gym before checking in' });
  if (membership.status !== 'active' || (membership.endDate && membership.endDate < new Date())) {
    return res.status(403).json({ error: 'Your membership has expired — pay your fee to check in' });
  }

  // One check-in per day: a second scan returns the existing one instead of
  // creating a duplicate (streaks and points are per day anyway).
  const startOfToday = new Date();
  startOfToday.setHours(0, 0, 0, 0);
  const existing = await prisma.attendance.findFirst({
    where: { gymId, memberId: req.user.id, scannedAt: { gte: startOfToday } },
  });
  if (existing) return res.json({ ...existing, alreadyCheckedIn: true });

  const record = await prisma.attendance.create({ data: { gymId, memberId: req.user.id } });
  res.status(201).json({ ...record, alreadyCheckedIn: false });
});

// GET /attendance/me?gymId=... — my recent check-ins
router.get('/me', requireAuth, async (req, res) => {
  const { gymId } = req.query;
  const records = await prisma.attendance.findMany({
    where: { memberId: req.user.id, ...(gymId ? { gymId: String(gymId) } : {}) },
    orderBy: { scannedAt: 'desc' },
    take: 120,
  });
  res.json(records);
});

// GET /attendance/gym/:gymId?from=&to= — owner view of check-ins
router.get('/gym/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gym = await getOwnedGym(req.user.id, req.params.gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });

  const { from, to } = req.query;
  const records = await prisma.attendance.findMany({
    where: {
      gymId: gym.id,
      ...(from || to
        ? {
            scannedAt: {
              ...(from ? { gte: new Date(from) } : {}),
              ...(to ? { lte: new Date(to) } : {}),
            },
          }
        : {}),
    },
    include: { member: { select: { id: true, name: true } } },
    orderBy: { scannedAt: 'desc' },
    take: 200,
  });
  res.json(records);
});

module.exports = router;
