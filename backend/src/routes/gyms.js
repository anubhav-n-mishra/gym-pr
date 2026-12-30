const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');

const router = express.Router();

// Public gym listings expose counts only. Individual results belong on
// the authenticated leaderboard, including when a gym has just one member.
async function decorate(gyms) {
  if (!gyms.length) return [];
  const counts = await prisma.membership.groupBy({
    by: ['gymId'],
    where: { gymId: { in: gyms.map(g => g.id) }, status: 'active' },
    _count: { _all: true },
  });
  const countBy = new Map(counts.map(c => [c.gymId, c._count._all]));
  return gyms.map(g => ({ ...g, memberCount: countBy.get(g.id) || 0, topPr: null }));
}

// POST /gyms — owner creates an additional gym under their account
router.post('/', requireAuth, requireRole('OWNER'), async (req, res) => {
  const { name, address, lat, lng } = req.body;
  if (!name) return res.status(400).json({ error: 'name is required' });
  const gym = await prisma.gym.create({
    data: { name, address, lat, lng, ownerId: req.user.id },
  });
  res.status(201).json(gym);
});

// GET /gyms/mine — gyms owned by the logged-in owner (must come before /:id)
router.get('/mine', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gyms = await prisma.gym.findMany({ where: { ownerId: req.user.id }, orderBy: { createdAt: 'asc' } });
  res.json(await decorate(gyms));
});

// GET /gyms/:id — one gym with its fee plans
router.get('/:id', async (req, res) => {
  const gym = await prisma.gym.findUnique({
    where: { id: req.params.id },
    include: { plans: { orderBy: { price: 'asc' } } },
  });
  if (!gym) return res.status(404).json({ error: 'Gym not found' });
  const [decorated] = await decorate([gym]);
  res.json(decorated);
});

// GET /gyms?search=iron          — find by name or address
// GET /gyms?lat=..&lng=..&radiusKm=10 — nearby (Haversine; move to PostGIS if this grows)
router.get('/', async (req, res) => {
  const { lat, lng, radiusKm, search } = req.query;

  const where = search
    ? {
        OR: [
          { name: { contains: String(search), mode: 'insensitive' } },
          { address: { contains: String(search), mode: 'insensitive' } },
        ],
      }
    : {};

  let gyms = await prisma.gym.findMany({ where, orderBy: { name: 'asc' }, take: 100 });

  if (lat && lng) {
    const radius = radiusKm ? parseFloat(radiusKm) : 15;
    const toRad = (deg) => (deg * Math.PI) / 180;
    const haversineKm = (lat1, lon1, lat2, lon2) => {
      const R = 6371;
      const dLat = toRad(lat2 - lat1);
      const dLon = toRad(lon2 - lon1);
      const a =
        Math.sin(dLat / 2) ** 2 +
        Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
      return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    };

    gyms = gyms
      .filter((g) => g.lat != null && g.lng != null)
      .map((g) => ({ ...g, distanceKm: haversineKm(parseFloat(lat), parseFloat(lng), g.lat, g.lng) }))
      .filter((g) => g.distanceKm <= radius)
      .sort((a, b) => a.distanceKm - b.distanceKm);
  }

  res.json(await decorate(gyms));
});

module.exports = router;
