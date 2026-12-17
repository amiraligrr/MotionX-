<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_admin();

$pdo = db();
if (is_post()) {
    require_csrf();
    $store = post('store');
    if (!in_array($store, ['myket', 'bazaar'], true)) {
        flash('error', 'فروشگاه نامعتبر است.');
        redirect('stores.php');
    }
    $url = post('url');
    $scheme = strtolower((string)parse_url($url, PHP_URL_SCHEME));
    if ($url !== '' && !in_array($scheme, ['http', 'https'], true)) {
        flash('error', 'لینک باید با https:// شروع شود.');
        redirect('stores.php');
    }
    $stmt = $pdo->prepare('UPDATE store_links SET label_fa=?, label_en=?, url=?, is_active=?, sort_order=? WHERE store=?');
    $stmt->execute([post('label_fa'), post('label_en'), $url, isset($_POST['is_active']) ? 1 : 0, (int)post('sort_order'), $store]);
    flash('success', 'اطلاعات فروشگاه ذخیره شد.');
    redirect('stores.php');
}
$stores = $pdo->query('SELECT * FROM store_links ORDER BY sort_order ASC')->fetchAll();
$clicks = $pdo->query("SELECT store, COUNT(*) c FROM download_clicks GROUP BY store")->fetchAll(PDO::FETCH_KEY_PAIR);
admin_header('فروشگاه‌ها', 'stores');
?>
<div class="page-head">
    <div><h2>لینک‌های فروشگاه</h2><p>لینک رسمی اپ در مایکت و بازار. تا زمانی که لینک خالی یا غیرفعال باشد، دکمه‌های دانلود «به‌زودی» نمایش داده می‌شوند.</p></div>
</div>
<?php foreach ($stores as $store): ?>
    <div class="panel" style="margin-bottom:12px">
        <div class="panel-head">
            <h3><?= e($store['label_fa']) ?> <span class="badge <?= $store['is_active'] === '1' ? 'badge-success' : 'badge-warn' ?>"><?= $store['is_active'] === '1' ? 'فعال' : 'غیرفعال' ?></span></h3>
            <span>کلیک دانلود: <?= e(fa_number((string)($clicks[$store['store']] ?? 0))) ?></span>
        </div>
        <form method="post" class="form-grid">
            <?= csrf_field() ?>
            <input type="hidden" name="store" value="<?= e($store['store']) ?>">
            <label class="field">نام فارسی<input name="label_fa" value="<?= e($store['label_fa']) ?>"></label>
            <label class="field">نام انگلیسی<input name="label_en" value="<?= e($store['label_en']) ?>" dir="ltr"></label>
            <label class="field full">لینک رسمی فروشگاه<input type="url" name="url" value="<?= e($store['url']) ?>" dir="ltr" placeholder="https://..."></label>
            <label class="field">ترتیب<input type="number" name="sort_order" value="<?= (int)$store['sort_order'] ?>"></label>
            <label class="check-field"><input type="checkbox" name="is_active" <?= $store['is_active'] === '1' ? 'checked' : '' ?>> فعال کردن دکمه دانلود</label>
            <div class="field full form-actions"><button class="btn-admin btn-primary-admin" type="submit">ذخیره فروشگاه</button></div>
        </form>
    </div>
<?php endforeach; ?>
<?php admin_footer(); ?>
