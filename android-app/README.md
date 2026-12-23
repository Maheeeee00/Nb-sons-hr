# NB Sons Tracker (Android)

Field-staff location app for the NB Sons HR system. Staff sign in with their HR
username/password, and the app sends their location to the HR server in the
background (even when the app is closed), during work hours, about every 15
minutes.

## How it talks to the server
Uses the token API on the HR server (`server/app.py`):
- `POST /api/app/login`  → `{username, password, device}` returns `{token, interval_minutes, work_start, work_end, track_all_day, name}`
- `POST /api/app/ping`   → `Authorization: Bearer <token>`, form `lat,lng,accuracy,battery`
- `POST /api/app/offduty`→ `Authorization: Bearer <token>`
- `GET  /api/app/config` → current interval / work hours

Only accounts with the **Share own location** permission can sign in.

## Server settings (optional)
The interval and work hours come from the server settings table, so you can
change them without rebuilding the app:
- `track_interval_min` (default 15)
- `track_work_start` (default "09:00")
- `track_work_end` (default "18:00")
- `track_all_day` ("1" to track around the clock)

## Build
GitHub Actions (`.github/workflows/android.yml`) builds a debug APK on every
push to `android-app/`. Download it from the workflow run's **Artifacts**
(`NB-Sons-Tracker-APK`) and sideload it onto phones.

Local: `cd android-app && gradle assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`

## Notes
- Needs Google Play Services (FusedLocationProvider) — standard on almost all phones.
- The server address is entered at sign-in, so point it at the VPS (or the
  ngrok link for testing) — no rebuild needed to change servers.
- Background location requires the user to choose **Allow all the time**.
