<?php
declare(strict_types=1);
require_once __DIR__ . '/api_bootstrap.php';

if (!is_post()) {
    api_fail('POST required.', 405, 'method_not_allowed');
}
$input = json_input();
$deviceId = trim((string)($input['device_id'] ?? ''));
$locale = strtolower(trim((string)($input['locale'] ?? 'fa')));
$platform = strtolower(trim((string)($input['platform'] ?? 'android')));
$store = strtolower(trim((string)($input['store'] ?? '')));
$appVersion = mb_substr(trim((string)($input['app_version'] ?? '')), 0, 30);
$displayName = mb_substr(trim((string)($input['display_name'] ?? '')), 0, 100);

if (strlen($deviceId) < 8 || strlen($deviceId) > 190) {
    api_fail('device_id must be 8–190 characters.', 422, 'invalid_device');
}
if (!in_array($locale, ['fa', 'en', 'system'], true)) {
    $locale = 'fa';
}
if (!in_array($store, ['myket', 'bazaar', ''], true)) {
    $store = '';
}

$pdo = db();
$token = bin2hex(random_bytes(32));
$tokenHash = hash('sha256', $token);
$stmt = $pdo->prepare('SELECT * FROM users WHERE device_id = ? LIMIT 1');
$stmt->execute([$deviceId]);
$user = $stmt->fetch();
if ($user) {
    if ((int)$user['is_blocked'] === 1) {
        api_fail('This device is blocked.', 403, 'blocked');
    }
    $pdo->prepare('UPDATE users SET token_hash = ?, locale = ?, platform = ?, store = ?, app_version = ?, display_name = COALESCE(NULLIF(?, ""), display_name), last_seen_at = NOW() WHERE id = ?')
        ->execute([$tokenHash, $locale, $platform, $store ?: null, $appVersion ?: null, $displayName, (int)$user['id']]);
    $userId = (int)$user['id'];
} else {
    $publicId = uuid_v4();
    $stmt = $pdo->prepare('INSERT INTO users (public_id, device_id, token_hash, display_name, locale, platform, store, app_version, last_seen_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())');
    $stmt->execute([$publicId, $deviceId, $tokenHash, $displayName ?: null, $locale, $platform, $store ?: null, $appVersion ?: null]);
    $userId = (int)$pdo->lastInsertId();
}

$stmt = $pdo->prepare('SELECT * FROM users WHERE id = ? LIMIT 1');
$stmt->execute([$userId]);
$user = $stmt->fetch();
json_out([
    'ok' => true,
    'token' => $token,
    'user' => [
        'id' => $user['public_id'],
        'display_name' => $user['display_name'],
        'locale' => $user['locale'],
        'created_at' => $user['created_at'],
    ],
    'entitlement' => subscription_payload($user),
]);
