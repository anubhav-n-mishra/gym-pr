const prisma = require('./prisma');

// Returns the gym if `userId` owns it, otherwise null.
async function getOwnedGym(userId, gymId) {
  if (!gymId) return null;
  const gym = await prisma.gym.findUnique({ where: { id: gymId } });
  return gym && gym.ownerId === userId ? gym : null;
}

// Returns the member's membership at a gym only if it is usable right now
// (status active and not past its end date), otherwise null.
async function getActiveMembership(memberId, gymId) {
  if (!gymId) return null;
  const m = await prisma.membership.findUnique({
    where: { gymId_memberId: { gymId, memberId } },
  });
  if (!m || m.status !== 'active') return null;
  const now = new Date();
  if (m.startDate > now || (m.endDate && m.endDate <= now)) return null;
  return m;
}

module.exports = { getOwnedGym, getActiveMembership };
