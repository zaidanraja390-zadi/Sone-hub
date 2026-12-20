'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const express = require('express');
const multer = require('multer');
const Database = require('better-sqlite3');

const PORT = Number(process.env.PORT || 3000);
const DB_PATH = path.resolve(process.env.DB_PATH || path.join(__dirname, 'data', 'tailor-shop.db'));
const UPLOAD_DIR = path.resolve(process.env.UPLOAD_DIR || path.join(__dirname, 'uploads'));
const PUBLIC_BASE_URL = (process.env.PUBLIC_BASE_URL || '').replace(/\/+$/, '');
const ALLOWED_ORIGINS = (process.env.CORS_ORIGIN || '')
  .split(',')
  .map((s) => s.trim())
  .filter(Boolean);

const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000; // 30 days
const VALID_STATUSES = new Set([
  'pending',
  'accepted',
  'in_progress',
  'ready',
  'completed',
  'rejected',
]);

const ALLOWED_IMAGE_MIME = new Map([
  ['image/jpeg', '.jpg'],
  ['image/png', '.png'],
  ['image/webp', '.webp'],
]);

fs.mkdirSync(path.dirname(DB_PATH), { recursive: true });
fs.mkdirSync(UPLOAD_DIR, { recursive: true });

const db = new Database(DB_PATH);
db.pragma('journal_mode = WAL');
db.pragma('foreign_keys = ON');
db.exec(fs.readFileSync(path.join(__dirname, 'schema.sql'), 'utf8'));

const app = express();
app.disable('x-powered-by');
app.use(express.json({ limit: '1mb' }));

// Security headers & scoped CORS (no wildcard origin on authenticated routes)
app.use((req, res, next) => {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Referrer-Policy', 'no-referrer');
  const origin = req.headers.origin;
  if (origin && ALLOWED_ORIGINS.includes(origin)) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, PATCH, DELETE, OPTIONS');
  }
  if (req.method === 'OPTIONS') {
    return res.status(204).end();
  }
  next();
});

// Helpers
function hashPassword(password, salt = crypto.randomBytes(16).toString('hex')) {
  const derived = crypto.scryptSync(password, salt, 64).toString('hex');
  return { hash: derived, salt };
}

