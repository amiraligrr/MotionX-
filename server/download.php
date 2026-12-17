<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

$storeKey = strtolower((string)($_GET['store'] ?? ''));
$planCode = trim((string)($_GET['plan'] ?? ''));
if (!in_array($storeKey, ['myket', 'bazaar'], true)) {
    redirect(url());
}

$stmt = db()->prepare('SELECT * FROM store_links WHERE store = ? LIMIT 1');
$stmt->execute([$storeKey]);
$store = $stmt->fetch();
if (!$store || (string)$store['is_active'] !== '1') {
    redirect(url('#download'));
}
$target = trim((string)$store['url']);
$scheme = strtolower((string)parse_url($target, PHP_URL_SCHEME));
if (!in_array($scheme, ['http', 'https'], true)) {
    redirect(url('#download'));
}

try {
    $stmt = db()->prepare(
        'INSERT INTO download_clicks (store, plan_code, ip_hash, user_agent, referrer, created_at) VALUES (?, ?, ?, ?, ?, NOW())'
    );
    $stmt->execute([
        $storeKey,
        mb_substr($planCode, 0, 40),
        ip_hash(),
        mb_substr((string)($_SERVER['HTTP_USER_AGENT'] ?? ''), 0, 255),
        mb_substr((string)($_SERVER['HTTP_REFERER'] ?? ''), 0, 255),
    ]);
} catch (Throwable $e) {
    // A failed analytics insert must never block a legitimate download.
}

header('Cache-Control: no-store');
redirect($target);
