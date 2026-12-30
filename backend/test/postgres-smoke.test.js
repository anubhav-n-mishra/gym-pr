// Deliberately limited test fixture: real PostgreSQL, no production DB or provider.
const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const http = require('node:http');

test('canonical PostgreSQL constraints, rollback and HTTP health', async () => {
  const url = new URL(process.env.DATABASE_URL || 'postgresql://invalid');
  assert.equal(process.env.NODE_ENV, 'test', 'Only run against a test environment');
  assert.ok(['127.0.0.1', 'localhost'].includes(url.hostname), 'Must use a local disposable database');
  assert.equal(url.pathname, '/gympr_ci', 'Must use the named CI-only database');
  const prisma = require('../src/lib/prisma');
  const id = randomUUID();
  const email = `ci-${id}@example.invalid`;
  let server;
  try {
    const owner = await prisma.user.create({ data: { name: 'CI owner', email, passwordHash: 'fixture-not-a-password', role: 'OWNER' } });
    await assert.rejects(prisma.user.create({ data: { name: 'Duplicate', email, passwordHash: 'fixture', role: 'OWNER' } }), { code: 'P2002' });
    await assert.rejects(prisma.$transaction(async tx => {
      await tx.gym.create({ data: { name: `rollback-${id}`, ownerId: owner.id } });
      throw new Error('test rollback');
    }), /test rollback/);
    assert.equal(await prisma.gym.count({ where: { name: `rollback-${id}` } }), 0);
    await assert.rejects(prisma.gym.create({ data: { name: 'invalid owner', ownerId: randomUUID() } }), { code: 'P2003' });
    server = await new Promise(resolve => {
      const instance = http.createServer(require('../src/app')).listen(0, '127.0.0.1', () => resolve(instance));
    });
    const response = await fetch(`http://127.0.0.1:${server.address().port}/health`);
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { status: 'ok' });
  } finally {
    if (server) await new Promise(resolve => server.close(resolve));
    try {
      await prisma.user.deleteMany({ where: { email } });
    } finally {
      await prisma.$disconnect();
    }
  }
});
