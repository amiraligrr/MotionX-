<?php
declare(strict_types=1);
require_once __DIR__ . '/../../includes/bootstrap.php';

header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Headers: Content-Type, Authorization, X-Api-Token');
header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
if (strtoupper($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'OPTIONS') {
    http_response_code(204);
    exit;
}

function api_fail(string $message, int $status = 400, string $code = 'bad_request'): never
{
    json_out(['ok' => false, 'error' => ['code' => $code, 'message' => $message]], $status);
}

function bearer_token(): string
{
    // Shared hosts may strip the Authorization header in CGI/FPM. The Android client
    // sends X-Api-Token as a reliable fallback; query/JSON token is accepted for tools.
    $custom = trim((string)($_SERVER['HTTP_X_API_TOKEN'] ?? ''));
    if ($custom !== '') {
        return $custom;
    }
    $queryToken = trim((string)($_GET['token'] ?? ''));
    if ($queryToken !== '') {
        return $queryToken;
    }
    $header = '';
    if (function_exists('getallheaders')) {
        foreach (getallheaders() as $key => $value) {
            if (strtolower((string)$key) === 'authorization') {
                $header = (string)$value;
                break;
            }
        }
    }
    if ($header === '') {
        $header = (string)($_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? '');
    }
    if (preg_match('/Bearer\s+(.+)/i', $header, $matches)) {
        return trim($matches[1]);
    }
    $input = json_input();
    return trim((string)($input['token'] ?? ''));
}

function api_user(): array
{
    $token = bearer_token();
    if ($token === '' || strlen($token) < 24) {
        api_fail('Missing API token.', 401, 'unauthorized');
    }
    $stmt = db()->prepare('SELECT * FROM users WHERE token_hash = ? LIMIT 1');
    $stmt->execute([hash('sha256', $token)]);
    $user = $stmt->fetch();
    if (!$user) {
        api_fail('Invalid API token.', 401, 'unauthorized');
    }
    if ((int)$user['is_blocked'] === 1) {
        api_fail('This device is blocked.', 403, 'blocked');
    }
    db()->prepare('UPDATE users SET last_seen_at = NOW() WHERE id = ?')->execute([(int)$user['id']]);
    return $user;
}

function uuid_v4(): string
{
    $data = random_bytes(16);
    $data[6] = chr((ord($data[6]) & 0x0f) | 0x40);
    $data[8] = chr((ord($data[8]) & 0x3f) | 0x80);
    return vsprintf('%s%s-%s-%s-%s-%s%s%s', str_split(bin2hex($data), 4));
}

function subscription_payload(array $user): array
{
    $sub = active_subscription((int)$user['id']);
    if (!$sub) {
        return [
            'premium' => false,
            'status' => 'free',
            'plan' => null,
            'store' => null,
            'expires_at' => null,
            'is_grace' => false,
        ];
    }
    return [
        'premium' => true,
        'status' => $sub['status'],
        'plan' => [
            'code' => $sub['plan_code'],
            'title_fa' => $sub['title_fa'],
            'title_en' => $sub['title_en'],
            'period' => $sub['period'],
        ],
        'store' => $sub['store'],
        'expires_at' => $sub['expires_at'],
        'is_grace' => $sub['status'] === 'grace',
    ];
}
