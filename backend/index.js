require('dotenv').config();
const express = require('express');
const cors = require('cors');
const bodyParser = require('body-parser');
const { Pool } = require('pg');

const app = express();
const port = process.env.PORT || 3000;

// Prevent process from crashing
process.on('uncaughtException', (err) => console.error('Uncaught Exception:', err));
process.on('unhandledRejection', (reason, promise) => console.error('Unhandled Rejection at:', promise, 'reason:', reason));

app.use(cors());
app.use(bodyParser.json());

const pool = new Pool({
  user: process.env.DB_USER || 'postgres',
  host: process.env.DB_HOST || 'localhost',
  database: process.env.DB_NAME || 'lgu_attendance_db',
  password: String(process.env.DB_PASSWORD || 'postgres'),
  port: process.env.DB_PORT || 5432,
  max: 20,
  idleTimeoutMillis: 30000,
  connectionTimeoutMillis: 2000,
});

pool.on('error', (err) => console.error('Unexpected error on idle PostgreSQL client', err));

// 1. Rich Web Dashboard UI (Home Page)
app.get('/', async (req, res) => {
  try {
    const usersCount = (await pool.query('SELECT COUNT(*) FROM users')).rows[0].count;
    const brgyCount = (await pool.query('SELECT COUNT(*) FROM barangays')).rows[0].count;
    const logsCount = (await pool.query('SELECT COUNT(*) FROM attendance_logs')).rows[0].count;

    res.send(`
      <!DOCTYPE html>
      <html>
        <head>
          <title>LGU Attendance System - Central Database Web Portal</title>
          <meta charset="utf-8">
          <style>
            body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; margin: 0; padding: 30px; background: #F8F9FA; color: #202124; }
            .header { background: #1B5E20; color: white; padding: 24px; border-radius: 16px; margin-bottom: 24px; box-shadow: 0 4px 12px rgba(0,0,0,0.1); }
            .header h1 { margin: 0 0 8px 0; font-size: 26px; }
            .header p { margin: 0; opacity: 0.9; font-size: 14px; }
            .stats-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 16px; margin-bottom: 24px; }
            .stat-card { background: white; padding: 20px; border-radius: 12px; border: 1px solid #E0E0E0; text-align: center; }
            .stat-number { font-size: 32px; font-weight: bold; color: #1B5E20; margin-top: 4px; }
            .stat-label { font-size: 13px; color: #5F6368; text-transform: uppercase; font-weight: bold; }
            .card { background: white; padding: 24px; border-radius: 16px; border: 1px solid #E0E0E0; box-shadow: 0 2px 8px rgba(0,0,0,0.05); }
            ul { list-style: none; padding: 0; margin: 0; }
            li { margin-bottom: 12px; }
            a.api-btn { display: inline-block; padding: 12px 20px; background: #1565C0; color: white; text-decoration: none; border-radius: 10px; font-weight: bold; font-size: 14px; transition: background 0.2s; }
            a.api-btn:hover { background: #0D47A1; }
            a.api-btn.green { background: #1B5E20; }
            a.api-btn.green:hover { background: #003300; }
            a.api-btn.orange { background: #F57C00; }
            a.api-btn.orange:hover { background: #E65100; }
            .grid-links { display: grid; grid-template-columns: repeat(auto-fit, minmax(250px, 1fr)); gap: 12px; margin-top: 16px; }
          </style>
        </head>
        <body>
          <div class="header">
            <h1>🏛️ Valencia City LGU Attendance System</h1>
            <p>PostgreSQL Central Database & API Inspection Portal</p>
          </div>

          <div class="stats-grid">
            <div class="stat-card">
              <div class="stat-label">Registered Barangays</div>
              <div class="stat-number">${brgyCount}</div>
            </div>
            <div class="stat-card">
              <div class="stat-label">Total Employee Accounts</div>
              <div class="stat-number">${usersCount}</div>
            </div>
            <div class="stat-card">
              <div class="stat-label">Attendance Logs Synced</div>
              <div class="stat-number">${logsCount}</div>
            </div>
          </div>

          <div class="card">
            <h2>🔍 Complete Database Inspection Endpoints</h2>

            <div class="grid-links">
              <a href="/api/users" class="api-btn green" target="_blank">👥 View All 94 Employee Users</a>
              <a href="/api/barangays" class="api-btn" target="_blank">📍 View All 31 Barangays</a>
              <a href="/api/db-overview" class="api-btn orange" target="_blank">📊 View ALL Tables in 1 JSON</a>
              <a href="/api/attendance" class="api-btn" target="_blank">⏱️ View Attendance Logs</a>
              <a href="/api/dtr" class="api-btn" target="_blank">📋 View DTR Records</a>
              <a href="/api/payroll" class="api-btn green" target="_blank">💰 View Payroll Records</a>
              <a href="/api/memos" class="api-btn orange" target="_blank">📢 View Broadcast Memos</a>
              <a href="/api/tables" class="api-btn" target="_blank">📐 View Table Schemas</a>
            </div>
          </div>
        </body>
      </html>
    `);
  } catch (err) {
    res.status(500).send("Database connection error");
  }
});

