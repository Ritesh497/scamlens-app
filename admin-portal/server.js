'use strict';

const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

function loadDotEnv(envPath) {
  if (!fs.existsSync(envPath)) return;
  const lines = fs.readFileSync(envPath, 'utf8').split(/\r?\n/);
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#')) continue;
    const eqIndex = line.indexOf('=');
    if (eqIndex <= 0) continue;
    const key = line.slice(0, eqIndex).trim();
    let val = line.slice(eqIndex + 1).trim();
    if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
      val = val.slice(1, -1);
    }
    if (process.env[key] === undefined) {
      process.env[key] = val;
    }
  }
}

loadDotEnv(path.join(__dirname, '.env'));

const PUBLIC_DIR = path.resolve(__dirname, 'public');
const DEFAULT_STORE_PATH = path.resolve(__dirname, 'data', 'store.json');

const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

function defaultStoreData() {
  return {
    adminAuth: null,
    appConfig: {
      latestVersionCode: 1,
      latestVersionName: '1.0',
      updateTitle: 'ScamLens Update Available',
      updateNotes: 'New AI scam detection signatures, UPI checks & performance fixes.',
      updateUrl: 'https://example.com/scamlens-update',
      forceUpdate: false,
      updatedAt: new Date().toISOString()
    },
    users: [],
    verdictNotifications: [],
    loginEvents: []
  };
}

