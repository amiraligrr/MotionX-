<?php
declare(strict_types=1);
require_once __DIR__ . '/../../includes/bootstrap.php';

function admin_icon(string $name): string
{
    $icons = [
        'dashboard' => '<rect x="3" y="3" width="7" height="9" rx="2" stroke="currentColor" stroke-width="1.6"/><rect x="14" y="3" width="7" height="5" rx="2" stroke="currentColor" stroke-width="1.6"/><rect x="14" y="12" width="7" height="9" rx="2" stroke="currentColor" stroke-width="1.6"/><rect x="3" y="16" width="7" height="5" rx="2" stroke="currentColor" stroke-width="1.6"/>',
        'users' => '<circle cx="9" cy="8" r="3.2" stroke="currentColor" stroke-width="1.6"/><path d="M2.8 20c.5-3.6 3-5.4 6.2-5.4s5.7 1.8 6.2 5.4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/><path d="M16 5.5a3 3 0 0 1 0 5.7M17 14.8c2.4.4 3.9 2 4.2 4.4" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/>',
        'plans' => '<rect x="3" y="5" width="18" height="14" rx="3" stroke="currentColor" stroke-width="1.6"/><path d="M3 10h18M7 15h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/>',
        'stores' => '<path d="M4 9h16l-1 11H5L4 9Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><path d="M8 9V7a4 4 0 0 1 8 0v2" stroke="currentColor" stroke-width="1.6"/>',
        'exports' => '<path d="M12 3v12m0 0 4-4m-4 4-4-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/><path d="M4 17v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/>',
        'settings' => '<circle cx="12" cy="12" r="3" stroke="currentColor" stroke-width="1.6"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.9l.1.1-2.8 2.8-.1-.1a1.7 1.7 0 0 0-1.9-.3 1.7 1.7 0 0 0-1 1.6v.2h-4v-.2a1.7 1.7 0 0 0-1-1.6 1.7 1.7 0 0 0-1.9.3l-.1.1L4.2 17l.1-.1a1.7 1.7 0 0 0 .3-1.9 1.7 1.7 0 0 0-1.6-1H2.8v-4H3a1.7 1.7 0 0 0 1.6-1 1.7 1.7 0 0 0-.3-1.9L4.2 7 7 4.2l.1.1A1.7 1.7 0 0 0 9 4.6a1.7 1.7 0 0 0 1-1.6v-.2h4V3a1.7 1.7 0 0 0 1 1.6 1.7 1.7 0 0 0 1.9-.3l.1-.1L19.8 7l-.1.1a1.7 1.7 0 0 0-.3 1.9 1.7 1.7 0 0 0 1.6 1h.2v4H21a1.7 1.7 0 0 0-1.6 1Z" stroke="currentColor" stroke-width="1.3" stroke-linejoin="round"/>',
        'account' => '<circle cx="12" cy="8" r="3.5" stroke="currentColor" stroke-width="1.6"/><path d="M5 21c.5-4.2 3.2-6 7-6s6.5 1.8 7 6" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/>',
        'external' => '<path d="M14 4h6v6M20 4l-8 8" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/><path d="M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/>',
        'logout' => '<path d="M10 4H5a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h5M15 8l4 4-4 4M19 12H9" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/>',
        'menu' => '<path d="M4 7h16M4 12h16M4 17h16" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
        'arrow' => '<path d="M5 12h14M13 6l6 6-6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
        'revenue' => '<path d="M4 19V5M4 19h16" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"/><path d="m7 15 3.4-3.4 2.8 2.6L18 9" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/><circle cx="18" cy="9" r="1.6" fill="currentColor"/>',
        'revenue_alt' => '<circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="1.6"/><path d="M12 7v10M15 9.6c-.6-1-1.7-1.6-3-1.6-1.7 0-3 1-3 2.3 0 1.4 1.1 1.9 3 2.3 1.9.4 3 1 3 2.4 0 1.3-1.3 2.3-3 2.3-1.4 0-2.6-.6-3.2-1.7" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/>',
    ];
    return '<svg viewBox="0 0 24 24" fill="none" aria-hidden="true">' . ($icons[$name] ?? $icons['dashboard']) . '</svg>';
}

