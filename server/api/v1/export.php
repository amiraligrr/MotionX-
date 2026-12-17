<?php
declare(strict_types=1);
require_once __DIR__ . '/api_bootstrap.php';

if (!is_post()) {
    api_fail('POST required.', 405, 'method_not_allowed');
}
$user = api_user();
$input = json_input();
$projectType = in_array(($input['project_type'] ?? 'video'), ['video', 'photo', 'design'], true) ? (string)$input['project_type'] : 'video';
$format = mb_substr((string)($input['format'] ?? 'mp4'), 0, 20);
$resolution = mb_substr((string)($input['resolution'] ?? ''), 0, 20);
$durationMs = max(0, (int)($input['duration_ms'] ?? 0));
$fileSize = max(0, (int)($input['file_size_bytes'] ?? 0));
$status = in_array(($input['status'] ?? 'success'), ['success', 'failed', 'cancelled'], true) ? (string)$input['status'] : 'success';
$errorCode = mb_substr((string)($input['error_code'] ?? ''), 0, 80);
$appVersion = mb_substr((string)($input['app_version'] ?? ''), 0, 30);

$stmt = db()->prepare('INSERT INTO exports (user_id, project_type, format, resolution, duration_ms, file_size_bytes, status, error_code, app_version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)');
$stmt->execute([(int)$user['id'], $projectType, $format, $resolution ?: null, $durationMs, $fileSize, $status, $errorCode ?: null, $appVersion ?: null]);
json_out(['ok' => true, 'id' => (int)db()->lastInsertId()], 201);
