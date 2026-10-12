// Everything in this file is a plain function over plain data (no database,
// no Express), so it can be unit-tested on its own — see test/progress.test.js.
// The route in src/routes/progress.js fetches the rows and calls these.

// ---- Leagues ---------------------------------------------------------------
// Tiers by points. Weekly cohort leagues can be added later without touching
// this: cohorts would sit on top of the same points number.
const LEAGUES = [
  { key: 'BRONZE', name: 'Bronze', min: 0 },
  { key: 'SILVER', name: 'Silver', min: 300 },
  { key: 'GOLD', name: 'Gold', min: 800 },
  { key: 'PLATINUM', name: 'Platinum', min: 1800 },
  { key: 'DIAMOND', name: 'Diamond', min: 3500 },
];

const POINTS_PER_PR = 50;
const POINTS_PER_GYM_DAY = 10;
const POINTS_PER_ACHIEVEMENT = 100;

function computeLeague(points) {
  let idx = 0;
  for (let i = 0; i < LEAGUES.length; i++) {
    if (points >= LEAGUES[i].min) idx = i;
  }
  const current = LEAGUES[idx];
  const next = LEAGUES[idx + 1] || null;
  const progress = next ? (points - current.min) / (next.min - current.min) : 1;
  return {
    key: current.key,
    name: current.name,
    min: current.min,
    next: next ? { key: next.key, name: next.name, min: next.min } : null,
    progress: Math.min(1, Math.max(0, progress)),
    pointsToNext: next ? next.min - points : 0,
    ladder: LEAGUES.map((l) => ({ key: l.key, name: l.name, min: l.min })),
  };
}

// ---- Dates & streaks -------------------------------------------------------
function dateKey(d) {
  const x = new Date(d);
  const m = String(x.getMonth() + 1).padStart(2, '0');
  const day = String(x.getDate()).padStart(2, '0');
  return `${x.getFullYear()}-${m}-${day}`;
}

function dayNumber(key) {
  const [y, m, d] = key.split('-').map(Number);
  return Math.round(Date.UTC(y, m - 1, d) / 86400000);
}

// longest = best run of consecutive gym days ever.
// current = run that ends today (or yesterday, so a streak isn't "broken"
// until a full day is missed).
function computeStreaks(dateKeys, now = new Date()) {
  const days = [...new Set(dateKeys)].sort();
  let longest = 0;
  let run = 0;
  let prev = null;
  for (const k of days) {
    if (prev !== null && dayNumber(k) - dayNumber(prev) === 1) run += 1;
    else run = 1;
    if (run > longest) longest = run;
    prev = k;
  }

  const have = new Set(days);
  const cursor = new Date(now);
  cursor.setHours(12, 0, 0, 0);
  if (!have.has(dateKey(cursor))) cursor.setDate(cursor.getDate() - 1);
  let current = 0;
  while (have.has(dateKey(cursor))) {
    current += 1;
    cursor.setDate(cursor.getDate() - 1);
  }
  return { current, longest };
}

// ---- PR helpers ------------------------------------------------------------
// Counts how many times a member beat their own earlier best.
function countImprovements(prRecords) {
  const byExercise = new Map();
  for (const r of prRecords) {
    if (!byExercise.has(r.exerciseId)) byExercise.set(r.exerciseId, []);
    byExercise.get(r.exerciseId).push(r);
  }
  let improvements = 0;
  for (const list of byExercise.values()) {
    list.sort((a, b) => new Date(a.recordedAt) - new Date(b.recordedAt));
    let best = null;
    for (const r of list) {
      if (best !== null && r.value > best) improvements += 1;
      if (best === null || r.value > best) best = r.value;
    }
  }
  return improvements;
}

const nameHas = (r, word) => (r.exercise?.name || '').toLowerCase().includes(word);

// ---- Gym ranks -------------------------------------------------------------
// records: every PR row (memberId, gymId, exerciseId, value) for the exercises
// this user has records in, across ALL gyms.
// A rank only counts when enough people compete, so you can't unlock "Top 3"
// by being the only member with a record.
function computeGymRanks({ userId, records }) {
  const result = { top3: false, champion: false, beatsOtherGym: false, bestRank: null };

  const exerciseIds = [...new Set(records.filter((r) => r.memberId === userId).map((r) => r.exerciseId))];

  for (const exerciseId of exerciseIds) {
    const forExercise = records.filter((r) => r.exerciseId === exerciseId);

    // best value per gym, per member
    const gymMembers = new Map(); // gymId -> Map(memberId -> best)
    for (const r of forExercise) {
      if (!gymMembers.has(r.gymId)) gymMembers.set(r.gymId, new Map());
      const m = gymMembers.get(r.gymId);
      if (!m.has(r.memberId) || r.value > m.get(r.memberId)) m.set(r.memberId, r.value);
    }

    const gymBest = new Map(); // gymId -> best value in that gym
    for (const [gymId, m] of gymMembers) gymBest.set(gymId, Math.max(...m.values()));

    for (const [gymId, m] of gymMembers) {
      if (!m.has(userId)) continue;
      const mine = m.get(userId);
      const competitors = m.size;
      const rank = 1 + [...m.values()].filter((v) => v > mine).length;

      if (competitors >= 3 && rank <= 3) result.top3 = true;
      if (competitors >= 2 && rank === 1) result.champion = true;
      if (competitors >= 2 && (result.bestRank === null || rank < result.bestRank)) result.bestRank = rank;

      for (const [otherGymId, otherBest] of gymBest) {
        if (otherGymId !== gymId && mine > otherBest) result.beatsOtherGym = true;
      }
    }
  }
  return result;
}

