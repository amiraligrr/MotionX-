<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

$key = (string)($_GET['key'] ?? '');
if (!hash_equals(SETUP_KEY, $key)) {
    http_response_code(403);
    header('Content-Type: text/plain; charset=utf-8');
    echo 'Forbidden.';
    exit;
}

header('Content-Type: text/html; charset=utf-8');
$log = [];
$error = null;

try {
    $pdo = db();
    $statements = [
        "CREATE TABLE IF NOT EXISTS admins (id INT UNSIGNED NOT NULL AUTO_INCREMENT, username VARCHAR(60) NOT NULL, name VARCHAR(100) NOT NULL, email VARCHAR(190) NOT NULL, password_hash VARCHAR(255) NOT NULL, role ENUM('owner','admin') NOT NULL DEFAULT 'admin', last_login_at DATETIME NULL, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), UNIQUE KEY uniq_admin_username (username), UNIQUE KEY uniq_admin_email (email)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS users (id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, public_id CHAR(36) NOT NULL, device_id VARCHAR(191) NOT NULL, token_hash CHAR(64) NOT NULL, display_name VARCHAR(100) NULL, email VARCHAR(190) NULL, locale VARCHAR(10) NOT NULL DEFAULT 'fa', platform VARCHAR(30) NOT NULL DEFAULT 'android', store VARCHAR(20) NULL, app_version VARCHAR(30) NULL, is_blocked TINYINT(1) NOT NULL DEFAULT 0, is_demo TINYINT(1) NOT NULL DEFAULT 0, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, last_seen_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), UNIQUE KEY uniq_user_public (public_id), UNIQUE KEY uniq_user_device (device_id), KEY idx_users_created (created_at), KEY idx_users_last_seen (last_seen_at), KEY idx_users_demo (is_demo)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS plans (id INT UNSIGNED NOT NULL AUTO_INCREMENT, code VARCHAR(40) NOT NULL, period ENUM('monthly','annual') NOT NULL, title_fa VARCHAR(120) NOT NULL, title_en VARCHAR(120) NOT NULL, subtitle_fa VARCHAR(255) NOT NULL DEFAULT '', subtitle_en VARCHAR(255) NOT NULL DEFAULT '', price_toman INT UNSIGNED NOT NULL DEFAULT 0, compare_price_toman INT UNSIGNED NOT NULL DEFAULT 0, features_fa TEXT NULL, features_en TEXT NULL, is_active TINYINT(1) NOT NULL DEFAULT 1, sort_order INT NOT NULL DEFAULT 0, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (id), UNIQUE KEY uniq_plan_code (code)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS subscriptions (id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, user_id BIGINT UNSIGNED NOT NULL, plan_id INT UNSIGNED NULL, store ENUM('myket','bazaar','admin','none') NOT NULL DEFAULT 'none', status ENUM('active','grace','cancelled','expired') NOT NULL DEFAULT 'active', starts_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, expires_at DATETIME NOT NULL, purchase_token VARCHAR(255) NULL, granted_by INT UNSIGNED NULL, is_demo TINYINT(1) NOT NULL DEFAULT 0, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (id), KEY idx_sub_user (user_id), KEY idx_sub_status (status, expires_at), CONSTRAINT fk_sub_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE, CONSTRAINT fk_sub_plan FOREIGN KEY (plan_id) REFERENCES plans (id) ON DELETE SET NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS exports (id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, user_id BIGINT UNSIGNED NOT NULL, project_type VARCHAR(20) NOT NULL DEFAULT 'video', format VARCHAR(20) NOT NULL DEFAULT 'mp4', resolution VARCHAR(20) NULL, duration_ms BIGINT UNSIGNED NOT NULL DEFAULT 0, file_size_bytes BIGINT UNSIGNED NOT NULL DEFAULT 0, status ENUM('success','failed','cancelled') NOT NULL DEFAULT 'success', error_code VARCHAR(80) NULL, app_version VARCHAR(30) NULL, is_demo TINYINT(1) NOT NULL DEFAULT 0, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), KEY idx_exports_user (user_id), KEY idx_exports_created (created_at), CONSTRAINT fk_export_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS events (id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, user_id BIGINT UNSIGNED NOT NULL, name VARCHAR(80) NOT NULL, metadata JSON NULL, is_demo TINYINT(1) NOT NULL DEFAULT 0, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), KEY idx_events_user (user_id), KEY idx_events_name (name), KEY idx_events_created (created_at), CONSTRAINT fk_event_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS store_links (id INT UNSIGNED NOT NULL AUTO_INCREMENT, store VARCHAR(20) NOT NULL, label_fa VARCHAR(80) NOT NULL, label_en VARCHAR(80) NOT NULL, url VARCHAR(500) NOT NULL DEFAULT '', is_active TINYINT(1) NOT NULL DEFAULT 0, sort_order INT NOT NULL DEFAULT 0, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (id), UNIQUE KEY uniq_store (store)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS download_clicks (id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, store VARCHAR(20) NOT NULL, plan_code VARCHAR(40) NULL, ip_hash CHAR(64) NULL, user_agent VARCHAR(255) NULL, referrer VARCHAR(255) NULL, is_demo TINYINT(1) NOT NULL DEFAULT 0, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), KEY idx_downloads_store (store), KEY idx_downloads_created (created_at)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS settings (`key` VARCHAR(100) NOT NULL, `value` TEXT NULL, PRIMARY KEY (`key`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        "CREATE TABLE IF NOT EXISTS login_attempts (id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT, ip_hash CHAR(64) NOT NULL, email VARCHAR(190) NOT NULL, success TINYINT(1) NOT NULL DEFAULT 0, attempted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), KEY idx_login_ip (ip_hash, attempted_at)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
    ];
    foreach ($statements as $sql) {
        $pdo->exec($sql);
    }
    $log[] = 'Schema ready';

    $hash = password_hash(ADMIN_PASSWORD, PASSWORD_DEFAULT);
    $stmt = $pdo->prepare('INSERT INTO admins (username, name, email, password_hash, role) VALUES (?, ?, ?, ?, "owner") ON DUPLICATE KEY UPDATE name = VALUES(name), email = VALUES(email), password_hash = VALUES(password_hash), role = "owner"');
    $stmt->execute(['amiraligrr', ADMIN_NAME, ADMIN_EMAIL, $hash]);
    $log[] = 'Admin account ready: ' . ADMIN_EMAIL;

    $plans = [
        [
            'code' => 'monthly', 'period' => 'monthly',
            'title_fa' => 'اشتراک ماهانه', 'title_en' => 'Monthly Premium',
            'subtitle_fa' => 'برای پروژه‌های کوتاه و شروع سریع',
            'subtitle_en' => 'For short projects and a quick start',
            'price' => 79000, 'compare' => 0, 'sort' => 1,
            'features_fa' => "خروجی بدون واترمارک\nخروجی 4K و 1440p\nاستودیوی سه‌بعدی PBR و خروجی PNG/MP4\nهمه افکت‌ها، کی‌فریم‌ها و پریست‌ها\nسهمیه بیشتر AI\nبدون تبلیغات",
            'features_en' => "Watermark-free exports\n4K and 1440p export\nPBR 3D Studio with PNG/MP4 render\nAll effects, keyframes and presets\nHigher AI allowance\nNo ads",
        ],
        [
            'code' => 'annual', 'period' => 'annual',
            'title_fa' => 'اشتراک سالانه', 'title_en' => 'Annual Premium',
            'subtitle_fa' => 'بهترین ارزش برای خالق‌های حرفه‌ای',
            'subtitle_en' => 'The best value for professional creators',
            'price' => 690000, 'compare' => 948000, 'sort' => 2,
            'features_fa' => "همه مزایای اشتراک ماهانه\n۲ ماه صرفه‌جویی\nدسترسی زودهنگام به افکت‌های جدید\nپشتیبانی اولویت‌دار",
            'features_en' => "Everything in Monthly\nTwo months free\nEarly access to new effects\nPriority support",
        ],
    ];
    $stmt = $pdo->prepare('INSERT INTO plans (code, period, title_fa, title_en, subtitle_fa, subtitle_en, price_toman, compare_price_toman, features_fa, features_en, is_active, sort_order) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?) ON DUPLICATE KEY UPDATE title_fa = VALUES(title_fa), title_en = VALUES(title_en), subtitle_fa = VALUES(subtitle_fa), subtitle_en = VALUES(subtitle_en), features_fa = VALUES(features_fa), features_en = VALUES(features_en)');
    foreach ($plans as $plan) {
        $stmt->execute([$plan['code'], $plan['period'], $plan['title_fa'], $plan['title_en'], $plan['subtitle_fa'], $plan['subtitle_en'], $plan['price'], $plan['compare'], $plan['features_fa'], $plan['features_en'], $plan['sort']]);
    }
    $log[] = 'Subscription plans seeded';

    $stores = [
        ['myket', 'مایکت', 'Myket', 1],
        ['bazaar', 'بازار', 'Bazaar', 2],
    ];
    $stmt = $pdo->prepare('INSERT INTO store_links (store, label_fa, label_en, url, is_active, sort_order) VALUES (?, ?, ?, "", 0, ?) ON DUPLICATE KEY UPDATE label_fa = VALUES(label_fa), label_en = VALUES(label_en)');
    foreach ($stores as $store) {
        $stmt->execute([$store[0], $store[1], $store[2], $store[3]]);
    }
    $log[] = 'Store links ready (inactive until you add official URLs)';

    $settings = [
        'site_title_fa' => 'MotionX — استودیوی تدوین ویدیو، عکس و انیمیشن سه‌بعدی اندروید',
        'site_title_en' => 'MotionX — Android Video, Photo & 3D Animation Studio',
        'site_tagline_fa' => 'استودیوی حرفه‌ای موبایل: تدوین ویدیو، استودیوی سه‌بعدی PBR با ورود GLB/glTF، کی‌فریم برای همه پارامترها، موشن بلر چرخشی واقعی، افکت‌های GPU، هوش مصنوعی روی دستگاه و خروجی 4K — فارسی و راست‌به‌چپ.',
        'site_tagline_en' => 'A professional mobile studio: video editing, a PBR 3D studio with GLB/glTF import, per-parameter keyframes, genuine rotational motion blur, GPU effects, on-device AI and 4K export — with Persian RTL support.',
        'hero_title_fa' => '',
        'hero_title_en' => '',
        'hero_sub_fa' => '',
        'hero_sub_en' => '',
        'announcement_fa' => 'استودیوی سه‌بعدی MotionX آمد — رندر PBR، ورود GLB/glTF، کی‌فریم همه پارامترها و موشن بلر چرخشی واقعی.',
        'announcement_en' => 'MotionX 3D Studio is here — PBR rendering, GLB/glTF import, per-parameter keyframes and genuine rotational motion blur.',
        'support_email' => 'support@amiraligrr.ir',
        'github_url' => 'https://github.com/amiraligrr/MotionX-',
        'demo_mode' => '0',
    ];
    $stmt = $pdo->prepare('INSERT INTO settings (`key`, `value`) VALUES (?, ?) ON DUPLICATE KEY UPDATE `value` = `value`');
    foreach ($settings as $keyName => $value) {
        $stmt->execute([$keyName, $value]);
    }
    $log[] = 'Settings seeded';
} catch (Throwable $e) {
    $error = $e->getMessage();
}
?>
<!doctype html>
<html lang="fa" dir="rtl">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>MotionX setup</title>
<style>body{font-family:system-ui;background:#07080c;color:#eef;padding:40px;line-height:1.8}.box{max-width:720px;margin:auto;background:#11151f;border:1px solid #2a3040;border-radius:16px;padding:28px}.ok{color:#34d399}.err{color:#fb7185}code{background:#0a0d13;padding:2px 6px;border-radius:5px}a{color:#22d3ee}</style>
</head>
<body><div class="box">
<h1>MotionX server setup</h1>
<?php if ($error): ?><p class="err">Error: <?= htmlspecialchars($error) ?></p><?php else: ?>
    <ul><?php foreach ($log as $line): ?><li class="ok"><?= htmlspecialchars($line) ?></li><?php endforeach; ?></ul>
    <p><strong>Next:</strong> delete <code>setup.php</code> from the server, then open <a href="<?= htmlspecialchars(url('admin/login.php')) ?>">the admin panel</a>.</p>
    <p>Admin email: <code><?= htmlspecialchars(ADMIN_EMAIL) ?></code></p>
    <p>Admin password: the one in your server config (change it after login).</p>
<?php endif; ?>
</div></body></html>
