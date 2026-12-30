const express = require('express');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');
const { z } = require('zod');
const { randomBytes, createHash } = require('node:crypto');
const text = (max = 120) => z.string().trim().min(1).max(max);
function validate(schema) {
  return (req, res, next) => {
    const parsed = schema.safeParse(req.body);
    if (!parsed.success) return res.status(400).json({ error: 'Check your details and password requirements' });
    req.body = parsed.data;
    next();
  };
}
const router = express.Router();
const email = z.string().trim().toLowerCase().email().max(254);
const password = z.string().min(12).refine(v => v.trim().length >= 12).refine(v => Buffer.byteLength(v) <= 72, 'Password exceeds 72 bytes');
const userSelect = { id: true, name: true, email: true, role: true };
const digest = token => createHash('sha256').update(token).digest('hex');
function credentials(session, user, refreshToken) {
  const token = jwt.sign({ sid: session.id }, process.env.JWT_SECRET, {
    algorithm: 'HS256', subject: user.id, issuer: 'gympr', audience: 'gympr-app', expiresIn: '30m',
  });
  return { token, user, refreshToken, expiresAt: new Date(jwt.decode(token).exp * 1000) };
}

async function issueSession(db, user) {
  const refreshToken = randomBytes(32).toString('hex');
  const session = await db.authSession.create({ data: {
    userId: user.id, refreshHash: digest(refreshToken), expiresAt: new Date(Date.now() + 7 * 86400000),
  } });
  return credentials(session, user, refreshToken);
}

router.post('/refresh', validate(z.object({ refreshToken: z.string().regex(/^[a-f0-9]{64}$/) }).strict()), async (req, res) => {
  const refreshHash = digest(req.body.refreshToken);
  const nextToken = randomBytes(32).toString('hex');
  const result = await prisma.$transaction(async tx => {
    const session = await tx.authSession.findUnique({
      where: { refreshHash }, include: { user: { select: userSelect } },
    });
    if (!session) return null;
    const changed = await tx.authSession.updateMany({
      where: { id: session.id, refreshHash, revokedAt: null, expiresAt: { gt: new Date() } },
      data: { refreshHash: digest(nextToken) },
    });
    return changed.count ? credentials(session, session.user, nextToken) : null;
  });
  if (!result) return res.status(401).json({ error: 'Sign in again' });
  res.json(result);
});

router.post('/register', validate(z.object({ name: text(), email, password, role: z.enum(['OWNER', 'MEMBER']), phone: text(30).nullish(), gymName: text().nullish(), gymAddress: text(300).nullish() }).strict()), async (req, res) => {
  const { name, email, password, role, phone, gymName, gymAddress } = req.body;
  const passwordHash = await bcrypt.hash(password, 12);
  const result = await prisma.$transaction(async tx => {
    const user = await tx.user.create({ data: { name, email, passwordHash, role, phone }, select: userSelect });
    const gym = role === 'OWNER' && gymName ? await tx.gym.create({ data: { ownerId: user.id, name: gymName, address: gymAddress } }) : null;
    return { ...await issueSession(tx, user), gym };
  });
  res.status(201).json(result);
});
// Precomputed bcrypt hash to avoid a cheap account-existence timing oracle.
const dummyHash = bcrypt.hashSync('not-a-real-account-password', 12);
router.post('/login', validate(z.object({ email, password: z.string().min(1).max(72).refine(v => Buffer.byteLength(v) <= 72) }).strict()), async (req, res) => {
  const user = await prisma.user.findUnique({ where: { email: req.body.email } });
  const valid = await bcrypt.compare(req.body.password, user?.passwordHash || dummyHash);
  if (!user || !valid) return res.status(401).json({ error: 'Invalid email or password' });
  const { id, name, email, role } = user;
  res.json(await issueSession(prisma, { id, name, email, role }));
});
router.get('/me', requireAuth, async (req, res) => res.json(await prisma.user.findUnique({ where: { id: req.user.id }, select: userSelect })));
router.post('/logout', requireAuth, async (req, res) => {
  await prisma.authSession.updateMany({ where: { id: req.sessionId, userId: req.user.id }, data: { revokedAt: new Date() } });
  res.status(204).end();
});
router.post('/logout-all', requireAuth, async (req, res) => {
  await prisma.authSession.updateMany({ where: { userId: req.user.id, revokedAt: null }, data: { revokedAt: new Date() } });
  res.status(204).end();
});
module.exports = router;
