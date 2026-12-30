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


// Group in Postgres before limiting. Rank labels preserve the Android DTO
// without disclosing another athlete's identity, gym or proof location.
router.get('/leaderboard', requireAuth, async (req, res) => {
  const { exerciseId, gymId, limit = '50' } = req.query;
  const validId = value => typeof value === 'string' && /^[a-zA-Z0-9_-]{1,100}$/.test(value);
  if (!validId(exerciseId) || (gymId !== undefined && !validId(gymId)) ||
      typeof limit !== 'string' || !/^(?:[1-9]|[1-4][0-9]|50)$/.test(limit)) {
    return res.status(400).json({ error: 'Provide a valid exercise, optional gym and limit from 1 to 50' });
  }
  if (gymId && !(await getOwnedGym(req.user.id, gymId)) &&
      !(await getActiveMembership(req.user.id, gymId))) {
    return res.status(403).json({ error: 'Active membership or gym ownership required' });
  }

  const best = await prisma.prRecord.groupBy({
    by: ['memberId'],
    where: { exerciseId, ...(gymId ? { gymId } : {}) },
    _max: { value: true },
    orderBy: [{ _max: { value: 'desc' } }, { memberId: 'asc' }],
    take: Number(limit),
  });
  res.json(best.map((row, index) => {
    const label = 'Athlete ' + (index + 1);
    const id = 'rank-' + (index + 1);
    const memberId = row.memberId === req.user.id ? req.user.id : id;
    return { id, memberId, value: row._max.value, videoUrl: '', member: { id: memberId, name: label }, gym: null };
  }));
});

router.get('/member/:memberId', requireAuth, async (req, res) => {
  if (req.params.memberId !== req.user.id) {
    return res.status(403).json({ error: 'Record history is private' });
  }
  const records = await prisma.prRecord.findMany({
    where: { memberId: req.user.id },
    select: {
      id: true, exerciseId: true, gymId: true, value: true, recordedAt: true,
      exercise: true, gym: { select: { id: true, name: true } },
    },
    orderBy: { recordedAt: 'desc' },
  });
  res.json(records);
});

module.exports = router;
