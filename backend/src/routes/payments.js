const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');
const { getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// Marks a payment paid and pushes the member's membership end date forward
// by one plan period (30 days if the plan can't be found).
async function markPaid(payment, transactionId) {
  const membership = await prisma.membership.findUnique({
    where: { gymId_memberId: { gymId: payment.gymId, memberId: payment.memberId } },
  });

  let days = 30;
  if (membership) {
    const plan = await prisma.membershipPlan.findFirst({
      where: { gymId: payment.gymId, name: membership.planType },
    });
    if (plan) days = plan.durationDays;
  }

  const ops = [
    prisma.payment.update({
      where: { id: payment.id },
      data: { status: 'paid', transactionId },
    }),
  ];
  if (membership) {
    const base = membership.endDate && membership.endDate > new Date() ? membership.endDate : new Date();
    ops.push(
      prisma.membership.update({
        where: { id: membership.id },
        data: { endDate: new Date(base.getTime() + days * 86400000), status: 'active' },
      })
    );
  }
  const [updated] = await prisma.$transaction(ops);
  return updated;
}

// POST /payments/initiate  { gymId, method }
// The amount comes from the member's own membership on the server — never
// from the request — so a client can't pay ₹1 for a ₹2000 plan.
// With DEMO_PAYMENTS=true the payment is marked paid straight away (no real
// gateway). Real flow: create a Razorpay/Stripe order here, return its id to
// the app, and let the gateway webhook call /confirm.
router.post('/initiate', requireAuth, async (req, res) => {
  const { gymId, method } = req.body;
  if (!gymId) return res.status(400).json({ error: 'gymId is required' });

  const membership = await prisma.membership.findUnique({
    where: { gymId_memberId: { gymId, memberId: req.user.id } },
  });
  if (!membership) return res.status(403).json({ error: 'Join this gym before paying fees' });
  if (!(membership.feeAmount > 0)) return res.status(400).json({ error: 'This plan has no fee to pay' });

  const payment = await prisma.payment.create({
    data: {
      gymId,
      memberId: req.user.id,
      amount: membership.feeAmount,
      method: method || 'demo',
      status: 'pending',
    },
  });

  if (process.env.DEMO_PAYMENTS === 'true') {
    const paid = await markPaid(payment, `demo-${payment.id.slice(0, 8)}`);
    return res.status(201).json(paid);
  }
  res.status(201).json(payment);
});

// POST /payments/:id/confirm — stand-in for the gateway webhook. Only the gym's
// owner may call it for now; a real webhook must verify the gateway signature
// instead of using a login.
router.post('/:id/confirm', requireAuth, requireRole('OWNER'), async (req, res) => {
  const payment = await prisma.payment.findUnique({ where: { id: req.params.id } });
  if (!payment) return res.status(404).json({ error: 'Payment not found' });
  const gym = await getOwnedGym(req.user.id, payment.gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });
  if (payment.status === 'paid') return res.json(payment);

  const updated = await markPaid(payment, req.body.transactionId || null);
  res.json(updated);
});

// GET /payments/me
router.get('/me', requireAuth, async (req, res) => {
  const payments = await prisma.payment.findMany({
    where: { memberId: req.user.id },
    orderBy: { createdAt: 'desc' },
    take: 50,
  });
  res.json(payments);
});

// GET /payments/gym/:gymId — owner view of fee payments
router.get('/gym/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gym = await getOwnedGym(req.user.id, req.params.gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });
  const payments = await prisma.payment.findMany({
    where: { gymId: gym.id },
    include: { member: { select: { id: true, name: true } } },
    orderBy: { createdAt: 'desc' },
    take: 100,
  });
  res.json(payments);
});

module.exports = router;
