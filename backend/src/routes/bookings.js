const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');

const router = express.Router();

// POST /bookings
router.post('/', requireAuth, async (req, res) => {
  // No trustworthy slot capacity exists in the current schema.
  res.status(503).json({ error: 'New bookings are temporarily unavailable' });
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