// 2. View All 94 Users with Full Details (EXCLUDES password_hash for Security)
app.get('/api/users', async (req, res) => {
  try {
    const result = await pool.query(`
      SELECT u.user_id, u.full_name, u.employee_type, u.role_code, b.barangay_name, u.age, u.address, u.username, u.is_active
      FROM users u LEFT JOIN barangays b ON u.barangay_id = b.barangay_id
      ORDER BY u.user_id ASC;
    `);
    res.json({
      total_users: result.rowCount,
      users: result.rows
    });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Failed to fetch users' });
  }
});

// 3. View All 31 Barangays
app.get('/api/barangays', async (req, res) => {
  try {
    const result = await pool.query('SELECT * FROM barangays ORDER BY barangay_id ASC');
    res.json({
      total_barangays: result.rowCount,
      barangays: result.rows
    });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Failed to fetch barangays' });
  }
});

// 4. View Attendance Logs
app.get('/api/attendance', async (req, res) => {
  try {
    const result = await pool.query('SELECT * FROM attendance_logs ORDER BY timestamp DESC');
    res.json({
      total_logs: result.rowCount,
      logs: result.rows
    });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Database error' });
  }
});

// 5. Post Attendance Log
app.post('/api/attendance', async (req, res) => {
  const { employee_name, status } = req.body || {};
  if (!employee_name || !status) {
    return res.status(400).json({ error: 'employee_name and status are required' });
  }

  try {
    const result = await pool.query(
      'INSERT INTO attendance_logs (employee_name, status) VALUES ($1, $2) RETURNING *',
      [employee_name, status]
    );
    res.status(201).json(result.rows[0]);
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Failed to record attendance' });
  }
});

// 5b. User Login API
app.post('/api/login', async (req, res) => {
  const { username, password } = req.body || {};
  try {
    const result = await pool.query(
      'SELECT u.user_id, u.full_name, u.employee_type, u.role_code, u.barangay_id, b.barangay_name, u.age, u.address FROM users u LEFT JOIN barangays b ON u.barangay_id = b.barangay_id WHERE u.username = $1 AND u.password_hash = $2 AND u.is_active = 1',
      [username, password]
    );
    if (result.rows.length > 0) {
      res.json({ success: true, user: result.rows[0] });
    } else {
      res.status(401).json({ success: false, message: 'Invalid username or password' });
    }
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Login error' });
  }
});