// ---- Achievements ----------------------------------------------------------
// `icon` is just a key; the Android app maps it to an icon.
const ACHIEVEMENTS = [
  // PR milestones
  { id: 'first_pr', category: 'PR', icon: 'flag', title: 'First PR', description: 'Log your first personal record', target: 1, current: (c) => c.prCount },
  { id: 'pr_10', category: 'PR', icon: 'trophy', title: 'Ten Down', description: 'Log 10 personal records', target: 10, current: (c) => c.prCount },
  { id: 'pr_25', category: 'PR', icon: 'medal', title: 'Record Machine', description: 'Log 25 personal records', target: 25, current: (c) => c.prCount },
  { id: 'beat_yourself', category: 'PR', icon: 'trending', title: 'Beat Yourself', description: 'Beat your own record on any exercise', target: 1, current: (c) => c.improvements },

  // Streaks
  { id: 'streak_7', category: 'STREAK', icon: 'fire', title: 'One Week Strong', description: 'Hit the gym 7 days in a row', target: 7, current: (c) => c.streak.longest },
  { id: 'streak_30', category: 'STREAK', icon: 'fire', title: 'Monthly Grind', description: 'Hit the gym 30 days in a row', target: 30, current: (c) => c.streak.longest },
  { id: 'streak_100', category: 'STREAK', icon: 'fire', title: 'Centurion', description: 'Hit the gym 100 days in a row', target: 100, current: (c) => c.streak.longest },

  // Exercise badges (measured from your logged PRs)
  { id: 'pushups_100', category: 'BADGE', icon: 'pushup', title: 'Pushup Century', description: 'Log 100 pushup reps across your PRs', target: 100, current: (c) => c.pushupReps },
  { id: 'lifted_1000', category: 'BADGE', icon: 'barbell', title: '1000 kg Club', description: 'Log 1000 kg in total across your weight PRs', target: 1000, current: (c) => c.totalKg },
  { id: 'deadlift_100', category: 'BADGE', icon: 'barbell', title: 'Triple Digits', description: 'Deadlift 100 kg', target: 100, current: (c) => c.bestDeadlift },
  { id: 'pullups_15', category: 'BADGE', icon: 'pullup', title: 'Pullup Pro', description: 'Hit 15 pullups in a single set', target: 15, current: (c) => c.bestPullups },

  // Gym rank
  { id: 'gym_top3', category: 'RANK', icon: 'podium', title: 'Podium', description: 'Reach the top 3 in your gym on any exercise (needs 3+ competitors)', target: 1, current: (c) => (c.ranks.top3 ? 1 : 0) },
  { id: 'gym_champion', category: 'RANK', icon: 'crown', title: 'Gym Champion', description: 'Hold #1 in your gym on any exercise', target: 1, current: (c) => (c.ranks.champion ? 1 : 0) },
  { id: 'beat_other_gym', category: 'RANK', icon: 'versus', title: 'Gym vs Gym', description: 'Beat the top PR of another gym on any exercise', target: 1, current: (c) => (c.ranks.beatsOtherGym ? 1 : 0) },
];

function computeProgress({ prRecords, attendanceDates, ranks, now = new Date() }) {
  const streak = computeStreaks(attendanceDates, now);
  const attendanceDays = new Set(attendanceDates).size;

  const ctx = {
    prCount: prRecords.length,
    improvements: countImprovements(prRecords),
    streak,
    pushupReps: prRecords.filter((r) => nameHas(r, 'push')).reduce((s, r) => s + r.value, 0),
    totalKg: prRecords.filter((r) => r.exercise?.unit === 'WEIGHT_KG').reduce((s, r) => s + r.value, 0),
    bestDeadlift: Math.max(0, ...prRecords.filter((r) => nameHas(r, 'deadlift')).map((r) => r.value)),
    bestPullups: Math.max(0, ...prRecords.filter((r) => nameHas(r, 'pull')).map((r) => r.value)),
    ranks: ranks || { top3: false, champion: false, beatsOtherGym: false, bestRank: null },
  };

  const achievements = ACHIEVEMENTS.map((a) => {
    const current = a.current(ctx);
    return {
      id: a.id,
      category: a.category,
      icon: a.icon,
      title: a.title,
      description: a.description,
      target: a.target,
      current: Math.min(current, a.target),
      unlocked: current >= a.target,
    };
  });

  const unlockedCount = achievements.filter((a) => a.unlocked).length;
  const points =
    ctx.prCount * POINTS_PER_PR + attendanceDays * POINTS_PER_GYM_DAY + unlockedCount * POINTS_PER_ACHIEVEMENT;

  return {
    points,
    league: computeLeague(points),
    streak,
    stats: { prCount: ctx.prCount, gymDays: attendanceDays, bestRank: ctx.ranks.bestRank },
    achievements,
    unlockedCount,
    totalAchievements: achievements.length,
  };
}

module.exports = {
  LEAGUES,
  POINTS_PER_PR,
  POINTS_PER_GYM_DAY,
  POINTS_PER_ACHIEVEMENT,
  ACHIEVEMENTS,
  computeLeague,
  computeStreaks,
  countImprovements,
  computeGymRanks,
  computeProgress,
  dateKey,
};
