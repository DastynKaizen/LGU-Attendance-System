require('dotenv').config();
const { Client, Pool } = require('pg');

const barangays = [
  "Bagontaas", "Banlag", "Barobo", "Batangan", "Catumbalon", "Colonia", "Concepcion",
  "Dagat-Kidavao", "Guinoyuran", "Kahapunan", "Laligan", "Lilingayon",
  "Lourdes", "Lumbayao", "Lumbo", "Lurogan (Lurugan)", "Maapag",
  "Mabuhay", "Mailag", "Mount Nebo (Mt. Nebo)", "Nabago", "Pinatilan",
  "Poblacion (City Proper)", "San Carlos", "San Isidro", "Sinabuagan",
  "Sinayawan", "Sugod", "Tongantongan", "Tugaya", "Vintar"
];

async function setupDatabase() {
  const rootClient = new Client({
    user: process.env.DB_USER,
    host: process.env.DB_HOST,
    database: 'postgres',
    password: process.env.DB_PASSWORD,
    port: process.env.DB_PORT,
  });

  try {
    await rootClient.connect();
    const res = await rootClient.query("SELECT 1 FROM pg_database WHERE datname='lgu_attendance_db'");
    if (res.rowCount === 0) {
      await rootClient.query('CREATE DATABASE lgu_attendance_db');
      console.log('Database lgu_attendance_db created!');
    }
  } catch (err) {
    console.error('Root connection error:', err.message);
  } finally {
    await rootClient.end();
  }

  const pool = new Pool({
    user: process.env.DB_USER,
    host: process.env.DB_HOST,
    database: process.env.DB_NAME,
    password: process.env.DB_PASSWORD,
    port: process.env.DB_PORT,
  });

  try {
    console.log('Building full LGU schema in PostgreSQL...');

    // BARANGAYS
    await pool.query(`
      CREATE TABLE IF NOT EXISTS barangays (
        barangay_id SERIAL PRIMARY KEY,
        barangay_name VARCHAR(100) NOT NULL
      );
    `);

    // Seed Barangays if empty
    const bCheck = await pool.query('SELECT COUNT(*) FROM barangays');
    if (parseInt(bCheck.rows[0].count) === 0) {
      for (const bName of barangays) {
        await pool.query('INSERT INTO barangays (barangay_name) VALUES ($1)', [bName]);
      }
      console.log('Seeded 31 Barangays.');
    }

    // USERS
    await pool.query(`
      CREATE TABLE IF NOT EXISTS users (
        user_id SERIAL PRIMARY KEY,
        full_name VARCHAR(150),
        employee_type VARCHAR(100),
        role_code VARCHAR(50),
        barangay_id INT REFERENCES barangays(barangay_id),
        age INT,
        address TEXT,
        profile_photo_path TEXT,
        username VARCHAR(100) UNIQUE,
        password_hash VARCHAR(100),
        is_active INT DEFAULT 1
      );
    `);

    // Helper for inserting user
    async function insertUser(fullName, empType, roleCode, barangayId, age, address, username) {
      await pool.query(
        `INSERT INTO users (full_name, employee_type, role_code, barangay_id, age, address, profile_photo_path, username, password_hash, is_active)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10) ON CONFLICT (username) DO NOTHING`,
        [fullName, empType, roleCode, barangayId, age, address, '', username, '1234', 1]
      );
    }

    // Seed Admin
    await insertUser('HRMO Admin', 'LGU Admin', 'HRMO_ADMIN', 23, 40, 'Valencia City Hall', 'admin');

    // Seed 31 Barangays (Coordinators, Watchmen, CFW Workers)
    for (let i = 0; i < barangays.length; i++) {
      const bName = barangays[i];
      const barangayId = i + 1;
      const cleanName = bName.toLowerCase().replace(/[^a-z0-9]/g, '');

      await insertUser(bName + ' Coordinator', 'LGU Employee', 'COORDINATOR', barangayId, 38, 'Purok 1, ' + bName + ', Valencia City', 'coord_' + cleanName);
      await insertUser(bName + ' Watchman', 'Security Personnel', 'WATCHMAN', barangayId, 30, 'Purok 2, ' + bName + ', Valencia City', 'watch_' + cleanName);
      await insertUser(bName + ' CFW Worker', 'Community Field Worker', 'CFW_WORKER', barangayId, 25, 'Purok 3, ' + bName + ', Valencia City', 'cfw_' + cleanName);
    }
    console.log('Seeded HRMO Admin and 93 Barangay Users.');

    // ATTENDANCE LOGS
    await pool.query(`
      CREATE TABLE IF NOT EXISTS attendance_logs (
        id SERIAL PRIMARY KEY,
        user_id INT REFERENCES users(user_id),
        employee_name VARCHAR(150),
        status VARCHAR(50),
        time_in VARCHAR(100),
        time_out VARCHAR(100),
        gps_location TEXT,
        timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
      );
    `);

    // DTR RECORDS
    await pool.query(`
      CREATE TABLE IF NOT EXISTS dtr_records (
        dtr_id SERIAL PRIMARY KEY,
        user_id INT REFERENCES users(user_id),
        period_start VARCHAR(100),
        period_end VARCHAR(100),
        total_hours_rendered NUMERIC(5,2),
        status VARCHAR(50)
      );
    `);

    // PAYROLL
    await pool.query(`
      CREATE TABLE IF NOT EXISTS payroll (
        payroll_id SERIAL PRIMARY KEY,
        dtr_id INT REFERENCES dtr_records(dtr_id),
        user_id INT REFERENCES users(user_id),
        rate_per_day NUMERIC(10,2),
        days_worked NUMERIC(5,2),
        gross_amount NUMERIC(10,2),
        disbursement_status VARCHAR(50),
        disbursed_at VARCHAR(100)
      );
    `);

    // MEMOS
    await pool.query(`
      CREATE TABLE IF NOT EXISTS memos (
        memo_id SERIAL PRIMARY KEY,
        title VARCHAR(200),
        message TEXT,
        target_barangay VARCHAR(100),
        target_role VARCHAR(50),
        event_datetime VARCHAR(100),
        timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
      );
    `);

    console.log('PostgreSQL full schema & 94 users successfully seeded!');
  } catch (err) {
    console.error('Error during setup:', err);
  } finally {
    await pool.end();
  }
}

setupDatabase();
