// Run with: npm test   (uses Node's built-in test runner, no extra packages)
const test = require('node:test');
const assert = require('node:assert');
const {
  computeLeague, computeStreaks, countImprovements, computeGymRanks, computeProgress, dateKey,
} = require('../src/lib/progress');

const ex = (name, unit = 'REPS') => ({ name, unit });
const rec = (o) => ({ exerciseId: 'e1', gymId: 'g1', memberId: 'u1', value: 10, recordedAt: '2026-01-01', exercise: ex('Pullups'), ...o });
const daysAgo = (n, now) => { const d = new Date(now); d.setDate(d.getDate() - n); d.setHours(9, 0, 0, 0); return dateKey(d); };

test('league tiers and progress to next tier', () => {
  assert.strictEqual(computeLeague(0).name, 'Bronze');
  assert.strictEqual(computeLeague(299).name, 'Bronze');
  assert.strictEqual(computeLeague(300).name, 'Silver');
  const l = computeLeague(550); // halfway Silver(300) -> Gold(800)
  assert.strictEqual(l.name, 'Silver');
  assert.strictEqual(l.next.name, 'Gold');
  assert.strictEqual(l.pointsToNext, 250);
  assert.ok(Math.abs(l.progress - 0.5) < 1e-9);
  const top = computeLeague(99999);
  assert.strictEqual(top.name, 'Diamond');
  assert.strictEqual(top.next, null);
  assert.strictEqual(top.progress, 1);
});

test('streaks: current counts back from today or yesterday, longest is best run', () => {
  const now = new Date('2026-03-10T10:00:00');
  const keys = [0, 1, 2, 3, 10, 11, 12, 13, 14].map((n) => daysAgo(n, now));
  const s = computeStreaks(keys, now);
  assert.strictEqual(s.current, 4);
  assert.strictEqual(s.longest, 5);

  // not at the gym today but yesterday -> streak still alive
  const s2 = computeStreaks([1, 2, 3].map((n) => daysAgo(n, now)), now);
  assert.strictEqual(s2.current, 3);

  // missed a full day -> current resets
  const s3 = computeStreaks([2, 3].map((n) => daysAgo(n, now)), now);
  assert.strictEqual(s3.current, 0);
  assert.strictEqual(s3.longest, 2);

  assert.deepStrictEqual(computeStreaks([], now), { current: 0, longest: 0 });
});

test('improvements only count when you beat your own earlier best', () => {
  const records = [
    rec({ value: 10, recordedAt: '2026-01-01' }),
    rec({ value: 12, recordedAt: '2026-01-05' }),
    rec({ value: 11, recordedAt: '2026-01-09' }), // not an improvement
    rec({ value: 15, recordedAt: '2026-01-12' }),
    rec({ exerciseId: 'e2', value: 50, recordedAt: '2026-01-02' }),
  ];
  assert.strictEqual(countImprovements(records), 2);
});

test('gym ranks need enough competitors, and compare across gyms', () => {
  // alone in gym -> no rank achievements
  let r = computeGymRanks({ userId: 'u1', records: [rec({ value: 30 })] });
  assert.strictEqual(r.top3, false);
  assert.strictEqual(r.champion, false);

  // 3 competitors in g1, user is best; other gym g2 best is lower -> beats other gym
  const records = [
    rec({ memberId: 'u1', value: 30 }),
    rec({ memberId: 'u2', value: 25 }),
    rec({ memberId: 'u3', value: 20 }),
    rec({ memberId: 'u9', gymId: 'g2', value: 22 }),
  ];
  r = computeGymRanks({ userId: 'u1', records });
  assert.strictEqual(r.top3, true);
  assert.strictEqual(r.champion, true);
  assert.strictEqual(r.beatsOtherGym, true);
  assert.strictEqual(r.bestRank, 1);

  // user is 3rd of 3 -> podium but not champion, and loses to the other gym
  const records2 = [
    rec({ memberId: 'u1', value: 20 }),
    rec({ memberId: 'u2', value: 25 }),
    rec({ memberId: 'u3', value: 30 }),
    rec({ memberId: 'u9', gymId: 'g2', value: 22 }),
  ];
  r = computeGymRanks({ userId: 'u1', records: records2 });
  assert.strictEqual(r.top3, true);
  assert.strictEqual(r.champion, false);
  assert.strictEqual(r.beatsOtherGym, false);
  assert.strictEqual(r.bestRank, 3);
});

test('computeProgress: points, unlocks and badge measurements', () => {
  const now = new Date('2026-03-10T10:00:00');
  const prRecords = [
    rec({ exercise: ex('Pushups (1 min)'), exerciseId: 'p', value: 40, recordedAt: '2026-01-01' }),
    rec({ exercise: ex('Pushups (1 min)'), exerciseId: 'p', value: 45, recordedAt: '2026-01-10' }),
    rec({ exercise: ex('Pushups (1 min)'), exerciseId: 'p', value: 50, recordedAt: '2026-01-20' }),
    rec({ exercise: ex('Deadlift', 'WEIGHT_KG'), exerciseId: 'd', value: 110, recordedAt: '2026-01-03' }),
    rec({ exercise: ex('Pullups'), exerciseId: 'u', value: 16, recordedAt: '2026-01-04' }),
  ];
  const attendanceDates = [0, 1, 2, 3, 4, 5, 6].map((n) => daysAgo(n, now));
  const p = computeProgress({ prRecords, attendanceDates, now });
  const by = Object.fromEntries(p.achievements.map((a) => [a.id, a]));

  assert.strictEqual(by.first_pr.unlocked, true);
  assert.strictEqual(by.pr_10.unlocked, false);
  assert.strictEqual(by.beat_yourself.unlocked, true);
  assert.strictEqual(by.streak_7.unlocked, true);
  assert.strictEqual(by.streak_30.unlocked, false);
  assert.strictEqual(by.pushups_100.unlocked, true); // 40+45+50 = 135
  assert.strictEqual(by.deadlift_100.unlocked, true);
  assert.strictEqual(by.pullups_15.unlocked, true);
  assert.strictEqual(by.lifted_1000.current, 110);
  assert.strictEqual(by.gym_top3.unlocked, false);

  const unlocked = p.achievements.filter((a) => a.unlocked).length;
  assert.strictEqual(p.unlockedCount, unlocked);
  assert.strictEqual(p.points, 5 * 50 + 7 * 10 + unlocked * 100);
  assert.strictEqual(p.league.key, computeLeague(p.points).key);
  assert.strictEqual(p.stats.prCount, 5);
  assert.strictEqual(p.stats.gymDays, 7);
});
