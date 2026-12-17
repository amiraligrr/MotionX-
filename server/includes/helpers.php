<?php
declare(strict_types=1);

function e(?string $value): string
{
    return htmlspecialchars((string)$value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

function url(string $path = ''): string
{
    return rtrim(APP_URL, '/') . '/' . ltrim($path, '/');
}

function asset(string $path): string
{
    return url('assets/' . ltrim($path, '/'));
}

function redirect(string $path): never
{
    header('Location: ' . $path, true, 302);
    exit;
}

function is_post(): bool
{
    return strtoupper($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'POST';
}

function post(string $key, string $default = ''): string
{
    $value = $_POST[$key] ?? $default;
    return is_string($value) ? trim($value) : $default;
}

function csrf_token(): string
{
    if (empty($_SESSION['csrf'])) {
        $_SESSION['csrf'] = bin2hex(random_bytes(24));
    }
    return $_SESSION['csrf'];
}

function csrf_field(): string
{
    return '<input type="hidden" name="_csrf" value="' . e(csrf_token()) . '">';
}

function require_csrf(): void
{
    $token = (string)($_POST['_csrf'] ?? '');
    if ($token === '' || !hash_equals((string)($_SESSION['csrf'] ?? ''), $token)) {
        http_response_code(419);
        echo 'Invalid CSRF token.';
        exit;
    }
}

function flash(string $type, string $message): void
{
    $_SESSION['flash'][] = ['type' => $type, 'message' => $message];
}

function take_flashes(): array
{
    $items = $_SESSION['flash'] ?? [];
    unset($_SESSION['flash']);
    return is_array($items) ? $items : [];
}

function setting(string $key, string $default = ''): string
{
    try {
        $stmt = db()->prepare('SELECT `value` FROM settings WHERE `key` = ? LIMIT 1');
        $stmt->execute([$key]);
        $value = $stmt->fetchColumn();
        return $value === false ? $default : (string)$value;
    } catch (Throwable $e) {
        return $default;
    }
}

function set_setting(string $key, string $value): void
{
    $stmt = db()->prepare('INSERT INTO settings (`key`, `value`) VALUES (?, ?) ON DUPLICATE KEY UPDATE `value` = VALUES(`value`)');
    $stmt->execute([$key, $value]);
}

function json_out(array $data, int $status = 200): never
{
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function json_input(): array
{
    $raw = file_get_contents('php://input') ?: '';
    $data = json_decode($raw, true);
    return is_array($data) ? $data : [];
}

function ip_hash(): string
{
    $ip = (string)($_SERVER['HTTP_CF_CONNECTING_IP'] ?? $_SERVER['REMOTE_ADDR'] ?? '');
    return hash('sha256', $ip . '|motionx');
}

function fa_number(int|float|string $number): string
{
    $number = (string)$number;
    return strtr($number, ['0' => '۰', '1' => '۱', '2' => '۲', '3' => '۳', '4' => '۴', '5' => '۵', '6' => '۶', '7' => '۷', '8' => '۸', '9' => '۹']);
}

function jdate(?string $date, string $format = 'Y/m/d H:i'): string
{
    if (!$date) {
        return '—';
    }
    try {
        $timestamp = strtotime($date);
        if ($timestamp === false) {
            return e($date);
        }
        if (class_exists('IntlDateFormatter')) {
            $fmt = new IntlDateFormatter(
                'fa_IR@calendar=persian',
                IntlDateFormatter::MEDIUM,
                IntlDateFormatter::SHORT,
                'Asia/Tehran',
                IntlDateFormatter::TRADITIONAL,
                'yyyy/MM/dd HH:mm'
            );
            $out = $fmt->format($timestamp);
            return $out !== false ? $out : date($format, $timestamp);
        }
        return date($format, $timestamp);
    } catch (Throwable $e) {
        return e($date);
    }
}

function money_toman(int $amount): string
{
    return number_format($amount, 0, '.', ',');
}

function plan_features(array $plan, string $lang): array
{
    $field = $lang === 'fa' ? 'features_fa' : 'features_en';
    $lines = preg_split('/\r\n|\r|\n/', (string)($plan[$field] ?? '')) ?: [];
    return array_values(array_filter(array_map('trim', $lines), static fn ($line) => $line !== ''));
}

function admin_user(): ?array
{
    if (empty($_SESSION['admin_id'])) {
        return null;
    }
    static $user = null;
    if ($user !== null) {
        return $user;
    }
    $stmt = db()->prepare('SELECT id, name, email, role, last_login_at FROM admins WHERE id = ? LIMIT 1');
    $stmt->execute([(int)$_SESSION['admin_id']]);
    $row = $stmt->fetch();
    $user = $row ?: null;
    return $user;
}

function require_admin(): void
{
    if (admin_user() === null) {
        redirect('login.php');
    }
}

function admin_login_attempt(string $email, bool $success): void
{
    $stmt = db()->prepare('INSERT INTO login_attempts (ip_hash, email, success, attempted_at) VALUES (?, ?, ?, NOW())');
    $stmt->execute([ip_hash(), mb_substr($email, 0, 190), $success ? 1 : 0]);
}

function admin_login_blocked(string $email): bool
{
    $stmt = db()->prepare(
        'SELECT COUNT(*) FROM login_attempts WHERE success = 0 AND attempted_at > (NOW() - INTERVAL 15 MINUTE) AND (ip_hash = ? OR email = ?)'
    );
    $stmt->execute([ip_hash(), $email]);
    return (int)$stmt->fetchColumn() >= 8;
}

function active_subscription(int $userId): ?array
{
    $stmt = db()->prepare(
        "SELECT s.*, p.code AS plan_code, p.title_fa, p.title_en, p.period
         FROM subscriptions s
         LEFT JOIN plans p ON p.id = s.plan_id
         WHERE s.user_id = ? AND s.status IN ('active','grace') AND s.expires_at > NOW()
         ORDER BY s.id DESC LIMIT 1"
    );
    $stmt->execute([$userId]);
    $row = $stmt->fetch();
    return $row ?: null;
}

function public_plans(): array
{
    return db()->query('SELECT * FROM plans WHERE is_active = 1 ORDER BY sort_order ASC, id ASC')->fetchAll();
}

function public_stores(): array
{
    $rows = db()->query('SELECT * FROM store_links ORDER BY sort_order ASC, id ASC')->fetchAll();
    $out = [];
    foreach ($rows as $row) {
        $out[$row['store']] = $row;
    }
    return $out;
}

function demo_mode(): bool
{
    return setting('demo_mode', '0') === '1';
}
