<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_admin();

$pdo = db();
$id = (int)($_GET['id'] ?? 0);
$stmt = $pdo->prepare('SELECT * FROM users WHERE id = ? LIMIT 1');
$stmt->execute([$id]);
$user = $stmt->fetch();
if (!$user) {
    http_response_code(404);
    admin_header('کاربر پیدا نشد', 'users');
    echo '<div class="panel"><p>کاربر مورد نظر پیدا نشد. <a href="users.php">بازگشت</a></p></div>';
    admin_footer();
    exit;
}

if (is_post()) {
    require_csrf();
    $action = post('action');
    if ($action === 'grant') {
        $planId = (int)post('plan_id');
        $days = max(1, min(3650, (int)post('days', '30')));
        $stmt = $pdo->prepare('SELECT * FROM plans WHERE id = ? LIMIT 1');
        $stmt->execute([$planId]);
        $plan = $stmt->fetch();
        if (!$plan) {
            flash('error', 'پلن انتخاب‌شده معتبر نیست.');
        } else {
            $pdo->beginTransaction();
            try {
                $pdo->prepare("UPDATE subscriptions SET status = 'cancelled', updated_at = NOW() WHERE user_id = ? AND status IN ('active','grace')")->execute([$id]);
                $stmt = $pdo->prepare("INSERT INTO subscriptions (user_id, plan_id, store, status, starts_at, expires_at, granted_by) VALUES (?, ?, 'admin', 'active', NOW(), DATE_ADD(NOW(), INTERVAL ? DAY), ?)");
                $stmt->execute([$id, $planId, $days, (int)admin_user()['id']]);
                $pdo->commit();
                flash('success', 'اشتراک برای ' . $days . ' روز فعال شد.');
            } catch (Throwable $e) {
                $pdo->rollBack();
                flash('error', 'فعال‌سازی اشتراک انجام نشد.');
            }
        }
    } elseif ($action === 'cancel') {
        $pdo->prepare("UPDATE subscriptions SET status = 'cancelled', updated_at = NOW() WHERE user_id = ? AND status IN ('active','grace')")->execute([$id]);
        flash('success', 'اشتراک فعال لغو شد.');
    } elseif ($action === 'block') {
        $pdo->prepare('UPDATE users SET is_blocked = 1 - is_blocked WHERE id = ?')->execute([$id]);
        flash('success', 'وضعیت مسدودسازی تغییر کرد.');
    }
    redirect('user.php?id=' . $id);
}

$current = active_subscription($id);
$stmt = $pdo->prepare('SELECT s.*, p.title_fa FROM subscriptions s LEFT JOIN plans p ON p.id = s.plan_id WHERE s.user_id = ? ORDER BY s.id DESC LIMIT 20');
$stmt->execute([$id]);
$subscriptions = $stmt->fetchAll();
$stmt = $pdo->prepare('SELECT * FROM exports WHERE user_id = ? ORDER BY created_at DESC LIMIT 12');
$stmt->execute([$id]);
$exports = $stmt->fetchAll();
$stmt = $pdo->prepare('SELECT * FROM events WHERE user_id = ? ORDER BY created_at DESC LIMIT 12');
$stmt->execute([$id]);
$events = $stmt->fetchAll();
$plans = public_plans();

admin_header('جزئیات کاربر', 'users');
?>
<div class="page-head">
    <div>
        <h2><?= e($user['display_name'] ?: 'کاربر بدون نام') ?></h2>
        <p class="mono"><?= e($user['public_id']) ?> · <?= e($user['device_id']) ?></p>
    </div>
    <div class="page-actions">
        <a class="btn-admin" href="users.php">← بازگشت به کاربران</a>
        <form method="post" class="inline-form" data-confirm="وضعیت مسدودسازی این کاربر تغییر کند؟">
            <?= csrf_field() ?><input type="hidden" name="action" value="block">
            <button class="btn-admin <?= $user['is_blocked'] === '1' ? '' : 'btn-danger-admin' ?>" type="submit"><?= $user['is_blocked'] === '1' ? 'رفع مسدودی' : 'مسدود کردن' ?></button>
        </form>
    </div>
</div>

