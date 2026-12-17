<?php
declare(strict_types=1);
require_once __DIR__ . '/api_bootstrap.php';

$user = api_user();
json_out([
    'ok' => true,
    'entitlement' => subscription_payload($user),
]);
