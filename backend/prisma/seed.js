const { PrismaClient } = require('@prisma/client');
const prisma = new PrismaClient();

const exercises = [
  { name: 'Pushups (1 min)', category: 'bodyweight', unit: 'REPS' },
  { name: 'Pushups (2 min)', category: 'bodyweight', unit: 'REPS' },
  { name: 'Pullups', category: 'bodyweight', unit: 'REPS' },
  { name: 'Deadlift', category: 'strength', unit: 'WEIGHT_KG' },
  { name: 'Bench Press', category: 'strength', unit: 'WEIGHT_KG' },
  { name: 'Cindy (20 min AMRAP)', category: 'conditioning', unit: 'REPS' },
];

async function main() {
  for (const ex of exercises) {
    await prisma.exercise.upsert({
      where: { name: ex.name },
      update: {},
      create: ex,
    });
  }
  console.log(`Seeded ${exercises.length} exercises`);
}

main()
  .catch((e) => {
    console.error(e);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