// 5c. User Registration API
app.post('/api/register', async (req, res) => {
  const { full_name, role_code, barangay_id, age, address, username, password_hash } = req.body || {};
  const employee_type = role_code === 'COORDINATOR' ? 'LGU Employee' : (role_code === 'WATCHMAN' ? 'Security Personnel' : 'Community Field Worker');
  try {
    const result = await pool.query(
      'INSERT INTO users (full_name, employee_type, role_code, barangay_id, age, address, username, password_hash, is_active) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, 1) RETURNING user_id, full_name, role_code',
      [full_name, employee_type, role_code, barangay_id, age, address, username, password_hash]
    );
    res.status(201).json({ success: true, user: result.rows[0] });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Registration failed' });
  }
});

// 6. View DTR Records
app.get('/api/dtr', async (req, res) => {
  try {
    const result = await pool.query('SELECT * FROM dtr_records ORDER BY dtr_id DESC');
    res.json(result.rows);
  } catch (err) {
    res.status(500).json({ error: 'Failed to fetch DTRs' });
  }
});

// 6b. Create DTR Record
app.post('/api/dtr', async (req, res) => {
  const { user_id, period_start, period_end, total_hours_rendered, status } = req.body || {};
  try {
    const result = await pool.query(
      'INSERT INTO dtr_records (user_id, period_start, period_end, total_hours_rendered, status) VALUES ($1, $2, $3, $4, $5) RETURNING *',
      [user_id, period_start, period_end, total_hours_rendered, status || 'PENDING']
    );
    res.status(201).json(result.rows[0]);
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Failed to create DTR' });
  }
});

// 7. View Payroll
app.get('/api/payroll', async (req, res) => {
  try {
    const result = await pool.query('SELECT * FROM payroll ORDER BY payroll_id DESC');
    res.json(result.rows);
  } catch (err) {
    res.status(500).json({ error: 'Failed to fetch payroll' });
  }
});

// 8. View Memos
app.get('/api/memos', async (req, res) => {
  try {
    const result = await pool.query('SELECT * FROM memos ORDER BY memo_id DESC');
    res.json(result.rows);
  } catch (err) {
    res.status(500).json({ error: 'Failed to fetch memos' });
  }
});

// 8b. Create Memo
app.post('/api/memos', async (req, res) => {
  const { title, message, target_barangay, target_role } = req.body || {};
  try {
    const result = await pool.query(
      'INSERT INTO memos (title, message, target_barangay, target_role) VALUES ($1, $2, $3, $4) RETURNING *',
      [title, message, target_barangay || 'ALL', target_role || 'ALL']
    );
    res.status(201).json(result.rows[0]);
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Failed to create memo' });
  }
});

// 9. COMPLETE Database Overview (Sanitizes & Strips password_hash from JSON)
app.get('/api/db-overview', async (req, res) => {
  try {
    const tablesResult = await pool.query(`
      SELECT table_name
      FROM information_schema.tables
      WHERE table_schema = 'public' AND table_type = 'BASE TABLE';
    `);

    const overview = {};
    for (const row of tablesResult.rows) {
      const tableName = row.table_name;
      const dataResult = await pool.query(`SELECT * FROM "${tableName}"`);

      const sanitizedRows = dataResult.rows.map(r => {
        if (r.password_hash !== undefined) {
          const { password_hash, ...rest } = r;
          return rest;
        }
        return r;
      });

      overview[tableName] = {
        total_records: dataResult.rowCount,
        rows: sanitizedRows
      };
    }

    res.json(overview);
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Failed to fetch complete database context' });
  }
});

// 10. List Schemas
app.get('/api/tables', async (req, res) => {
  try {
    const result = await pool.query(`
      SELECT table_name, column_name, data_type
      FROM information_schema.columns
      WHERE table_schema = 'public'
      ORDER BY table_name, ordinal_position;
    `);
    res.json(result.rows);
  } catch (err) {
    res.status(500).json({ error: 'Database error' });
  }
});

// Global Express Error Handler
app.use((err, req, res, next) => {
  console.error('Express Error Handler:', err.stack);
  res.status(500).json({ error: 'Internal Server Error', message: err.message });
});

// Start Server
app.listen(port, '0.0.0.0', () => {
  console.log(`Server running on http://0.0.0.0:${port}`);
});
