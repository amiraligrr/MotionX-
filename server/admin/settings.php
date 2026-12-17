<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_admin();

if (is_post()) {
    require_csrf();
    $action = post('action', 'save');
    if ($action === 'delete_demo') {
        try {
            db()->exec('DELETE FROM users WHERE is_demo = 1');
            db()->exec('DELETE FROM download_clicks WHERE is_demo = 1');
            set_setting('demo_mode', '0');
            flash('success', 'همه داده‌های نمونه حذف شدند.');
        } catch (Throwable $e) {
            flash('error', 'حذف داده‌های نمونه انجام نشد.');
        }
        redirect('settings.php');
    }
    $keys = [
        'site_title_fa', 'site_title_en', 'site_tagline_fa', 'site_tagline_en',
        'hero_title_fa', 'hero_title_en', 'hero_sub_fa', 'hero_sub_en',
        'announcement_fa', 'announcement_en', 'support_email', 'github_url',
    ];
    foreach ($keys as $key) {
        if (array_key_exists($key, $_POST)) {
            set_setting($key, trim((string)$_POST[$key]));
        }
    }
    flash('success', 'تنظیمات سایت ذخیره شد.');
    redirect('settings.php');
}
$demoUsers = (int)db()->query('SELECT COUNT(*) FROM users WHERE is_demo = 1')->fetchColumn();
$plansActive = (int)db()->query('SELECT COUNT(*) FROM plans WHERE is_active = 1')->fetchColumn();
$storesActive = (int)db()->query('SELECT COUNT(*) FROM store_links WHERE is_active = 1 AND url <> ""')->fetchColumn();
admin_header('تنظیمات سایت', 'settings');
?>
<div class="page-head">
    <div><h2>تنظیمات لندینگ</h2><p>متن‌های دوزبانه، اعلان و اطلاعات پشتیبانی. تغییرات فوراً روی سایت اعمال می‌شوند.</p></div>
</div>
<div class="dashboard-grid two" style="margin-bottom:12px">
    <div class="panel">
        <div class="panel-head"><h3>وضعیت انتشار</h3><span>خلاصه</span></div>
        <div class="detail-list">
            <div class="detail-row"><span>پلن‌های فعال</span><span><?= e(fa_number((string)$plansActive)) ?></span></div>
            <div class="detail-row"><span>فروشگاه‌های فعال</span><span><?= e(fa_number((string)$storesActive)) ?></span></div>
            <div class="detail-row"><span>کاربران نمونه</span><span><?= e(fa_number((string)$demoUsers)) ?></span></div>
            <div class="detail-row"><span>داده‌های نمونه</span><span><?= demo_mode() ? 'فعال' : 'غیرفعال' ?></span></div>
        </div>
        <?php if ($demoUsers > 0): ?>
            <form method="post" style="margin-top:12px" data-confirm="همه کاربران، خروجی‌ها و اشتراک‌های نمونه حذف شوند؟">
                <?= csrf_field() ?><input type="hidden" name="action" value="delete_demo">
                <button class="btn-admin btn-danger-admin" type="submit">حذف داده‌های نمونه</button>
            </form>
        <?php endif; ?>
    </div>
    <div class="panel">
        <div class="panel-head"><h3>یادآوری امنیتی</h3></div>
        <p class="hint" style="font-size:11px">پس از نصب، فایل <span class="mono">setup.php</span> را از سرور حذف کن. رمز ادمین را از صفحه «حساب ادمین» تغییر بده. فایل <span class="mono">includes/config.php</span> هرگز نباید در گیت‌هاب قرار بگیرد.</p>
        <a class="btn-admin" href="account.php">مدیریت حساب ادمین</a>
    </div>
</div>
<form method="post" class="panel">
    <?= csrf_field() ?>
    <div class="panel-head"><h3>محتوای سایت</h3><span>FA / EN</span></div>
    <div class="form-grid">
        <label class="field">عنوان سایت (فارسی)<input name="site_title_fa" value="<?= e(setting('site_title_fa')) ?>"></label>
        <label class="field">عنوان سایت (انگلیسی)<input name="site_title_en" value="<?= e(setting('site_title_en')) ?>" dir="ltr"></label>
        <label class="field">شعار/توضیح (فارسی)<textarea name="site_tagline_fa"><?= e(setting('site_tagline_fa')) ?></textarea></label>
        <label class="field">شعار/توضیح (انگلیسی)<textarea name="site_tagline_en" dir="ltr"><?= e(setting('site_tagline_en')) ?></textarea></label>
        <label class="field">تیتر هیرو (فارسی)<input name="hero_title_fa" value="<?= e(setting('hero_title_fa')) ?>" placeholder="خالی = متن پیش‌فرض"></label>
        <label class="field">Hero title (English)<input name="hero_title_en" value="<?= e(setting('hero_title_en')) ?>" dir="ltr" placeholder="Empty = default"></label>
        <label class="field">زیرتیتر هیرو (فارسی)<textarea name="hero_sub_fa"><?= e(setting('hero_sub_fa')) ?></textarea></label>
        <label class="field">Hero subtitle (English)<textarea name="hero_sub_en" dir="ltr"><?= e(setting('hero_sub_en')) ?></textarea></label>
        <label class="field">اعلان بالای سایت (فارسی)<input name="announcement_fa" value="<?= e(setting('announcement_fa')) ?>"></label>
        <label class="field">Announcement (English)<input name="announcement_en" value="<?= e(setting('announcement_en')) ?>" dir="ltr"></label>
        <label class="field">ایمیل پشتیبانی<input type="email" name="support_email" value="<?= e(setting('support_email')) ?>" dir="ltr"></label>
        <label class="field">لینک گیت‌هاب<input type="url" name="github_url" value="<?= e(setting('github_url')) ?>" dir="ltr"></label>
        <div class="field full form-actions"><button class="btn-admin btn-primary-admin" type="submit">ذخیره تنظیمات</button></div>
    </div>
</form>
<?php admin_footer(); ?>
