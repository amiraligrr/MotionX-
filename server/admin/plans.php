<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_admin();

$pdo = db();
if (is_post()) {
    require_csrf();
    $id = (int)post('id');
    $titleFa = post('title_fa');
    $titleEn = post('title_en');
    $price = max(0, (int)post('price_toman'));
    $compare = max(0, (int)post('compare_price_toman'));
    if ($id > 0 && $titleFa !== '' && $titleEn !== '') {
        $stmt = $pdo->prepare('UPDATE plans SET title_fa=?, title_en=?, subtitle_fa=?, subtitle_en=?, price_toman=?, compare_price_toman=?, features_fa=?, features_en=?, is_active=?, sort_order=? WHERE id=?');
        $stmt->execute([
            $titleFa, $titleEn, post('subtitle_fa'), post('subtitle_en'), $price, $compare,
            post('features_fa'), post('features_en'), isset($_POST['is_active']) ? 1 : 0,
            (int)post('sort_order'), $id,
        ]);
        flash('success', 'پلن به‌روزرسانی شد.');
    } else {
        flash('error', 'عنوان فارسی و انگلیسی الزامی است.');
    }
    redirect('plans.php');
}
$plans = $pdo->query('SELECT * FROM plans ORDER BY sort_order ASC, id ASC')->fetchAll();
admin_header('پلن‌های اشتراک', 'plans');
?>
<div class="page-head">
    <div><h2>پلن‌های اشتراک</h2><p>قیمت، توضیحات، مزایا و فعال بودن هر پلن را از اینجا مدیریت کن.</p></div>
    <div class="page-actions"><a class="btn-admin" href="stores.php">مدیریت لینک فروشگاه‌ها</a></div>
</div>
<?php foreach ($plans as $plan): ?>
    <div class="panel" style="margin-bottom:12px">
        <div class="panel-head">
            <h3><?= e($plan['title_fa']) ?> <span class="badge <?= $plan['is_active'] === '1' ? 'badge-success' : '' ?>"><?= $plan['is_active'] === '1' ? 'فعال' : 'غیرفعال' ?></span></h3>
            <span class="mono"><?= e($plan['code']) ?> · <?= e($plan['period']) ?></span>
        </div>
        <form method="post" class="form-grid">
            <?= csrf_field() ?>
            <input type="hidden" name="id" value="<?= (int)$plan['id'] ?>">
            <label class="field">عنوان فارسی<input name="title_fa" value="<?= e($plan['title_fa']) ?>" required></label>
            <label class="field">عنوان انگلیسی<input name="title_en" value="<?= e($plan['title_en']) ?>" required dir="ltr"></label>
            <label class="field">زیرعنوان فارسی<input name="subtitle_fa" value="<?= e($plan['subtitle_fa']) ?>"></label>
            <label class="field">زیرعنوان انگلیسی<input name="subtitle_en" value="<?= e($plan['subtitle_en']) ?>" dir="ltr"></label>
            <label class="field">قیمت (تومان)<input type="number" name="price_toman" value="<?= (int)$plan['price_toman'] ?>" min="0"></label>
            <label class="field">قیمت قبل از تخفیف (تومان)<input type="number" name="compare_price_toman" value="<?= (int)$plan['compare_price_toman'] ?>" min="0"></label>
            <label class="field">مزایا فارسی (هر خط یک مورد)<textarea name="features_fa"><?= e($plan['features_fa']) ?></textarea></label>
            <label class="field">مزایا انگلیسی (هر خط یک مورد)<textarea name="features_en" dir="ltr"><?= e($plan['features_en']) ?></textarea></label>
            <label class="field">ترتیب نمایش<input type="number" name="sort_order" value="<?= (int)$plan['sort_order'] ?>"></label>
            <label class="check-field"><input type="checkbox" name="is_active" <?= $plan['is_active'] === '1' ? 'checked' : '' ?>> فعال در لندینگ</label>
            <div class="field full form-actions"><button class="btn-admin btn-primary-admin" type="submit">ذخیره پلن</button></div>
        </form>
    </div>
<?php endforeach; ?>
<?php admin_footer(); ?>
