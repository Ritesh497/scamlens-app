'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { createApp } = require('../server');

async function startTestServer(extraOpts = {}) {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'scamlens-admin-test-'));
  const storePath = path.join(tmpDir, 'store.json');
  const server = createApp({ storePath, adminPasscode: '', appIngestKey: '', ...extraOpts });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  return {
    baseUrl: `http://127.0.0.1:${port}`,
    close: async () => {
      await new Promise((resolve) => server.close(resolve));
      fs.rmSync(tmpDir, { recursive: true, force: true });
    }
  };
}

test('admin claim, login, email+mobile-only sync, and app update control', async () => {
  const { baseUrl, close } = await startTestServer();
  try {
    // 1. Check initial auth status
    const statusRes = await fetch(`${baseUrl}/api/admin/auth-status`);
    assert.equal(statusRes.status, 200);
    const statusJson = await statusRes.json();
    assert.equal(statusJson.configured, false);

    // 2. Sync user contact from Android app (include an extra unexpected field to prove it is stripped)
    const syncRes = await fetch(`${baseUrl}/api/users/sync`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        email: 'Alice@Example.com',
        mobile: '+91 98765 43210',
        scanHistory: ['should_never_be_stored']
      })
    });
    assert.equal(syncRes.status, 200);

    // 3. Verify unauthenticated access to /api/admin/users is rejected
    const unauthUsers = await fetch(`${baseUrl}/api/admin/users`);
    assert.equal(unauthUsers.status, 401);

    // 4. Claim admin passcode on first run
    const claimRes = await fetch(`${baseUrl}/api/admin/claim`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ passcode: 'StrongPass123!' })
    });
    assert.equal(claimRes.status, 200);
    const { token } = await claimRes.json();
    assert.ok(token);

    // 5. Fetch users as admin and verify strictly only email + mobile metadata is stored
    const usersRes = await fetch(`${baseUrl}/api/admin/users`, {
      headers: { Authorization: `Bearer ${token}` }
    });
    assert.equal(usersRes.status, 200);
    const usersJson = await usersRes.json();
    assert.equal(usersJson.total, 1);
    assert.equal(usersJson.users[0].email, 'alice@example.com');
    assert.equal(usersJson.users[0].mobile, '+919876543210');
    assert.equal(usersJson.users[0].scanHistory, undefined);

    // 6. Publish a new app update config as admin
    const updateRes = await fetch(`${baseUrl}/api/admin/app-config`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`
      },
      body: JSON.stringify({
        latestVersionCode: 2,
        latestVersionName: '1.1.0',
        updateTitle: 'ScamLens v1.1 Ready',
        updateNotes: 'Improved UPI & APK phishing detection.',
        updateUrl: 'https://example.com/download/v1.1.0',
        forceUpdate: false
      })
    });
    assert.equal(updateRes.status, 200);

    // 7. Android app polls GET /api/app-config
    const cfgRes = await fetch(`${baseUrl}/api/app-config`);
    assert.equal(cfgRes.status, 200);
    const cfgJson = await cfgRes.json();
    assert.equal(cfgJson.latestVersionCode, 2);
    assert.equal(cfgJson.latestVersionName, '1.1.0');
    assert.equal(cfgJson.updateUrl, 'https://example.com/download/v1.1.0');

    // 8. Verify live health endpoint reports running status & aggregate metrics without PII
    const healthRes = await fetch(`${baseUrl}/api/health`);
    assert.equal(healthRes.status, 200);
    const healthJson = await healthRes.json();
    assert.equal(healthJson.ok, true);
    assert.equal(healthJson.status, 'RUNNING');
    assert.equal(healthJson.syncedUsersCount, 1);
    assert.equal(healthJson.latestVersionCode, 2);
    assert.equal(healthJson.latestVersionName, '1.1.0');
    assert.ok(typeof healthJson.lastSyncAt === 'string');
    assert.equal(healthJson.users, undefined);

    // 9. Lookup linked email by mobile number (handles +91 vs 10-digit formatting)
    const lookupHitRes = await fetch(`${baseUrl}/api/users/lookup-email-by-mobile`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ mobile: '9876543210' })
    });
    assert.equal(lookupHitRes.status, 200);
    const lookupHitJson = await lookupHitRes.json();
    assert.equal(lookupHitJson.found, true);
    assert.equal(lookupHitJson.email, 'alice@example.com');

    const lookupMissRes = await fetch(`${baseUrl}/api/users/lookup-email-by-mobile`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ mobile: '+91 9000000000' })
    });
    assert.equal(lookupMissRes.status, 200);
    const lookupMissJson = await lookupMissRes.json();
    assert.equal(lookupMissJson.found, false);
    assert.equal(lookupMissJson.email, null);
  } finally {
    await close();
  }
});
