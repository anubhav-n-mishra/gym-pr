const express = require('express');
const prisma = require('../lib/prisma');

const router = express.Router();

// GET /exercises — the fixed catalog members record PRs against
router.get('/', async (req, res) => {
  const exercises = await prisma.exercise.findMany({ orderBy: { name: 'asc' } });
  res.json(exercises);
});

module.exports = router;