<div class="detail-grid">
    <div>
        <div class="panel">
            <div class="panel-head"><h3>وضعیت و اشتراک</h3><span><?= $current ? 'ویژه فعال' : 'رایگان' ?></span></div>
            <?php if ($current): ?>
                <div class="detail-list">
                    <div class="detail-row"><span>پلن</span><span><?= e($current['title_fa'] ?: 'ویژه') ?></span></div>
                    <div class="detail-row"><span>فروشگاه</span><span><?= e($current['store']) ?></span></div>
                    <div class="detail-row"><span>شروع</span><span class="mono"><?= e(jdate($current['starts_at'])) ?></span></div>
                    <div class="detail-row"><span>انقضا</span><span class="mono"><?= e(jdate($current['expires_at'])) ?></span></div>
                </div>
                <form method="post" style="margin-top:12px" data-confirm="اشتراک فعال این کاربر لغو شود؟">
                    <?= csrf_field() ?><input type="hidden" name="action" value="cancel">
                    <button class="btn-admin btn-danger-admin" type="submit">لغو اشتراک فعال</button>
                </form>
            <?php else: ?>
                <p class="hint">اشتراک فعالی وجود ندارد. از فرم زیر می‌توانی دسترسی ویژه بدهی.</p>
            <?php endif; ?>
            <hr style="border-color:var(--line);margin:16px 0">
            <form method="post" class="form-grid">
                <?= csrf_field() ?><input type="hidden" name="action" value="grant">
                <label class="field">پلن
                    <select name="plan_id" required>
                        <?php foreach ($plans as $plan): ?>
                            <option value="<?= (int)$plan['id'] ?>"><?= e($plan['title_fa']) ?> · <?= e(money_toman((int)$plan['price_toman'])) ?> تومان</option>
                        <?php endforeach; ?>
                    </select>
                </label>
                <label class="field">مدت (روز)
                    <input type="number" name="days" value="30" min="1" max="3650" required>
                </label>
                <div class="field full">
                    <button class="btn-admin btn-primary-admin" type="submit">فعال‌سازی اشتراک ویژه</button>
                </div>
            </form>
        </div>

        <div class="panel">
            <div class="panel-head"><h3>تاریخچه اشتراک</h3><span><?= e(fa_number((string)count($subscriptions))) ?> رکورد</span></div>
            <div class="table-wrap">
                <table><thead><tr><th>پلن</th><th>وضعیت</th><th>شروع</th><th>انقضا</th><th>منبع</th></tr></thead><tbody>
                <?php if (!$subscriptions): ?><tr><td colspan="5" class="table-empty">بدون سابقه</td></tr><?php endif; ?>
                <?php foreach ($subscriptions as $sub): ?>
                    <tr><td><?= e($sub['title_fa'] ?: '—') ?></td><td><span class="badge <?= $sub['status'] === 'active' ? 'badge-success' : 'badge-warn' ?>"><?= e($sub['status']) ?></span></td><td class="mono"><?= e(jdate($sub['starts_at'], 'Y/m/d')) ?></td><td class="mono"><?= e(jdate($sub['expires_at'], 'Y/m/d')) ?></td><td><?= e($sub['store']) ?></td></tr>
                <?php endforeach; ?>
                </tbody></table>
            </div>
        </div>
    </div>

    <div>
        <div class="panel">
            <div class="panel-head"><h3>مشخصات</h3></div>
            <div class="detail-list">
                <div class="detail-row"><span>وضعیت</span><span><?= $user['is_blocked'] === '1' ? '<span class="badge badge-danger">مسدود</span>' : '<span class="badge badge-success">فعال</span>' ?></span></div>
                <div class="detail-row"><span>زبان</span><span><?= e($user['locale']) ?></span></div>
                <div class="detail-row"><span>پلتفرم</span><span><?= e($user['platform']) ?></span></div>
                <div class="detail-row"><span>فروشگاه</span><span><?= e($user['store'] ?: '—') ?></span></div>
                <div class="detail-row"><span>نسخه اپ</span><span class="mono"><?= e($user['app_version'] ?: '—') ?></span></div>
                <div class="detail-row"><span>عضویت</span><span class="mono"><?= e(jdate($user['created_at'])) ?></span></div>
                <div class="detail-row"><span>آخرین فعالیت</span><span class="mono"><?= e(jdate($user['last_seen_at'])) ?></span></div>
                <div class="detail-row"><span>نمونه</span><span><?= $user['is_demo'] === '1' ? 'بله' : 'خیر' ?></span></div>
            </div>
        </div>
        <div class="panel">
            <div class="panel-head"><h3>خروجی‌ها</h3><span><?= e(fa_number((string)count($exports))) ?> مورد</span></div>
            <div class="table-wrap"><table><thead><tr><th>رزولوشن</th><th>وضعیت</th><th>زمان</th></tr></thead><tbody>
            <?php if (!$exports): ?><tr><td colspan="3" class="table-empty">بدون خروجی</td></tr><?php endif; ?>
            <?php foreach ($exports as $export): ?><tr><td class="mono"><?= e($export['resolution'] ?: '—') ?></td><td><span class="badge <?= $export['status'] === 'success' ? 'badge-success' : 'badge-danger' ?>"><?= e($export['status']) ?></span></td><td class="mono"><?= e(jdate($export['created_at'], 'm/d H:i')) ?></td></tr><?php endforeach; ?>
            </tbody></table></div>
        </div>
        <div class="panel">
            <div class="panel-head"><h3>رویدادهای اخیر</h3></div>
            <div class="detail-list">
                <?php if (!$events): ?><p class="hint">رویدادی ثبت نشده.</p><?php endif; ?>
                <?php foreach ($events as $event): ?>
                    <div class="detail-row"><span><?= e($event['name']) ?></span><span class="mono"><?= e(jdate($event['created_at'], 'm/d H:i')) ?></span></div>
                <?php endforeach; ?>
            </div>
        </div>
    </div>
</div>
<?php admin_footer(); ?>