function verifyPassword(password, salt, expectedHash) {
  const derived = crypto.scryptSync(password, salt, 64);
  const expected = Buffer.from(expectedHash, 'hex');
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

function hashToken(rawToken) {
  return crypto.createHash('sha256').update(rawToken).digest('hex');
}

function cleanString(value, maxLen = 200) {
  if (typeof value !== 'string') return '';
  return value.trim().slice(0, maxLen);
}

function parsePhotosJson(jsonStr) {
  try {
    const parsed = JSON.parse(jsonStr || '[]');
    return Array.isArray(parsed) ? parsed.filter((u) => typeof u === 'string') : [];
  } catch {
    return [];
  }
}

function toAbsoluteUrl(req, maybeRelative) {
  if (!maybeRelative) return '';
  if (/^https?:\/\//i.test(maybeRelative)) return maybeRelative;
  const base = PUBLIC_BASE_URL || `${req.protocol}://${req.get('host')}`;
  return `${base}${maybeRelative.startsWith('/') ? '' : '/'}${maybeRelative}`;
}

function serializeUser(row) {
  return {
    id: row.id,
    name: row.name,
    shopName: row.shop_name,
    email: row.email,
    phone: row.phone,
    whatsapp: row.whatsapp,
    address: row.address,
    bio: row.bio,
    createdAt: row.created_at,
  };
}

function serializeDesign(req, row) {
  const photos = parsePhotosJson(row.photos_json).map((p) => toAbsoluteUrl(req, p));
  return {
    id: row.id,
    ownerId: row.owner_id,
    ownerName: row.owner_name || '',
    shopName: row.shop_name || 'Tailor Shop',
    shopPhone: row.shop_phone || '',
    shopEmail: row.shop_email || '',
    shopWhatsapp: row.shop_whatsapp || '',
    shopAddress: row.shop_address || '',
    title: row.title,
    description: row.description,
    category: row.category,
    price: Number(row.price),
    turnaroundDays: Number(row.turnaround_days),
    turnaroundLabel: row.turnaround_label,
    photoUrls: photos,
    isAvailable: Boolean(row.is_available),
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function serializeOrder(row) {
  return {
    id: row.id,
    orderCode: row.order_code,
    ownerId: row.owner_id,
    designId: row.design_id,
    designTitle: row.design_title,
    customerName: row.customer_name,
    customerPhone: row.customer_phone,
    customerEmail: row.customer_email,
    measurements: row.measurements,
    fabricNotes: row.fabric_notes,
    preferredDate: row.preferred_date,
    quotedPrice: row.quoted_price === null || row.quoted_price === undefined ? null : Number(row.quoted_price),
    status: row.status,
    ownerNote: row.owner_note,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function removeUploadedFile(photoPath) {
  if (typeof photoPath !== 'string' || !photoPath.startsWith('/uploads/')) return;
  const filename = path.basename(photoPath);
  const resolved = path.resolve(UPLOAD_DIR, filename);
  if (!resolved.startsWith(UPLOAD_DIR + path.sep)) return;
  try {
    if (fs.existsSync(resolved)) fs.unlinkSync(resolved);
  } catch {
    // Ignore cleanup errors
  }
}

// Multer config with safe UUID filenames and strict MIME allowlist
const storage = multer.diskStorage({
  destination: (_req, _file, cb) => cb(null, UPLOAD_DIR),
  filename: (_req, file, cb) => {
    const ext = ALLOWED_IMAGE_MIME.get(file.mimetype);
    if (!ext) return cb(new Error('Only JPEG, PNG, and WebP images are allowed.'));
    cb(null, `${crypto.randomUUID()}${ext}`);
  },
});

const upload = multer({
  storage,
  limits: { fileSize: 8 * 1024 * 1024, files: 6 },
  fileFilter: (_req, file, cb) => {
    if (!ALLOWED_IMAGE_MIME.has(file.mimetype)) {
      return cb(new Error('Only JPEG, PNG, and WebP images are allowed.'));
    }
    cb(null, true);
  },
});

// Auth middleware
function requireAuth(req, res, next) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Authentication required.' });
  }
  const rawToken = header.slice('Bearer '.length).trim();
  if (!rawToken) return res.status(401).json({ error: 'Invalid token.' });
  const tokenHash = hashToken(rawToken);
  const now = Date.now();
  const row = db
    .prepare(
      `SELECT u.* FROM sessions s
       JOIN users u ON u.id = s.user_id
       WHERE s.token_hash = ? AND s.expires_at > ?`
    )
    .get(tokenHash, now);
  if (!row) {
    return res.status(401).json({ error: 'Session expired. Please sign in again.' });
  }
  req.user = row;
  req.tokenHash = tokenHash;
  next();
}

function createSession(userId) {
  const rawToken = crypto.randomBytes(32).toString('hex');
  const now = Date.now();
  db.prepare(
    'INSERT INTO sessions (user_id, token_hash, expires_at, created_at) VALUES (?, ?, ?, ?)'
  ).run(userId, hashToken(rawToken), now + SESSION_TTL_MS, now);
  return rawToken;
}

// Safely serve uploaded images
app.get('/uploads/:filename', (req, res) => {
  const filename = req.params.filename;
  if (!/^[a-f0-9-]+\.(jpg|png|webp)$/i.test(filename)) {
    return res.status(400).json({ error: 'Invalid filename.' });
  }
  const resolved = path.resolve(UPLOAD_DIR, filename);
  if (!resolved.startsWith(UPLOAD_DIR + path.sep) || !fs.existsSync(resolved)) {
    return res.status(404).json({ error: 'Image not found.' });
  }
  res.setHeader('Cache-Control', 'public, max-age=86400');
  res.sendFile(resolved);
});

// Health
app.get('/api/health', (_req, res) => {
  const shop = db.prepare('SELECT shop_name FROM users ORDER BY id ASC LIMIT 1').get();
  const count = db.prepare('SELECT COUNT(*) AS cnt FROM designs WHERE is_available = 1').get();
  res.json({
    ok: true,
    shopName: shop ? shop.shop_name : 'Tailor Shop',
    totalDesigns: count.cnt,
    serverTime: Date.now(),
  });
});

// Public shop info
app.get('/api/shop', (_req, res) => {
  const shop = db
    .prepare(
      'SELECT id, name, shop_name, email, phone, whatsapp, address, bio FROM users ORDER BY id ASC LIMIT 1'
    )
    .get();
  if (!shop) {
    return res.json({
      shopName: 'Tailor Shop',
      ownerName: '',
      email: '',
      phone: '',
      whatsapp: '',
      address: '',
      bio: '',
    });
  }
  res.json({
    ownerId: shop.id,
    shopName: shop.shop_name,
    ownerName: shop.name,
    email: shop.email,
    phone: shop.phone,
    whatsapp: shop.whatsapp,
    address: shop.address,
    bio: shop.bio,
  });
});

// Auth routes
app.post('/api/auth/register', (req, res) => {
  const name = cleanString(req.body.name, 100);
  const shopName = cleanString(req.body.shopName, 120) || 'Tailor Shop';
  const email = cleanString(req.body.email, 160).toLowerCase();
  const password = typeof req.body.password === 'string' ? req.body.password : '';
  const phone = cleanString(req.body.phone, 40);
  const whatsapp = cleanString(req.body.whatsapp, 160);
  const address = cleanString(req.body.address, 240);
  const bio = cleanString(req.body.bio, 500);

  if (!name || !email || !email.includes('@')) {
    return res.status(400).json({ error: 'Valid name and email are required.' });
  }
  if (password.length < 8) {
    return res.status(400).json({ error: 'Password must be at least 8 characters.' });
  }

  const existing = db.prepare('SELECT id FROM users WHERE email = ?').get(email);
  if (existing) {
    return res.status(409).json({ error: 'An account with this email already exists.' });
  }

  const { hash, salt } = hashPassword(password);
  const now = Date.now();
  const info = db
    .prepare(
      `INSERT INTO users (name, shop_name, email, password_hash, password_salt, phone, whatsapp, address, bio, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
    )
    .run(name, shopName, email, hash, salt, phone, whatsapp, address, bio, now);

  const user = db.prepare('SELECT * FROM users WHERE id = ?').get(info.lastInsertRowid);
  const token = createSession(user.id);
  res.status(201).json({ token, user: serializeUser(user) });
});

app.post('/api/auth/login', (req, res) => {
  const email = cleanString(req.body.email, 160).toLowerCase();
  const password = typeof req.body.password === 'string' ? req.body.password : '';
  if (!email || !password) {
    return res.status(400).json({ error: 'Email and password are required.' });
  }
  const user = db.prepare('SELECT * FROM users WHERE email = ?').get(email);
  if (!user || !verifyPassword(password, user.password_salt, user.password_hash)) {
    return res.status(401).json({ error: 'Incorrect email or password.' });
  }
  const token = createSession(user.id);
  res.json({ token, user: serializeUser(user) });
});

app.post('/api/auth/logout', requireAuth, (req, res) => {
  db.prepare('DELETE FROM sessions WHERE token_hash = ?').run(req.tokenHash);
  res.json({ ok: true });
});

app.get('/api/auth/me', requireAuth, (req, res) => {
  res.json({ user: serializeUser(req.user) });
});

app.put('/api/auth/me', requireAuth, (req, res) => {
  const name = cleanString(req.body.name, 100) || req.user.name;
  const shopName = cleanString(req.body.shopName, 120) || req.user.shop_name;
  const phone = cleanString(req.body.phone, 40);
  const whatsapp = cleanString(req.body.whatsapp, 160);
  const address = cleanString(req.body.address, 240);
  const bio = cleanString(req.body.bio, 500);

  db.prepare(
    `UPDATE users SET name = ?, shop_name = ?, phone = ?, whatsapp = ?, address = ?, bio = ? WHERE id = ?`
  ).run(name, shopName, phone, whatsapp, address, bio, req.user.id);

  const updated = db.prepare('SELECT * FROM users WHERE id = ?').get(req.user.id);
  res.json({ user: serializeUser(updated) });
});

// Shared public designs catalog
app.get('/api/designs', (req, res) => {
  const q = cleanString(req.query.q, 120).toLowerCase();
  const category = cleanString(req.query.category, 60);
  const minPrice = req.query.minPrice !== undefined ? Number(req.query.minPrice) : null;
  const maxPrice = req.query.maxPrice !== undefined ? Number(req.query.maxPrice) : null;
  const maxDays = req.query.maxDays !== undefined ? Number(req.query.maxDays) : null;
  const sort = cleanString(req.query.sort, 30);

  const conditions = ['d.is_available = 1'];
  const params = [];

  if (q) {
    conditions.push('(LOWER(d.title) LIKE ? OR LOWER(d.description) LIKE ? OR LOWER(d.category) LIKE ?)');
    const like = `%${q}%`;
    params.push(like, like, like);
  }
  if (category && category.toLowerCase() !== 'all') {
    conditions.push('LOWER(d.category) = LOWER(?)');
    params.push(category);
  }
  if (Number.isFinite(minPrice)) {
    conditions.push('d.price >= ?');
    params.push(minPrice);
  }
  if (Number.isFinite(maxPrice)) {
    conditions.push('d.price <= ?');
    params.push(maxPrice);
  }
  if (Number.isFinite(maxDays) && maxDays > 0) {
    conditions.push('d.turnaround_days <= ?');
    params.push(Math.floor(maxDays));
  }

  let orderBy = 'd.updated_at DESC';
  if (sort === 'price_asc') orderBy = 'd.price ASC';
  else if (sort === 'price_desc') orderBy = 'd.price DESC';
  else if (sort === 'fastest') orderBy = 'd.turnaround_days ASC';

  const rows = db
    .prepare(
      `SELECT d.*, u.name AS owner_name, u.shop_name, u.phone AS shop_phone,
              u.email AS shop_email, u.whatsapp AS shop_whatsapp, u.address AS shop_address
       FROM designs d
       JOIN users u ON u.id = d.owner_id
       WHERE ${conditions.join(' AND ')}
       ORDER BY ${orderBy}`
    )
    .all(...params);

  const categoryRows = db
    .prepare('SELECT DISTINCT category FROM designs WHERE is_available = 1 ORDER BY category ASC')
    .all();

  res.json({
    designs: rows.map((r) => serializeDesign(req, r)),
    categories: categoryRows.map((c) => c.category),
  });
});

app.get('/api/designs/:id', (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return res.status(400).json({ error: 'Invalid design ID.' });
  const row = db
    .prepare(
      `SELECT d.*, u.name AS owner_name, u.shop_name, u.phone AS shop_phone,
              u.email AS shop_email, u.whatsapp AS shop_whatsapp, u.address AS shop_address
       FROM designs d
       JOIN users u ON u.id = d.owner_id
       WHERE d.id = ?`
    )
    .get(id);
  if (!row) return res.status(404).json({ error: 'Design not found.' });
  res.json({ design: serializeDesign(req, row) });
});

app.post('/api/designs', requireAuth, upload.array('photos', 6), (req, res) => {
  const title = cleanString(req.body.title, 140);
  const description = cleanString(req.body.description, 2000);
  const category = cleanString(req.body.category, 60) || 'Custom';
  const price = Number(req.body.price);
  const turnaroundDays = Math.max(1, Math.floor(Number(req.body.turnaroundDays || 7)));
  const turnaroundLabel = cleanString(req.body.turnaroundLabel, 80) || `${turnaroundDays} days`;

  if (!title) return res.status(400).json({ error: 'Design title is required.' });
  if (!Number.isFinite(price) || price < 0) {
    return res.status(400).json({ error: 'Please provide a valid non-negative price.' });
  }

  const uploadedPaths = (req.files || []).map((f) => `/uploads/${f.filename}`);
  const now = Date.now();

  const info = db
    .prepare(
      `INSERT INTO designs
        (owner_id, title, description, category, price, turnaround_days, turnaround_label, photos_json, is_available, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)`
    )
    .run(
      req.user.id,
      title,
      description,
      category,
      price,
      turnaroundDays,
      turnaroundLabel,
      JSON.stringify(uploadedPaths),
      now,
      now
    );

  const created = db
    .prepare(
      `SELECT d.*, u.name AS owner_name, u.shop_name, u.phone AS shop_phone,
              u.email AS shop_email, u.whatsapp AS shop_whatsapp, u.address AS shop_address
       FROM designs d JOIN users u ON u.id = d.owner_id WHERE d.id = ?`
    )
    .get(info.lastInsertRowid);

  res.status(201).json({ design: serializeDesign(req, created) });
});

app.put('/api/designs/:id', requireAuth, upload.array('photos', 6), (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return res.status(400).json({ error: 'Invalid design ID.' });

  const existing = db.prepare('SELECT * FROM designs WHERE id = ?').get(id);
  if (!existing) return res.status(404).json({ error: 'Design not found.' });
  if (existing.owner_id !== req.user.id) {
    return res.status(403).json({ error: 'You do not have permission to edit this design.' });
  }

  const title = cleanString(req.body.title, 140) || existing.title;
  const description = req.body.description !== undefined ? cleanString(req.body.description, 2000) : existing.description;
  const category = cleanString(req.body.category, 60) || existing.category;
  const price = req.body.price !== undefined ? Number(req.body.price) : Number(existing.price);
  const turnaroundDays = req.body.turnaroundDays !== undefined
    ? Math.max(1, Math.floor(Number(req.body.turnaroundDays)))
    : Number(existing.turnaround_days);
  const turnaroundLabel = cleanString(req.body.turnaroundLabel, 80) || existing.turnaround_label;

  if (!Number.isFinite(price) || price < 0) {
    return res.status(400).json({ error: 'Please provide a valid non-negative price.' });
  }

  let existingPhotos = parsePhotosJson(existing.photos_json);
  if (req.body.keepPhotosJson) {
    try {
      const keep = JSON.parse(req.body.keepPhotosJson);
      if (Array.isArray(keep)) {
        const keepFilenames = new Set(keep.map((u) => path.basename(String(u))));
        for (const p of existingPhotos) {
          if (!keepFilenames.has(path.basename(p))) removeUploadedFile(p);
        }
        existingPhotos = existingPhotos.filter((p) => keepFilenames.has(path.basename(p)));
      }
    } catch {
      // Keep existing photos if malformed
    }
  }

  const newPaths = (req.files || []).map((f) => `/uploads/${f.filename}`);
  const mergedPhotos = [...existingPhotos, ...newPaths].slice(0, 6);

  db.prepare(
    `UPDATE designs
     SET title = ?, description = ?, category = ?, price = ?, turnaround_days = ?,
         turnaround_label = ?, photos_json = ?, updated_at = ?
     WHERE id = ? AND owner_id = ?`
  ).run(
    title,
    description,
    category,
    price,
    turnaroundDays,
    turnaroundLabel,
    JSON.stringify(mergedPhotos),
    Date.now(),
    id,
    req.user.id
  );

  const updated = db
    .prepare(
      `SELECT d.*, u.name AS owner_name, u.shop_name, u.phone AS shop_phone,
              u.email AS shop_email, u.whatsapp AS shop_whatsapp, u.address AS shop_address
       FROM designs d JOIN users u ON u.id = d.owner_id WHERE d.id = ?`
    )
    .get(id);

  res.json({ design: serializeDesign(req, updated) });
});

app.delete('/api/designs/:id', requireAuth, (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return res.status(400).json({ error: 'Invalid design ID.' });

  const existing = db.prepare('SELECT * FROM designs WHERE id = ?').get(id);
  if (!existing) return res.status(404).json({ error: 'Design not found.' });
  if (existing.owner_id !== req.user.id) {
    return res.status(403).json({ error: 'You do not have permission to delete this design.' });
  }

  parsePhotosJson(existing.photos_json).forEach(removeUploadedFile);
  db.prepare('DELETE FROM designs WHERE id = ? AND owner_id = ?').run(id, req.user.id);
  res.json({ ok: true });
});

// Orders (public submission + lookup, owner management)
app.post('/api/orders', (req, res) => {
  const designId = req.body.designId ? Number(req.body.designId) : null;
  let designTitle = cleanString(req.body.designTitle, 140);
  let ownerId = null;
  let quotedPrice = null;

  if (designId && Number.isInteger(designId)) {
    const design = db.prepare('SELECT id, owner_id, title, price FROM designs WHERE id = ?').get(designId);
    if (!design) return res.status(404).json({ error: 'Selected design was not found.' });
    ownerId = design.owner_id;
    designTitle = design.title;
    quotedPrice = Number(design.price);
  } else {
    const firstOwner = db.prepare('SELECT id FROM users ORDER BY id ASC LIMIT 1').get();
    if (!firstOwner) {
      return res.status(400).json({ error: 'No studio owner account exists on this server yet.' });
    }
    ownerId = firstOwner.id;
    designTitle = designTitle || 'Custom Tailoring Request';
  }

  const customerName = cleanString(req.body.customerName, 100);
  const customerPhone = cleanString(req.body.customerPhone, 40);
  const customerEmail = cleanString(req.body.customerEmail, 160).toLowerCase();
  const measurements = cleanString(req.body.measurements, 1000);
  const fabricNotes = cleanString(req.body.fabricNotes, 1000);
  const preferredDate = cleanString(req.body.preferredDate, 40);

  if (!customerName || !customerPhone) {
    return res.status(400).json({ error: 'Customer name and phone number are required.' });
  }

  const orderCode = `TS-${crypto.randomBytes(3).toString('hex').toUpperCase()}`;
  const now = Date.now();

  const info = db
    .prepare(
      `INSERT INTO orders
        (order_code, owner_id, design_id, design_title, customer_name, customer_phone, customer_email,
         measurements, fabric_notes, preferred_date, quoted_price, status, owner_note, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'pending', '', ?, ?)`
    )
    .run(
      orderCode,
      ownerId,
      designId && Number.isInteger(designId) ? designId : null,
      designTitle,
      customerName,
      customerPhone,
      customerEmail,
      measurements,
      fabricNotes,
      preferredDate,
      quotedPrice,
      now,
      now
    );

  const created = db.prepare('SELECT * FROM orders WHERE id = ?').get(info.lastInsertRowid);
  res.status(201).json({ order: serializeOrder(created) });
});

app.get('/api/orders/lookup', (req, res) => {
  const contact = cleanString(req.query.contact, 160).toLowerCase();
  if (contact.length < 4) {
    return res.status(400).json({ error: 'Enter your phone number or email to look up orders.' });
  }
  const rows = db
    .prepare(
      `SELECT id, order_code, owner_id, design_id, design_title, customer_name, '' AS customer_phone,
              '' AS customer_email, measurements, fabric_notes, preferred_date, quoted_price,
              status, owner_note, created_at, updated_at
       FROM orders
       WHERE LOWER(customer_email) = ? OR LOWER(customer_phone) = ? OR UPPER(order_code) = UPPER(?)
       ORDER BY created_at DESC
       LIMIT 30`
    )
    .all(contact, contact, contact);
  res.json({ orders: rows.map(serializeOrder) });
});

app.get('/api/orders', requireAuth, (req, res) => {
  const statusFilter = cleanString(req.query.status, 30).toLowerCase();
  const conditions = ['owner_id = ?'];
  const params = [req.user.id];

  if (statusFilter === 'active') {
    conditions.push("status IN ('accepted', 'in_progress', 'ready')");
  } else if (statusFilter && statusFilter !== 'all' && VALID_STATUSES.has(statusFilter)) {
    conditions.push('status = ?');
    params.push(statusFilter);
  }

  const rows = db
    .prepare(`SELECT * FROM orders WHERE ${conditions.join(' AND ')} ORDER BY updated_at DESC`)
    .all(...params);

  const countRows = db
    .prepare('SELECT status, COUNT(*) AS cnt FROM orders WHERE owner_id = ? GROUP BY status')
    .all(req.user.id);

  const counts = {
    all: 0,
    pending: 0,
    accepted: 0,
    in_progress: 0,
    ready: 0,
    completed: 0,
    rejected: 0,
  };
  for (const r of countRows) {
    if (r.status in counts) counts[r.status] = r.cnt;
    counts.all += r.cnt;
  }

  res.json({
    orders: rows.map(serializeOrder),
    counts,
  });
});

app.patch('/api/orders/:id/status', requireAuth, (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return res.status(400).json({ error: 'Invalid order ID.' });

  const existing = db.prepare('SELECT * FROM orders WHERE id = ?').get(id);
  if (!existing) return res.status(404).json({ error: 'Order not found.' });
  if (existing.owner_id !== req.user.id) {
    return res.status(403).json({ error: 'You do not have permission to update this order.' });
  }

  const status = cleanString(req.body.status, 30).toLowerCase();
  if (!VALID_STATUSES.has(status)) {
    return res.status(400).json({ error: 'Invalid order status.' });
  }

  const ownerNote = req.body.ownerNote !== undefined
    ? cleanString(req.body.ownerNote, 600)
    : existing.owner_note;
  const quotedPrice = req.body.quotedPrice !== undefined && req.body.quotedPrice !== null
    ? Number(req.body.quotedPrice)
    : existing.quoted_price;

  if (quotedPrice !== null && (!Number.isFinite(quotedPrice) || quotedPrice < 0)) {
    return res.status(400).json({ error: 'Quoted price must be a non-negative number.' });
  }

  db.prepare(
    'UPDATE orders SET status = ?, owner_note = ?, quoted_price = ?, updated_at = ? WHERE id = ? AND owner_id = ?'
  ).run(status, ownerNote, quotedPrice, Date.now(), id, req.user.id);

  const updated = db.prepare('SELECT * FROM orders WHERE id = ?').get(id);
  res.json({ order: serializeOrder(updated) });
});

app.delete('/api/orders/:id', requireAuth, (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return res.status(400).json({ error: 'Invalid order ID.' });

  const existing = db.prepare('SELECT * FROM orders WHERE id = ?').get(id);
  if (!existing) return res.status(404).json({ error: 'Order not found.' });
  if (existing.owner_id !== req.user.id) {
    return res.status(403).json({ error: 'You do not have permission to delete this order.' });
  }

  db.prepare('DELETE FROM orders WHERE id = ? AND owner_id = ?').run(id, req.user.id);
  res.json({ ok: true });
});

// Error handler (including Multer limits/mime errors)
app.use((err, _req, res, _next) => {
  if (err instanceof multer.MulterError) {
    return res.status(400).json({ error: err.message });
  }
  if (err && err.message && err.message.includes('images are allowed')) {
    return res.status(400).json({ error: err.message });
  }
  console.error(err);
  res.status(500).json({ error: 'Unexpected server error.' });
});

app.listen(PORT, () => {
  console.log(`Tailor Shop server listening on http://localhost:${PORT}`);
});