function createApp(options = {}) {
  const storePath = path.resolve(options.storePath || process.env.STORE_PATH || DEFAULT_STORE_PATH);
  const storeDir = path.dirname(storePath);
  const getEnvAdminPasscode = () => (options.adminPasscode ?? process.env.ADMIN_PASSCODE ?? '').trim();
  const getEnvIngestKey = () => (options.appIngestKey ?? process.env.APP_INGEST_KEY ?? '').trim();
  const getEnvLoginWebhookSecret = () => (options.loginWebhookSecret ?? process.env.WEBSITE_LOGIN_INGEST_SECRET ?? '').trim();

  const sessions = new Map(); // token -> { expiresAt }
  const loginAttempts = new Map(); // ip -> { count, resetAt }
  const SESSION_TTL_MS = 12 * 60 * 60 * 1000;
  const startedAt = Date.now();

  function ensureStore() {
    if (!fs.existsSync(storeDir)) {
      fs.mkdirSync(storeDir, { recursive: true });
    }
    if (!fs.existsSync(storePath)) {
      writeStore(defaultStoreData());
    }
  }

  function readStore() {
    ensureStore();
    try {
      const raw = fs.readFileSync(storePath, 'utf8');
      const parsed = JSON.parse(raw);
      return {
        adminAuth: parsed.adminAuth || null,
        appConfig: { ...defaultStoreData().appConfig, ...(parsed.appConfig || {}) },
        users: Array.isArray(parsed.users) ? parsed.users : [],
        verdictNotifications: Array.isArray(parsed.verdictNotifications) ? parsed.verdictNotifications : [],
        loginEvents: Array.isArray(parsed.loginEvents) ? parsed.loginEvents : []
      };
    } catch {
      const fallback = defaultStoreData();
      writeStore(fallback);
      return fallback;
    }
  }

  function writeStore(data) {
    if (!fs.existsSync(storeDir)) {
      fs.mkdirSync(storeDir, { recursive: true });
    }
    const tmpPath = `${storePath}.${process.pid}.${Date.now()}.tmp`;
    fs.writeFileSync(tmpPath, JSON.stringify(data, null, 2), 'utf8');
    fs.renameSync(tmpPath, storePath);
  }

  function hashPasscode(passcode, saltHex) {
    const salt = saltHex || crypto.randomBytes(16).toString('hex');
    const derived = crypto.scryptSync(passcode, salt, 64).toString('hex');
    return { salt, hash: derived };
  }

  function timingSafeEqualStr(a, b) {
    const bufA = Buffer.from(String(a), 'utf8');
    const bufB = Buffer.from(String(b), 'utf8');
    if (bufA.length !== bufB.length) return false;
    return crypto.timingSafeEqual(bufA, bufB);
  }

  function verifyAdminPasscode(candidate, store) {
    const envPass = getEnvAdminPasscode();
    if (envPass) {
      const hashA = crypto.createHash('sha256').update(candidate).digest();
      const hashB = crypto.createHash('sha256').update(envPass).digest();
      return crypto.timingSafeEqual(hashA, hashB);
    }
    if (!store.adminAuth || !store.adminAuth.salt || !store.adminAuth.hash) {
      return false;
    }
    const { hash } = hashPasscode(candidate, store.adminAuth.salt);
    return timingSafeEqualStr(hash, store.adminAuth.hash);
  }

  function issueToken() {
    const now = Date.now();
    for (const [k, v] of sessions.entries()) {
      if (v.expiresAt <= now) sessions.delete(k);
    }
    const token = crypto.randomBytes(32).toString('hex');
    sessions.set(token, { expiresAt: now + SESSION_TTL_MS });
    return token;
  }

  function extractBearerToken(req) {
    const header = req.headers['authorization'] || '';
    if (!header.startsWith('Bearer ')) return null;
    const token = header.slice(7).trim();
    return token || null;
  }

  function isAuthenticated(req) {
    const candidate = extractBearerToken(req);
    if (!candidate) return false;
    const now = Date.now();
    for (const [storedToken, session] of sessions.entries()) {
      if (session.expiresAt <= now) {
        sessions.delete(storedToken);
        continue;
      }
      if (timingSafeEqualStr(candidate, storedToken)) {
        return true;
      }
    }
    return false;
  }

  function setSecurityHeaders(res) {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('X-Frame-Options', 'DENY');
    res.setHeader('Referrer-Policy', 'no-referrer');
    res.setHeader(
      'Content-Security-Policy',
      "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; frame-ancestors 'none';"
    );
  }

  function sendJson(res, statusCode, payload) {
    setSecurityHeaders(res);
    res.statusCode = statusCode;
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    res.setHeader('Cache-Control', 'no-store');
    res.end(JSON.stringify(payload));
  }

  function readJsonBody(req, maxBytes = 16 * 1024) {
    return new Promise((resolve, reject) => {
      let size = 0;
      const chunks = [];
      req.on('data', (chunk) => {
        size += chunk.length;
        if (size > maxBytes) {
          reject(Object.assign(new Error('Payload too large'), { statusCode: 413 }));
          req.destroy();
          return;
        }
        chunks.push(chunk);
      });
      req.on('end', () => {
        const text = Buffer.concat(chunks).toString('utf8').trim();
        if (!text) {
          resolve({});
          return;
        }
        try {
          const parsed = JSON.parse(text);
          if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
            reject(Object.assign(new Error('Expected JSON object'), { statusCode: 400 }));
            return;
          }
          resolve(parsed);
        } catch {
          reject(Object.assign(new Error('Invalid JSON payload'), { statusCode: 400 }));
        }
      });
      req.on('error', (err) => reject(err));
    });
  }

  function checkRateLimit(req) {
    const ip = req.socket?.remoteAddress || 'unknown';
    const now = Date.now();
    const record = loginAttempts.get(ip);
    if (!record || record.resetAt <= now) {
      loginAttempts.set(ip, { count: 1, resetAt: now + 15 * 60 * 1000 });
      return true;
    }
    record.count += 1;
    return record.count <= 12;
  }

  function normalizeEmail(raw) {
    if (typeof raw !== 'string') return null;
    const cleaned = raw.trim().toLowerCase();
    if (!cleaned || cleaned.length > 120 || !EMAIL_REGEX.test(cleaned)) return null;
    return cleaned;
  }

  function normalizeMobile(raw) {
    if (typeof raw !== 'string') return null;
    const trimmed = raw.trim();
    const digitsOnly = trimmed.replace(/\D/g, '');
    if (digitsOnly.length < 10 || digitsOnly.length > 15) return null;
    return trimmed.startsWith('+') ? `+${digitsOnly}` : digitsOnly;
  }

  function validateHttpUrl(raw) {
    if (typeof raw !== 'string') return null;
    const trimmed = raw.trim();
    if (!trimmed || trimmed.length > 500) return null;
    try {
      const parsed = new URL(trimmed);
      if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') return null;
      return parsed.toString();
    } catch {
      return null;
    }
  }

  function serveStatic(req, res, pathname) {
    const relPath = pathname === '/' ? 'index.html' : pathname.replace(/^\/+/, '');
    const resolved = path.resolve(PUBLIC_DIR, relPath);
    if (resolved !== PUBLIC_DIR && !resolved.startsWith(PUBLIC_DIR + path.sep)) {
      sendJson(res, 403, { error: 'Forbidden' });
      return;
    }
    if (!fs.existsSync(resolved) || fs.statSync(resolved).isDirectory()) {
      sendJson(res, 404, { error: 'Not found' });
      return;
    }
    const ext = path.extname(resolved).toLowerCase();
    const mime =
      ext === '.html'
        ? 'text/html; charset=utf-8'
        : ext === '.css'
          ? 'text/css; charset=utf-8'
          : ext === '.js'
            ? 'application/javascript; charset=utf-8'
            : 'application/octet-stream';
    setSecurityHeaders(res);
    res.statusCode = 200;
    res.setHeader('Content-Type', mime);
    res.end(fs.readFileSync(resolved));
  }

  const server = http.createServer(async (req, res) => {
    try {
      const parsedUrl = new URL(req.url || '/', 'http://localhost');
      const pathname = parsedUrl.pathname;
      const method = (req.method || 'GET').toUpperCase();

      if (method === 'GET' && pathname === '/api/health') {
        const store = readStore();
        const latestSync = store.users.reduce((latest, u) => {
          const ts = String(u.lastLoginAt || '');
          return ts > latest ? ts : latest;
        }, '');
        sendJson(res, 200, {
          ok: true,
          service: 'scamlens-admin-portal',
          status: 'RUNNING',
          uptimeSeconds: Math.floor((Date.now() - startedAt) / 1000),
          startedAt: new Date(startedAt).toISOString(),
          syncedUsersCount: store.users.length,
          loginEventsCount: (store.loginEvents || []).length,
          lastSyncAt: latestSync || null,
          latestVersionCode: store.appConfig.latestVersionCode,
          latestVersionName: store.appConfig.latestVersionName
        });
        return;
      }

      // 1. Public Android App Sync Endpoint — Strictly Email + Mobile ONLY
      if (method === 'POST' && pathname === '/api/users/sync') {
        const expectedIngest = getEnvIngestKey();
        if (expectedIngest) {
          const provided = String(req.headers['x-app-ingest-key'] || '').trim();
          if (!timingSafeEqualStr(provided, expectedIngest)) {
            sendJson(res, 401, { error: 'Invalid app ingest key' });
            return;
          }
        }

        const body = await readJsonBody(req);
        const email = normalizeEmail(body.email);
        const mobile = normalizeMobile(body.mobile);
        if (!email) {
          sendJson(res, 400, { error: 'Valid email is required' });
          return;
        }
        if (!mobile) {
          sendJson(res, 400, { error: 'Valid 10 to 15 digit mobile number is required' });
          return;
        }

        const now = new Date().toISOString();
        const store = readStore();
        const existingIndex = store.users.findIndex((u) => u.email === email);
        if (existingIndex >= 0) {
          const existing = store.users[existingIndex];
          store.users[existingIndex] = {
            id: existing.id,
            email,
            mobile,
            firstSeenAt: existing.firstSeenAt,
            lastLoginAt: now,
            loginCount: (existing.loginCount || 1) + 1
          };
        } else {
          const id = crypto.createHash('sha256').update(email).digest('hex').slice(0, 16);
          store.users.push({
            id: `usr_${id}`,
            email,
            mobile,
            firstSeenAt: now,
            lastLoginAt: now,
            loginCount: 1
          });
        }
        writeStore(store);
        sendJson(res, 200, {
          ok: true,
          syncedAt: now,
          welcomeMessage: 'आपने ScamLens में साइन इन किया है। आपकी डिजिटल सुरक्षा के लिए धन्यवाद! — by Ritesh Technology'
        });
        return;
      }

      // 1b. Lookup linked Email ID by exact normalized mobile number (never lists other users)
      if (method === 'POST' && pathname === '/api/users/lookup-email-by-mobile') {
        const expectedIngest = getEnvIngestKey();
        if (expectedIngest) {
          const provided = String(req.headers['x-app-ingest-key'] || '').trim();
          if (!timingSafeEqualStr(provided, expectedIngest)) {
            sendJson(res, 401, { error: 'Invalid app ingest key' });
            return;
          }
        }

        const body = await readJsonBody(req);
        const mobile = normalizeMobile(body.mobile);
        if (!mobile) {
          sendJson(res, 400, { error: 'Valid 10 to 15 digit mobile number is required' });
          return;
        }

        const targetDigits = mobile.replace(/\D/g, '');
        const targetTail10 = targetDigits.slice(-10);
        const store = readStore();
        const matches = store.users.filter((u) => {
          const uDigits = String(u.mobile || '').replace(/\D/g, '');
          if (!uDigits) return false;
          return uDigits === targetDigits || (targetTail10.length === 10 && uDigits.slice(-10) === targetTail10);
        });
        matches.sort((a, b) => String(b.lastLoginAt || '').localeCompare(String(a.lastLoginAt || '')));
        const matched = matches[0];
        sendJson(res, 200, {
          found: Boolean(matched && matched.email),
          email: matched ? matched.email : null
        });
        return;
      }

      // 1c. Scan Verdict Notification Delivery Hook (ScamLens by Ritesh Technology)
      if (method === 'POST' && pathname === '/api/notifications/verdict') {
        const expectedIngest = getEnvIngestKey();
        if (expectedIngest) {
          const provided = String(req.headers['x-app-ingest-key'] || '').trim();
          if (!timingSafeEqualStr(provided, expectedIngest)) {
            sendJson(res, 401, { error: 'Invalid app ingest key' });
            return;
          }
        }

        const body = await readJsonBody(req);
        const email = normalizeEmail(body.email);
        const mobile = normalizeMobile(body.mobile);
        if (!email && !mobile) {
          sendJson(res, 400, { error: 'At least a valid email or mobile number is required' });
          return;
        }
        const verdict = typeof body.verdict === 'string' ? body.verdict.trim().slice(0, 40) : 'COMPLETED';
        const category = typeof body.category === 'string' ? body.category.trim().slice(0, 24) : 'SCAN';
        const riskScore = Number.isFinite(Number(body.riskScore))
          ? Math.max(0, Math.min(100, Math.round(Number(body.riskScore))))
          : 0;
        const summary = typeof body.summary === 'string' ? body.summary.trim().slice(0, 400) : '';
        const deliveredAt = new Date().toISOString();

        const store = readStore();
        const entry = {
          id: `ntf_${crypto.randomBytes(6).toString('hex')}`,
          senderBrand: 'ScamLens by Ritesh Technology',
          email: email || null,
          mobile: mobile || null,
          category,
          verdict,
          riskScore,
          summary,
          deliveredAt
        };
        store.verdictNotifications = [entry, ...(store.verdictNotifications || [])].slice(0, 200);
        writeStore(store);

        sendJson(res, 200, {
          ok: true,
          notificationId: entry.id,
          senderBrand: entry.senderBrand,
          deliveredAt,
          notificationMessage: `ScamLens by Ritesh Technology: आपकी ${category} जाँच पूरी हुई — निर्णय: ${verdict} (Risk ${riskScore}/100)। ${summary}`
        });
        return;
      }

      // 1d. Dynamic Website Event Sync Endpoint — login, connection_test, sms_consent, sms_alert_summary
      if (method === 'POST' && pathname === '/api/login-events') {
        const expectedSecret = getEnvLoginWebhookSecret();
        const expectedIngest = getEnvIngestKey();
        if (expectedSecret) {
          const bearer = extractBearerToken(req) || '';
          if (!timingSafeEqualStr(bearer, expectedSecret)) {
            sendJson(res, 401, { error: 'Unauthorized login webhook signature' });
            return;
          }
        } else if (expectedIngest) {
          const provided = String(req.headers['x-app-ingest-key'] || '').trim();
          if (!timingSafeEqualStr(provided, expectedIngest)) {
            sendJson(res, 401, { error: 'Invalid app ingest key' });
            return;
          }
        }

        const body = await readJsonBody(req);
        const allowedEventTypes = new Set(['login', 'connection_test', 'sms_consent', 'sms_alert_summary']);
        const rawEventType = typeof body.eventType === 'string' ? body.eventType.trim() : 'login';
        const eventType = allowedEventTypes.has(rawEventType) ? rawEventType : 'login';
        const userId = typeof body.userId === 'string' ? body.userId.trim().slice(0, 128) : '';
        const authMethod = typeof body.authMethod === 'string' && body.authMethod.trim()
          ? body.authMethod.trim().slice(0, 32)
          : eventType;
        const timestamp = typeof body.timestamp === 'string' ? body.timestamp.trim().slice(0, 64) : new Date().toISOString();
        if (!userId || !authMethod) {
          sendJson(res, 400, { error: 'userId and authMethod are required' });
          return;
        }

        const store = readStore();
        const eventRecord = {
          id: `lgn_${crypto.randomBytes(6).toString('hex')}`,
          eventType,
          userId,
          authMethod,
          timestamp,
          receivedAt: new Date().toISOString(),
          ...(eventType === 'sms_consent' ? { smsAllowed: Boolean(body.smsAllowed) } : {}),
          ...(eventType === 'sms_alert_summary' ? {
            senderIdentity: 'ScamLens by Ritesh Technology',
            category: typeof body.category === 'string' ? body.category.trim().slice(0, 24) : 'SCAN',
            verdict: typeof body.verdict === 'string' ? body.verdict.trim().slice(0, 40) : 'COMPLETED',
            riskScore: Number.isFinite(Number(body.riskScore)) ? Math.max(0, Math.min(100, Math.round(Number(body.riskScore)))) : 0
          } : {})
        };
        store.loginEvents = [eventRecord, ...(store.loginEvents || [])].slice(0, 200);
        writeStore(store);

        sendJson(res, 200, { ok: true, id: eventRecord.id, eventType });
        return;
      }

      // 2. Public Android App Update Config Endpoint
      if (method === 'GET' && pathname === '/api/app-config') {
        const store = readStore();
        sendJson(res, 200, store.appConfig);
        return;
      }

      // 3. Admin Auth Status
      if (method === 'GET' && pathname === '/api/admin/auth-status') {
        const store = readStore();
        const envPass = getEnvAdminPasscode();
        if (envPass) {
          sendJson(res, 200, { configured: true, mode: 'env' });
        } else if (store.adminAuth && store.adminAuth.hash) {
          sendJson(res, 200, { configured: true, mode: 'claimed' });
        } else {
          sendJson(res, 200, { configured: false, mode: 'unclaimed' });
        }
        return;
      }

      // 4. First-run Admin Passcode Claim (only if ADMIN_PASSCODE unset and not yet claimed)
      if (method === 'POST' && pathname === '/api/admin/claim') {
        const store = readStore();
        if (getEnvAdminPasscode() || (store.adminAuth && store.adminAuth.hash)) {
          sendJson(res, 409, { error: 'Admin passcode is already configured' });
          return;
        }
        const body = await readJsonBody(req);
        const passcode = typeof body.passcode === 'string' ? body.passcode.trim() : '';
        if (passcode.length < 8 || passcode.length > 128) {
          sendJson(res, 400, { error: 'Passcode must be 8 to 128 characters' });
          return;
        }
        store.adminAuth = hashPasscode(passcode);
        writeStore(store);
        const token = issueToken();
        sendJson(res, 200, { ok: true, token });
        return;
      }

      // 5. Admin Login
      if (method === 'POST' && pathname === '/api/admin/login') {
        if (!checkRateLimit(req)) {
          sendJson(res, 429, { error: 'Too many login attempts. Please wait and try again.' });
          return;
        }
        const store = readStore();
        if (!getEnvAdminPasscode() && (!store.adminAuth || !store.adminAuth.hash)) {
          sendJson(res, 409, { error: 'Admin passcode not configured yet' });
          return;
        }
        const body = await readJsonBody(req);
        const passcode = typeof body.passcode === 'string' ? body.passcode.trim() : '';
        if (!passcode || !verifyAdminPasscode(passcode, store)) {
          sendJson(res, 401, { error: 'Invalid admin passcode' });
          return;
        }
        const token = issueToken();
        sendJson(res, 200, { ok: true, token });
        return;
      }

      // 6. Admin Logout
      if (method === 'POST' && pathname === '/api/admin/logout') {
        const token = extractBearerToken(req);
        if (token) sessions.delete(token);
        sendJson(res, 200, { ok: true });
        return;
      }

      // 7. Protected Admin Users List (strictly Email + Mobile + timestamps)
      if (method === 'GET' && pathname === '/api/admin/users') {
        if (!isAuthenticated(req)) {
          sendJson(res, 401, { error: 'Unauthorized' });
          return;
        }
        const store = readStore();
        const sorted = [...store.users].sort((a, b) =>
          String(b.lastLoginAt || '').localeCompare(String(a.lastLoginAt || ''))
        );
        sendJson(res, 200, {
          total: sorted.length,
          users: sorted.map((u) => ({
            id: u.id,
            email: u.email,
            mobile: u.mobile,
            firstSeenAt: u.firstSeenAt,
            lastLoginAt: u.lastLoginAt,
            loginCount: u.loginCount || 1
          }))
        });
        return;
      }

      // 8. Protected Admin Delete User Record
      if (method === 'DELETE' && pathname.startsWith('/api/admin/users/')) {
        if (!isAuthenticated(req)) {
          sendJson(res, 401, { error: 'Unauthorized' });
          return;
        }
        const targetId = decodeURIComponent(pathname.slice('/api/admin/users/'.length));
        const store = readStore();
        const before = store.users.length;
        store.users = store.users.filter((u) => u.id !== targetId);
        if (store.users.length === before) {
          sendJson(res, 404, { error: 'User not found' });
          return;
        }
        writeStore(store);
        sendJson(res, 200, { ok: true });
        return;
      }

      // 9. Protected Admin App Update Control
      if (method === 'PUT' && pathname === '/api/admin/app-config') {
        if (!isAuthenticated(req)) {
          sendJson(res, 401, { error: 'Unauthorized' });
          return;
        }
        const body = await readJsonBody(req);
        const versionCode = Number(body.latestVersionCode);
        if (!Number.isInteger(versionCode) || versionCode < 1 || versionCode > 999999) {
          sendJson(res, 400, { error: 'latestVersionCode must be an integer between 1 and 999999' });
          return;
        }
        const versionName = typeof body.latestVersionName === 'string' ? body.latestVersionName.trim() : '';
        if (!versionName || versionName.length > 32) {
          sendJson(res, 400, { error: 'latestVersionName is required (max 32 chars)' });
          return;
        }
        const updateTitle = typeof body.updateTitle === 'string' ? body.updateTitle.trim().slice(0, 80) : 'ScamLens Update Available';
        const updateNotes = typeof body.updateNotes === 'string' ? body.updateNotes.trim().slice(0, 400) : '';
        const updateUrl = validateHttpUrl(body.updateUrl);
        if (!updateUrl) {
          sendJson(res, 400, { error: 'updateUrl must be a valid http:// or https:// URL' });
          return;
        }
        const forceUpdate = Boolean(body.forceUpdate);

        const store = readStore();
        store.appConfig = {
          latestVersionCode: versionCode,
          latestVersionName: versionName,
          updateTitle: updateTitle || 'ScamLens Update Available',
          updateNotes: updateNotes || 'Security and stability improvements.',
          updateUrl,
          forceUpdate,
          updatedAt: new Date().toISOString()
        };
        writeStore(store);
        sendJson(res, 200, { ok: true, appConfig: store.appConfig });
        return;
      }

      if (method === 'GET' && !pathname.startsWith('/api/')) {
        serveStatic(req, res, pathname);
        return;
      }

      sendJson(res, 404, { error: 'Endpoint not found' });
    } catch (err) {
      const status = err.statusCode || 500;
      sendJson(res, status, { error: status === 500 ? 'Internal server error' : err.message });
    }
  });

  return server;
}

if (require.main === module) {
  const port = Number(process.env.PORT || 4000);
  const server = createApp();
  server.listen(port, '0.0.0.0', () => {
    console.log(`ScamLens Admin Portal running on http://0.0.0.0:${port}`);
  });
}

module.exports = { createApp };
