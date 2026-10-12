const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');

const router = express.Router();

// POST /bookings
router.post('/', requireAuth, async (req, res) => {
  const { gymId, sessionType, dateTime } = req.body;
  const booking = await prisma.booking.create({
    data: { gymId, memberId: req.user.id, sessionType, dateTime },
  });
  res.status(201).json(booking);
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
  const booking = await prisma.booking.update({
    where: { id: req.params.id },
    data: { status: 'cancelled' },
  });
  res.json(booking);
});

module.exports = router;
