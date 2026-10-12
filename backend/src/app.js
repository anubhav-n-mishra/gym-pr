// Express 4 doesn't catch errors thrown inside async handlers on its own —
// without this, a single failed database call would crash the whole server.
require('express-async-errors');
const express = require('express');
const cors = require('cors');
const morgan = require('morgan');

const authRoutes = require('./routes/auth');
const gymRoutes = require('./routes/gyms');
const memberRoutes = require('./routes/members');
const exerciseRoutes = require('./routes/exercises');
const prRecordRoutes = require('./routes/prRecords');
const attendanceRoutes = require('./routes/attendance');
const bookingRoutes = require('./routes/bookings');
const paymentRoutes = require('./routes/payments');
const planRoutes = require('./routes/plans');
const joinRequestRoutes = require('./routes/joinRequests');
const progressRoutes = require('./routes/progress');

const app = express();

app.use(cors());
app.use(express.json());
app.use(morgan('dev'));

app.get('/health', (req, res) => res.json({ status: 'ok' }));

app.use('/auth', authRoutes);
app.use('/gyms', gymRoutes);
app.use('/members', memberRoutes);
app.use('/exercises', exerciseRoutes);
app.use('/pr-records', prRecordRoutes);
app.use('/attendance', attendanceRoutes);
app.use('/bookings', bookingRoutes);
app.use('/payments', paymentRoutes);
app.use('/plans', planRoutes);
app.use('/join-requests', joinRequestRoutes);
app.use('/progress', progressRoutes);

// Basic error handler — logs and returns a generic 500 so failures don't
// leak stack traces to the client.
app.use((err, req, res, next) => {
  console.error(err);
  res.status(500).json({ error: 'Internal server error' });
});

module.exports = app;
