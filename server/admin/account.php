<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_admin();

$admin = admin_user();
$pdo = db();
if (is_post()) {
    require_csrf();
    $name = post('name');
    $username = strtolower(post('username'));
    $email = mb_strtolower(post('email'));
    $current = (string)($_POST['current_password'] ?? '');
    $new = (string)($_POST['new_password'] ?? '');
    $stmt = $pdo->prepare('SELECT * FROM admins WHERE id = ? LIMIT 1');
    $stmt->execute([(int)$admin['id']]);
    $row = $stmt->fetch();
    if (!$row || !password_verify($current, $row['password_hash'])) {
        flash('error', 'رمز عبور فعلی درست نیست.');
    } elseif ($name === '' || !filter_var($email, FILTER_VALIDATE_EMAIL) || !preg_match('/^[a-z0-9_.-]{3,40}$/', $username)) {
        flash('error', 'نام، نام کاربری (۳ تا ۴۰ کاراکتر) و ایمیل معتبر وارد کن.');
    } elseif ($new !== '' && strlen($new) < 10) {
        flash('error', 'رمز جدید باید حداقل ۱۰ کاراکتر باشد.');
    } else {
        try {
            if ($new !== '') {
                $pdo->prepare('UPDATE admins SET name=?, email=?, password_hash=? WHERE id=?')
                    ->execute([$name, $email, password_hash($new, PASSWORD_DEFAULT), (int)$admin['id']]);
            } else {
                $pdo->prepare('UPDATE admins SET name=?, username=?, email=? WHERE id=?')->execute([$name, $username, $email, (int)$admin['id']]);
            }
            flash('success', 'حساب ادمین به‌روزرسانی شد.');
        } catch (Throwable $e) {
            flash('error', 'این ایمیل قبلاً استفاده شده یا ذخیره انجام نشد.');
        }
    }
    redirect('account.php');
}
admin_header('حساب ادمین', 'account');
?>
<div class="page-head"><div><h2>حساب ادمین</h2><p>نام، ایمیل و رمز ورود پنل را مدیریت کن.</p></div></div>
<div class="dashboard-grid two">
    <form method="post" class="panel">
        <?= csrf_field() ?>
        <div class="panel-head"><h3>اطلاعات حساب</h3><span><?= e($admin['role']) ?></span></div>
        <div class="form-grid">
            <label class="field full">نام<input name="name" value="<?= e($admin['name']) ?>" required></label>
            <label class="field full">نام کاربری<input name="username" value="<?= e($admin['username'] ?? '') ?>" required dir="ltr" pattern="[a-zA-Z0-9_.-]{3,40}"></label>
            <label class="field full">ایمیل<input type="email" name="email" value="<?= e($admin['email']) ?>" required dir="ltr"></label>
            <label class="field full">رمز فعلی (برای هر تغییر)<input type="password" name="current_password" required dir="ltr" autocomplete="current-password"></label>
            <label class="field full">رمز جدید (اختیاری، حداقل ۱۰ کاراکتر)<input type="password" name="new_password" dir="ltr" autocomplete="new-password"></label>
            <div class="field full form-actions"><button class="btn-admin btn-primary-admin" type="submit">ذخیره تغییرات</button></div>
        </div>
    </form>
    <div class="panel">
        <div class="panel-head"><h3>نکات امنیتی</h3></div>
        <div class="detail-list">
            <div class="detail-row"><span>آخرین ورود</span><span class="mono"><?= e(jdate($admin['last_login_at'] ?? null)) ?></span></div>
            <div class="detail-row"><span>نقش</span><span><?= e($admin['role']) ?></span></div>
        </div>
        <p class="hint" style="margin-top:14px">از رمز یکتا و حداقل ۱۲ کاراکتری استفاده کن. رمزها با password_hash ذخیره می‌شوند و در دیتابیس قابل خواندن نیستند. فایل config.php را در گیت نگه ندار.</p>
        <a class="btn-admin" href="logout.php">خروج از حساب</a>
    </div>
</div>
<?php admin_footer(); ?>
