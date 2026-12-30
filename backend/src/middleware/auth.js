const jwt = require('jsonwebtoken');
const prisma = require('../lib/prisma');
async function requireAuth(req, res, next) {
  const header = req.headers.authorization;
  if (!header || !/^Bearer [^ ]{1,4096}$/.test(header)) return res.status(401).json({ error: 'Sign in required' });
  let payload;
  try {
    payload = jwt.verify(header.slice(7), process.env.JWT_SECRET, { algorithms: ['HS256'], issuer: 'gympr', audience: 'gympr-app' });
    if (typeof payload.sid !== 'string' || typeof payload.sub !== 'string') throw new Error();
  } catch { return res.status(401).json({ error: 'Session expired. Sign in again.' }); }
  const session = await prisma.authSession.findUnique({ where: { id: payload.sid }, include: { user: { select: { id: true, role: true } } } });
  if (!session || session.userId !== payload.sub || session.revokedAt || session.expiresAt <= new Date()) return res.status(401).json({ error: 'Session expired. Sign in again.' });
  req.user = { id: session.user.id, role: session.user.role };
  req.sessionId = session.id;
  next();
}
function requireRole(...roles) {
  return (req, res, next) => roles.includes(req.user?.role) ? next() : res.status(403).json({ error: 'Insufficient permissions' });
}
module.exports = { requireAuth, requireRole };
