const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');
const { computeProgress, computeGymRanks, dateKey } = require('../lib/progress');

const router = express.Router();

// GET /progress/me — points, league, streak and achievements for the logged-in member.
// Everything is computed from existing PR + attendance rows, so there is no
// separate points table to keep in sync.
router.get('/me', requireAuth, async (req, res) => {
  const userId = req.user.id;

  const [prRecords, attendance] = await Promise.all([
    prisma.prRecord.findMany({
      where: { memberId: userId },
      include: { exercise: { select: { id: true, name: true, unit: true } } },
      orderBy: { recordedAt: 'asc' },
    }),
    prisma.attendance.findMany({ where: { memberId: userId }, select: { scannedAt: true } }),
  ]);

  // Rank checks need everyone's records for the exercises this member has done.
  const exerciseIds = [...new Set(prRecords.map((r) => r.exerciseId))];
  const allRecords = exerciseIds.length
    ? await prisma.prRecord.findMany({
        where: { exerciseId: { in: exerciseIds }, gymId: { not: null } }, // gym ranks only use gym records
        select: { memberId: true, gymId: true, exerciseId: true, value: true },
      })
    : [];

  const ranks = computeGymRanks({ userId, records: allRecords });
  const progress = computeProgress({
    prRecords,
    attendanceDates: attendance.map((a) => dateKey(a.scannedAt)),
    ranks,
  });
  res.json(progress);
});

module.exports = router;
