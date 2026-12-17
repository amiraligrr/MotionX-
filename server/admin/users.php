<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_admin();

$pdo = db();
$q = trim((string)($_GET['q'] ?? ''));
$filter = (string)($_GET['filter'] ?? 'all');
$page = max(1, (int)($_GET['page'] ?? 1));
$perPage = 20;
$where = [];
$params = [];
if ($q !== '') {
    $where[] = '(u.display_name LIKE ? OR u.email LIKE ? OR u.device_id LIKE ? OR u.public_id LIKE ?)';
    $like = '%' . $q . '%';
    array_push($params, $like, $like, $like, $like);
}
if ($filter === 'premium') {
    $where[] = "EXISTS (SELECT 1 FROM subscriptions s WHERE s.user_id = u.id AND s.status IN ('active','grace') AND s.expires_at > NOW())";
} elseif ($filter === 'free') {
    $where[] = "NOT EXISTS (SELECT 1 FROM subscriptions s WHERE s.user_id = u.id AND s.status IN ('active','grace') AND s.expires_at > NOW())";
} elseif ($filter === 'blocked') {
    $where[] = 'u.is_blocked = 1';
}
$whereSql = $where ? ' WHERE ' . implode(' AND ', $where) : '';
$countStmt = $pdo->prepare('SELECT COUNT(*) FROM users u' . $whereSql);
$countStmt->execute($params);
$total = (int)$countStmt->fetchColumn();
$pages = max(1, (int)ceil($total / $perPage));
$page = min($page, $pages);
$offset = ($page - 1) * $perPage;
$stmt = $pdo->prepare('SELECT u.* FROM users u' . $whereSql . ' ORDER BY u.created_at DESC LIMIT ' . $perPage . ' OFFSET ' . $offset);
$stmt->execute($params);
$users = $stmt->fetchAll();

admin_header('کاربران', 'users');
?>
<div class="page-head">
    <div>
        <h2>کاربران MotionX</h2>
        <p><?= e(fa_number((string)$total)) ?> کاربر · جست‌وجو، مشاهده وضعیت و مدیریت اشتراک.</p>
    </div>
    <div class="page-actions">
        <form class="search-form" method="get">
            <input type="search" name="q" value="<?= e($q) ?>" placeholder="نام، ایمیل یا شناسه دستگاه…">
            <input type="hidden" name="filter" value="<?= e($filter) ?>">
            <button class="btn-admin" type="submit">جست‌وجو</button>
        </form>
    </div>
</div>
<div class="tabs">
    <?php foreach (['all' => 'همه', 'premium' => 'ویژه', 'free' => 'رایگان', 'blocked' => 'مسدود'] as $key => $label): ?>
        <a class="<?= $filter === $key ? 'active' : '' ?>" href="users.php?filter=<?= e($key) ?>&q=<?= urlencode($q) ?>"><?= e($label) ?></a>
    <?php endforeach; ?>
</div>
<div class="panel">
    <div class="table-wrap">
        <table>
            <thead><tr><th>کاربر</th><th>زبان / فروشگاه</th><th>اشتراک</th><th>آخرین فعالیت</th><th>عضویت</th><th></th></tr></thead>
            <tbody>
            <?php if (!$users): ?>
                <tr><td colspan="6" class="table-empty">کاربری با این فیلتر پیدا نشد.</td></tr>
            <?php endif; ?>
            <?php foreach ($users as $user): ?>
                <?php $sub = active_subscription((int)$user['id']); ?>
                <tr>
                    <td>
                        <div class="user-cell">
                            <span class="avatar-sm"><?= e(mb_substr($user['display_name'] ?: 'U', 0, 1)) ?></span>
                            <div>
                                <a href="user.php?id=<?= (int)$user['id'] ?>"><?= e($user['display_name'] ?: 'کاربر بدون نام') ?></a>
                                <small class="mono"><?= e(substr($user['public_id'], 0, 14)) ?>…</small>
                                <?php if ($user['is_demo'] === '1'): ?><span class="badge badge-warn">نمونه</span><?php endif; ?>
                            </div>
                        </div>
                    </td>
                    <td><?= e(strtoupper($user['locale'])) ?> · <?= e($user['store'] ?: '—') ?></td>
                    <td><?= $sub ? '<span class="badge badge-success">' . e($sub['title_fa'] ?: 'ویژه') . '</span>' : '<span class="badge">رایگان</span>' ?></td>
                    <td class="mono"><?= e(jdate($user['last_seen_at'], 'm/d H:i')) ?></td>
                    <td class="mono"><?= e(jdate($user['created_at'], 'Y/m/d')) ?></td>
                    <td><a class="icon-link" href="user.php?id=<?= (int)$user['id'] ?>" aria-label="جزئیات"><?= admin_icon('arrow') ?></a></td>
                </tr>
            <?php endforeach; ?>
            </tbody>
        </table>
    </div>
    <?php if ($pages > 1): ?>
        <div class="pagination">
            <?php for ($i = 1; $i <= $pages; $i++): ?>
                <?php if ($i === $page): ?><span class="current"><?= e(fa_number((string)$i)) ?></span>
                <?php else: ?><a href="users.php?page=<?= $i ?>&filter=<?= e($filter) ?>&q=<?= urlencode($q) ?>"><?= e(fa_number((string)$i)) ?></a><?php endif; ?>
            <?php endfor; ?>
        </div>
    <?php endif; ?>
</div>
<?php admin_footer(); ?>
