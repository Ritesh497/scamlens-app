# ScamLens Private Admin Website & Backend

A lightweight, zero-dependency Node.js server and web dashboard that:
1. Receives **only Email ID and Mobile Number** when users log into the ScamLens Android app (`POST /api/users/sync`).
2. Serves your **App Update Configuration** (`GET /api/app-config`) so you can release new app updates directly from the web dashboard.

---

## Quick Start (Local Testing)

```bash
cd admin-portal
npm start
```

- Open `http://localhost:4000` in your browser.
- On first launch, set your private **Admin Passcode** (or pre-configure `ADMIN_PASSCODE` in `.env`).
- In the Android Emulator, ScamLens already points to `http://10.0.2.2:4000` by default.
- On a physical phone on the same Wi-Fi, set `http://<YOUR_PC_LAN_IP>:4000` or deploy to HTTPS (Render / Railway / VPS) and enter that URL in the ScamLens Login screen or **You → Admin Website Connection**.

---

## Deploying to Production (HTTPS)

1. Host the `admin-portal/` folder on any Node 18+ host (Render, Railway, Fly.io, or your own VPS behind Nginx/Caddy HTTPS).
2. Set environment variables:
   - `PORT=4000` (or platform default)
   - `ADMIN_PASSCODE=<strong-passcode>`
   - `APP_INGEST_KEY=<optional-secret>` (if set, add the exact same key to `APP_INGEST_KEY` in AI Studio Secrets before building the APK)
3. Update `ADMIN_API_BASE_URL` in AI Studio Secrets (or inside the app's **You** tab) to your live `https://...` domain.

---

## API Reference

- `POST /api/users/sync` — Body: `{ "email": "...", "mobile": "..." }`. Stores strictly Email + Mobile.
- `GET /api/app-config` — Public JSON used by ScamLens (`latestVersionCode`, `latestVersionName`, `updateTitle`, `updateNotes`, `updateUrl`, `forceUpdate`).
- `GET /api/admin/users` — Bearer-protected list of synced Email + Mobile contacts.
- `PUT /api/admin/app-config` — Bearer-protected endpoint to publish a new app update version & URL.