function admin_header(string $title, string $active): void
{
    $admin = admin_user();
    $demoCount = 0;
    try {
        $demoCount = (int)db()->query('SELECT COUNT(*) FROM users WHERE is_demo = 1')->fetchColumn();
    } catch (Throwable $e) {}
    ?>
<!doctype html>
<html lang="fa" dir="rtl">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#06070b">
    <title><?= e($title) ?> · MotionX Admin</title>
    <link rel="icon" href="<?= e(asset('img/favicon.ico')) ?>" sizes="any">
    <link rel="icon" type="image/png" sizes="32x32" href="<?= e(asset('img/favicon-32.png')) ?>">
    <link rel="apple-touch-icon" href="<?= e(asset('img/apple-touch-icon.png')) ?>">
    <link rel="preload" href="<?= e(asset('fonts/vazirmatn.ttf')) ?>" as="font" type="font/ttf" crossorigin>
    <link rel="preload" href="<?= e(asset('fonts/space-grotesk.ttf')) ?>" as="font" type="font/ttf" crossorigin>
    <link rel="stylesheet" href="<?= e(asset('css/admin.css')) ?>?v=2">
</head>
<body>
<div class="admin-shell">
    <aside class="admin-sidebar" data-sidebar>
        <a class="admin-brand" href="index.php">
            <span class="admin-brand-row"><img class="admin-brand-icon" src="<?= e(asset('img/icon-192.png')) ?>" alt="" width="34" height="34"><span class="brand-mark">MOTION<span>X</span></span></span>
            <span class="admin-brand-sub">ADMIN STUDIO</span>
        </a>
        <nav class="admin-nav">
            <a class="<?= $active === 'dashboard' ? 'active' : '' ?>" href="index.php"><?= admin_icon('dashboard') ?><span>داشبورد</span></a>
            <a class="<?= $active === 'revenue' ? 'active' : '' ?>" href="revenue.php"><?= admin_icon('revenue') ?><span>درآمد و اشتراک‌ها</span></a>
            <a class="<?= $active === 'users' ? 'active' : '' ?>" href="users.php"><?= admin_icon('users') ?><span>کاربران</span></a>
            <a class="<?= $active === 'plans' ? 'active' : '' ?>" href="plans.php"><?= admin_icon('plans') ?><span>پلن‌ها</span></a>
            <a class="<?= $active === 'stores' ? 'active' : '' ?>" href="stores.php"><?= admin_icon('stores') ?><span>فروشگاه‌ها</span></a>
            <a class="<?= $active === 'exports' ? 'active' : '' ?>" href="exports.php"><?= admin_icon('exports') ?><span>خروجی‌ها</span></a>
            <a class="<?= $active === 'settings' ? 'active' : '' ?>" href="settings.php"><?= admin_icon('settings') ?><span>تنظیمات سایت</span></a>
            <a class="<?= $active === 'account' ? 'active' : '' ?>" href="account.php"><?= admin_icon('account') ?><span>حساب ادمین</span></a>
        </nav>
        <div class="admin-sidebar-foot">
            <a href="<?= e(url()) ?>" target="_blank" rel="noopener"><?= admin_icon('external') ?><span>مشاهده سایت</span></a>
            <a href="logout.php"><?= admin_icon('logout') ?><span>خروج</span></a>
        </div>
    </aside>
    <div class="admin-main">
        <header class="admin-topbar">
            <button class="admin-menu-btn" type="button" data-sidebar-toggle aria-label="منو"><?= admin_icon('menu') ?></button>
            <div>
                <h1><?= e($title) ?></h1>
                <p><?= e(jdate(date('Y-m-d H:i:s'))) ?></p>
            </div>
            <div class="admin-user">
                <span class="admin-avatar"><?= e(mb_substr($admin['name'] ?? 'A', 0, 1)) ?></span>
                <span><?= e($admin['name'] ?? 'Admin') ?><small><?= e($admin['role'] ?? '') ?></small></span>
            </div>
        </header>
        <?php if ($demoCount > 0): ?>
            <div class="demo-banner">
                <span class="demo-dot"></span>
                <span>این داشبورد شامل <strong><?= e(fa_number((string)$demoCount)) ?></strong> کاربر نمونه است. برای حذف داده‌های نمونه به <a href="settings.php">تنظیمات</a> برو.</span>
            </div>
        <?php endif; ?>
        <?php foreach (take_flashes() as $flash): ?>
            <div class="flash flash-<?= e($flash['type']) ?>"><?= e($flash['message']) ?></div>
        <?php endforeach; ?>
        <main class="admin-content">
<?php
}

function admin_footer(): void
{
    ?>
        </main>
        <footer class="admin-footer">
            <span>MotionX Admin · founded by Amiraligrr, for everyone, everywhere</span>
            <span>v1.0</span>
        </footer>
    </div>
</div>
<script src="<?= e(asset('js/admin.js')) ?>?v=2" defer></script>
<?php if (!empty($GLOBALS['ADMIN_CHARTS'])): ?>
<script src="<?= e(asset('vendor/chart.umd.min.js')) ?>"></script>
<script><?= $GLOBALS['ADMIN_CHARTS'] ?></script>
<?php endif; ?>
</body>
</html>
<?php
}
