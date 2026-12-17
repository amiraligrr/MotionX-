# MotionX Server — Landing, Admin and API

A PHP 8.2+/MariaDB application designed for the existing MotionX shared host
(`motionx.amiraligrr.ir`). It has no build step and deploys over FTP.

## What is included

- Bilingual (fa/en) animated landing page with dark/light themes and responsive layout.
- Store links and subscription prices from the database, editable in the admin panel.
- Admin login with password hashing, CSRF protection and failed-login throttling.
- Dashboard with user/export/download/subscription charts (Chart.js, local asset).
- User management: search, detail, grant premium, cancel subscription, block device.
- Plans, store links, exports and site-content management.
- Android API: device registration, entitlement lookup, export/event telemetry.
- Optional demo data seeder, clearly marked and removable from Settings.

## Deploy

1. Create `includes/config.php` from `includes/config.example.php` and set the real DB
   credentials, `APP_URL`, `SETUP_KEY`, and the first admin credentials.
2. Upload the `server/` contents to the subdomain document root over FTP.
3. Open `https://motionx.amiraligrr.ir/setup.php?key=YOUR_SETUP_KEY` once.
4. Delete `setup.php` from the server (and `seed_demo.php` if used).
5. Log in at `/admin/login.php` and change the admin password.
6. Set the official Myket/Bazaar URLs in **فروشگاه‌ها** and activate them.

Never commit `includes/config.php`, `pass.txt`, keystores, tokens or FTP credentials.

## API (v1)

Base: `https://motionx.amiraligrr.ir/api/v1/`

- `POST register.php` — `{device_id, locale, platform, store, app_version}` → token + entitlement.
- `GET entitlement.php` — `X-Api-Token: <token>` (or `Authorization: Bearer`) → premium state.
- `POST export.php` — `X-Api-Token` + `{project_type, format, resolution, duration_ms, file_size_bytes, status}`.
- `POST event.php` — `X-Api-Token` + `{name, metadata}`.
- `GET config.php` — public plans, stores, app version/feature flags.

The app token is random 64-hex; only its SHA-256 hash is stored. Blocked devices receive
403 from all authenticated endpoints.

## Security notes

- PDO prepared statements, `password_hash`, CSRF on every admin mutation, session
  regeneration on login, login throttling (8 failures / 15 minutes).
- `includes/` and `database/` are blocked by `.htaccess`; directory listing is off.
- All secrets stay in server config/environment. The repo contains only examples.
- Store purchase verification is intentionally **not faked**. Until server-side store
  verification is implemented, premium is granted by the store integration/admin action,
  and the admin panel is the authoritative manual override.

## Server requirements

PHP 8.2+ with PDO MySQL, mbstring, json, intl (recommended), sessions; MariaDB 10.3+.
Current host verified: PHP 8.5.13, MariaDB 10.3.39.


## 2026 update: 3D landing content, SEO and revenue analytics

- Landing page now has a full bilingual 3D Studio section (capabilities, 4-step workflow, formats/licensing), new feature cards, use cases, 8-question FAQ, updated hero/phone mockup and new app icon/favicon/OG image.
- SEO: canonical + hreflang (fa/en/x-default), Open Graph/Twitter cards, JSON-LD Organization/WebSite/MobileApplication/FAQPage, `sitemap.xml`, `robots.txt`, `manifest.webmanifest` and cache headers in `.htaccess`.
- Shared icon/brand assets: `assets/img/icon-*.png`, `favicon.ico`, `favicon-32.png`, `apple-touch-icon.png`, `og-image.png`.
- Admin: new **درآمد و اشتراک‌ها** page (`admin/revenue.php`) plus dashboard KPI cards/chart. Revenue is derived from active non-demo paid store subscriptions (myket/bazaar with a priced plan); annual plans are divided by 12 for MRR. Admin grants, free users and demo rows are excluded (demo active subscriptions are reported separately). No payment-gateway ledger exists yet, so these are contracted current-revenue figures, not bank settlement data. Shared logic lives in `admin/includes/revenue.php`.
- Temporary upgrade helper for already-deployed databases (updates site title/tagline/announcement settings and plan feature lists) was run once and removed; `setup.php` contains the same defaults for fresh installs.
