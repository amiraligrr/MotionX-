<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';

if (admin_user() !== null) {
    redirect('index.php');
}

$error = '';
$login = '';
if (is_post()) {
    require_csrf();
    $login = trim(post('login'));
    $loginKey = mb_strtolower($login);
    $password = (string)($_POST['password'] ?? '');
    if (admin_login_blocked($loginKey)) {
        $error = 'تلاش‌های ناموفق زیاد است. ۱۵ دقیقه دیگر دوباره امتحان کن.';
    } elseif ($login === '' || $password === '') {
        $error = 'نام کاربری و رمز عبور را وارد کن.';
    } else {
        $stmt = db()->prepare('SELECT * FROM admins WHERE username = ? OR email = ? LIMIT 1');
        $stmt->execute([$login, $login]);
        $admin = $stmt->fetch();
        if ($admin && password_verify($password, $admin['password_hash'])) {
            admin_login_attempt($loginKey, true);
            session_regenerate_id(true);
            $_SESSION['admin_id'] = (int)$admin['id'];
            db()->prepare('UPDATE admins SET last_login_at = NOW() WHERE id = ?')->execute([(int)$admin['id']]);
            flash('success', 'خوش برگشتی، ' . $admin['name'] . '.');
            redirect('index.php');
        }
        admin_login_attempt($loginKey, false);
        $error = 'نام کاربری یا رمز عبور درست نیست.';
    }
}
?>
<!doctype html>
<html lang="fa" dir="rtl">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#06070b">
    <title>ورود به پنل مدیریت MotionX</title>
    <link rel="icon" href="<?= e(asset('img/favicon.svg')) ?>" type="image/svg+xml">
    <link rel="stylesheet" href="<?= e(asset('css/admin.css')) ?>?v=1">
</head>
<body class="login-page">
<div class="login-aurora"></div>
<div class="login-card">
    <a class="admin-brand" href="<?= e(url()) ?>">
        <span class="brand-mark">MOTION<span>X</span></span>
        <span class="admin-brand-sub">ADMIN STUDIO</span>
    </a>
    <h1>ورود به پنل مدیریت</h1>
    <p class="login-sub">کاربران، اشتراک‌ها، فروشگاه‌ها و آمار MotionX را از اینجا مدیریت کن.</p>
    <?php if ($error !== ''): ?><div class="flash flash-error"><?= e($error) ?></div><?php endif; ?>
    <form method="post" class="login-form" autocomplete="on">
        <?= csrf_field() ?>
        <label>نام کاربری یا ایمیل
            <input type="text" name="login" value="<?= e($login) ?>" required autocomplete="username" dir="ltr" placeholder="amiraligrr">
        </label>
        <label>رمز عبور
            <input type="password" name="password" required autocomplete="current-password" dir="ltr" placeholder="••••••••">
        </label>
        <button class="btn-admin btn-primary-admin" type="submit">ورود امن</button>
    </form>
    <a class="login-back" href="<?= e(url()) ?>">بازگشت به سایت</a>
</div>
</body>
</html>
