const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');
const { getActiveMembership, getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// POST /pr-records
// Anyone can record a PR. A PR has to beat your current best on that exercise.
//  - Leave gymId out: it counts on the all-gyms leaderboard, your points and achievements.
//  - Send gymId: it also counts on that gym's leaderboard. You must be an active member
//    of the gym (or its owner) to attach a PR to it.
// (Ordinary sessions that aren't records belong in the on-phone workout log.)
// videoUrl is expected to already point at your object storage (S3/R2) —
// the client uploads the video via a presigned URL, then sends the URL here.
router.post('/', requireAuth, async (req, res) => {
  const { exerciseId, gymId, videoUrl } = req.body;
  const value = Number(req.body.value);

  if (!exerciseId || !(value > 0) || !videoUrl) {
    return res.status(400).json({ error: 'exerciseId, a positive value and videoUrl are required' });
  }

  if (gymId) {
    const allowed = (await getActiveMembership(req.user.id, gymId)) || (await getOwnedGym(req.user.id, gymId));
    if (!allowed) {
      return res.status(403).json({
        error: 'You can only attach a PR to a gym you belong to — leave the gym out to record it on your own',
      });
    }
  }

  const exercise = await prisma.exercise.findUnique({ where: { id: exerciseId } });
  if (!exercise) return res.status(400).json({ error: 'Unknown exercise' });

  const best = await prisma.prRecord.aggregate({
    where: { memberId: req.user.id, exerciseId },
    _max: { value: true },
  });
  const previousBest = best._max.value;
  if (previousBest !== null && value <= previousBest) {
    return res.status(400).json({
      error: `That doesn't beat your current best of ${previousBest} on ${exercise.name}`,
    });
  }

  const record = await prisma.prRecord.create({
    data: { memberId: req.user.id, exerciseId, gymId: gymId || null, value, videoUrl },
  });

  res.status(201).json({ ...record, previousBest });
});

// GET /pr-records/leaderboard?exerciseId=..&gymId=..(optional)&limit=20
// Omit gymId for the cross-gym global leaderboard on that exercise.
router.get('/leaderboard', async (req, res) => {
  const { exerciseId, gymId, limit } = req.query;

  if (!exerciseId) {
    return res.status(400).json({ error: 'exerciseId is required' });
  }

  // Only each member's personal best counts on the board — otherwise
  // one person spamming attempts would crowd out everyone else.
  const allRecords = await prisma.prRecord.findMany({
    where: { exerciseId, ...(gymId ? { gymId } : {}) },
    include: {
      member: { select: { id: true, name: true, profilePhotoUrl: true } },
      gym: { select: { id: true, name: true } },
    },
    orderBy: { value: 'desc' },
  });

  // Keep each member's highest result (doesn't rely on the database's ordering).
  const bestPerMember = new Map();
  for (const rec of allRecords) {
    const current = bestPerMember.get(rec.memberId);
    if (!current || rec.value > current.value) bestPerMember.set(rec.memberId, rec);
  }

  const leaderboard = Array.from(bestPerMember.values())
    .sort((a, b) => b.value - a.value)
    .slice(0, limit ? parseInt(limit, 10) : 50);

  res.json(leaderboard);
});

// GET /pr-records/member/:memberId — a member's full PR history
router.get('/member/:memberId', requireAuth, async (req, res) => {
  const records = await prisma.prRecord.findMany({
    where: { memberId: req.params.memberId },
    include: { exercise: true, gym: { select: { id: true, name: true } } },
    orderBy: { recordedAt: 'desc' },
  });
  res.json(records);
});

module.exports = router;
