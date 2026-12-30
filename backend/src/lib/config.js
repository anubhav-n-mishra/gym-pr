function validateConfig() {
  if (!process.env.JWT_SECRET || Buffer.byteLength(process.env.JWT_SECRET) < 32 || /replace-with|change-me/i.test(process.env.JWT_SECRET)) {
    throw new Error('JWT_SECRET must be a random secret of at least 32 bytes');
  }
  if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL is required');
  if (process.env.DEMO_PAYMENTS === 'true') throw new Error('DEMO_PAYMENTS is no longer supported');
}
module.exports = { validateConfig };
