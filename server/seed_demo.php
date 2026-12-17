<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

$key = (string)($_GET['key'] ?? '');
if (!hash_equals(SETUP_KEY, $key)) {
    http_response_code(403);
    echo 'Forbidden.';
    exit;
}
header('Content-Type: text/html; charset=utf-8');

$pdo = db();
$names = ['آرمین', 'سارا', 'مهدی', 'نگار', 'رضا', 'آیدا', 'پارسا', 'هستی', 'امیرحسین', 'مهسا', 'کیان', 'نازنین', 'سینا', 'الهام', 'بردیا', 'ترانه', 'یاسین', 'رها', 'آرش', 'شیدا', 'مانی', 'لیانا', 'پویا', 'درسا'];
$plans = $pdo->query('SELECT * FROM plans WHERE is_active = 1')->fetchAll();
$resolutions = ['480p', '720p', '1080p', '1440p', '4K'];
$eventNames = ['app_open', 'project_created', 'export_started', 'effect_applied', 'ai_enhance', 'background_removed', 'photo_exported'];
$created = 0;
$pdo->beginTransaction();
try {
    $pdo->exec('DELETE FROM users WHERE is_demo = 1');
    $pdo->exec('DELETE FROM download_clicks WHERE is_demo = 1');
    $insertUser = $pdo->prepare('INSERT INTO users (public_id, device_id, token_hash, display_name, email, locale, platform, store, app_version, is_demo, created_at, last_seen_at) VALUES (?, ?, ?, ?, ?, ?, "android", ?, ?, 1, ?, ?)');
    $insertSub = $pdo->prepare("INSERT INTO subscriptions (user_id, plan_id, store, status, starts_at, expires_at, is_demo, created_at) VALUES (?, ?, ?, 'active', ?, ?, 1, ?)");
    $insertExport = $pdo->prepare('INSERT INTO exports (user_id, project_type, format, resolution, duration_ms, file_size_bytes, status, app_version, is_demo, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?)');
    $insertEvent = $pdo->prepare('INSERT INTO events (user_id, name, metadata, is_demo, created_at) VALUES (?, ?, ?, 1, ?)');
    $insertClick = $pdo->prepare('INSERT INTO download_clicks (store, plan_code, ip_hash, user_agent, is_demo, created_at) VALUES (?, ?, ?, ?, 1, ?)');

    for ($i = 0; $i < 24; $i++) {
        $daysAgo = random_int(0, 13);
        $createdAt = date('Y-m-d H:i:s', strtotime("-$daysAgo days " . random_int(8, 23) . ':00:00'));
        $lastSeen = date('Y-m-d H:i:s', strtotime('-' . random_int(0, min($daysAgo, 4)) . ' days ' . random_int(9, 23) . ':00:00'));
        $public = vsprintf('%s%s-%s-%s-%s-%s%s%s', str_split(bin2hex(random_bytes(16)), 4));
        $device = 'demo-' . bin2hex(random_bytes(9));
        $insertUser->execute([
            $public, $device, hash('sha256', 'demo-token-' . $device), $names[$i],
            'demo' . ($i + 1) . '@motionx.local', $i % 4 === 0 ? 'en' : 'fa',
            $i % 3 === 0 ? 'bazaar' : 'myket', '0.2.' . random_int(0, 4),
            $createdAt, $lastSeen,
        ]);
        $userId = (int)$pdo->lastInsertId();
        $created++;
        if ($plans && $i < 11) {
            $plan = $plans[$i % count($plans)];
            $isAnnual = $plan['period'] === 'annual';
            $startDaysAgo = $isAnnual ? random_int(20, 165) : random_int(1, 24);
            $start = date('Y-m-d H:i:s', strtotime('-' . $startDaysAgo . ' days'));
            $expires = date('Y-m-d H:i:s', strtotime('+' . ($isAnnual ? random_int(190, 330) : random_int(5, 45)) . ' days'));
            $insertSub->execute([$userId, (int)$plan['id'], $i % 3 === 0 ? 'bazaar' : 'myket', $start, $expires, $start]);
        }
        $exportCount = random_int(0, 9);
        for ($j = 0; $j < $exportCount; $j++) {
            $status = random_int(0, 9) === 0 ? 'failed' : 'success';
            $insertExport->execute([
                $userId, $i % 5 === 0 ? 'photo' : 'video', $i % 5 === 0 ? 'jpg' : 'mp4',
                $resolutions[random_int(0, count($resolutions) - 1)],
                random_int(4, 180) * 1000, random_int(2, 90) * 1024 * 1024,
                $status, '0.2.' . random_int(0, 4),
                date('Y-m-d H:i:s', strtotime("-$daysAgo days " . random_int(0, 23) . ':00:00')),
            ]);
        }
        for ($j = 0; $j < random_int(4, 16); $j++) {
            $insertEvent->execute([
                $userId, $eventNames[random_int(0, count($eventNames) - 1)],
                json_encode(['screen' => 'editor', 'demo' => true], JSON_UNESCAPED_UNICODE),
                date('Y-m-d H:i:s', strtotime("-$daysAgo days " . random_int(0, 23) . ':00:00')),
            ]);
        }
    }
    for ($i = 0; $i < 45; $i++) {
        $insertClick->execute([
            $i % 3 === 0 ? 'bazaar' : 'myket',
            $plans ? $plans[$i % count($plans)]['code'] : null,
            hash('sha256', 'demo-ip-' . $i),
            'Mozilla/5.0 (Linux; Android 14) MotionX Demo',
            date('Y-m-d H:i:s', strtotime('-' . random_int(0, 13) . ' days ' . random_int(0, 23) . ':00:00')),
        ]);
    }
    set_setting('demo_mode', '1');
    $pdo->commit();
    echo '<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8"><body style="font-family:system-ui;background:#080a10;color:#eef;padding:40px"><div style="max-width:680px;margin:auto;background:#11151f;border:1px solid #262d3c;border-radius:16px;padding:28px"><h1>Demo data seeded</h1><p>۲۴ کاربر نمونه، اشتراک‌ها، خروجی‌ها، رویدادها و کلیک‌های دانلود ساخته شد.</p><p>برای حذف: <code>admin/settings.php</code> → «حذف داده‌های نمونه».</p><p><a style="color:#22d3ee" href="' . htmlspecialchars(url('admin/login.php')) . '">ورود به پنل</a></p></div></body></html>';
} catch (Throwable $e) {
    $pdo->rollBack();
    http_response_code(500);
    echo 'Seed failed: ' . htmlspecialchars($e->getMessage());
}
