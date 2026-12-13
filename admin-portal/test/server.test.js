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
  } finally {
    await close();
  }
});
