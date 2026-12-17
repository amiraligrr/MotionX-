<?php
declare(strict_types=1);
require_once __DIR__ . '/api_bootstrap.php';

$plans = [];
foreach (public_plans() as $plan) {
    $plans[] = [
        'code' => $plan['code'],
        'period' => $plan['period'],
        'title_fa' => $plan['title_fa'],
        'title_en' => $plan['title_en'],
        'price_toman' => (int)$plan['price_toman'],
        'product_id' => null,
        'is_active' => (int)$plan['is_active'] === 1,
    ];
}
$stores = [];
foreach (public_stores() as $key => $store) {
    $stores[$key] = [
        'label_fa' => $store['label_fa'],
        'label_en' => $store['label_en'],
        'url' => (string)$store['url'],
        'active' => (int)$store['is_active'] === 1 && trim((string)$store['url']) !== '',
    ];
}
json_out([
    'ok' => true,
    'app' => [
        'name' => 'MotionX',
        'min_android' => 26,
        'min_version' => setting('min_app_version', '0.1.0'),
        'latest_version' => setting('latest_app_version', '0.1.0'),
        'announcement_fa' => setting('announcement_fa'),
        'announcement_en' => setting('announcement_en'),
    ],
    'plans' => $plans,
    'stores' => $stores,
    'features' => [
        'remote_ai' => setting('feature_remote_ai', '0') === '1',
        'captions' => setting('feature_captions', '0') === '1',
        'studio_3d' => true,
        'motion_blur' => true,
        'glb_import' => true,
        'gltf_import' => true,
    ],
]);
