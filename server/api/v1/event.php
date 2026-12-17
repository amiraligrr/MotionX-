<?php
declare(strict_types=1);
require_once __DIR__ . '/api_bootstrap.php';

if (!is_post()) {
    api_fail('POST required.', 405, 'method_not_allowed');
}
$user = api_user();
$input = json_input();
$name = mb_substr(trim((string)($input['name'] ?? '')), 0, 80);
if ($name === '') {
    api_fail('Event name is required.', 422, 'invalid_event');
}
$metadata = $input['metadata'] ?? null;
$metadataJson = null;
if ($metadata !== null) {
    $encoded = json_encode($metadata, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    if ($encoded !== false && strlen($encoded) <= 6000) {
        $metadataJson = $encoded;
    }
}
$stmt = db()->prepare('INSERT INTO events (user_id, name, metadata) VALUES (?, ?, ?)');
$stmt->execute([(int)$user['id'], $name, $metadataJson]);
json_out(['ok' => true], 201);
