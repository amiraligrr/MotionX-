<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_admin();

$pdo = db();
$status = (string)($_GET['status'] ?? 'all');
$page = max(1, (int)($_GET['page'] ?? 1));
$perPage = 25;
$where = [];
$params = [];
if (in_array($status, ['success', 'failed', 'cancelled'], true)) {
    $where[] = 'e.status = ?';
    $params[] = $status;
}
$whereSql = $where ? ' WHERE ' . implode(' AND ', $where) : '';
$count = $pdo->prepare('SELECT COUNT(*) FROM exports e' . $whereSql);
$count->execute($params);
$total = (int)$count->fetchColumn();
$pages = max(1, (int)ceil($total / $perPage));
$page = min($page, $pages);
$stmt = $pdo->prepare('SELECT e.*, u.display_name, u.public_id FROM exports e JOIN users u ON u.id = e.user_id' . $whereSql . ' ORDER BY e.created_at DESC LIMIT ' . $perPage . ' OFFSET ' . (($page - 1) * $perPage));
$stmt->execute($params);
$rows = $stmt->fetchAll();
admin_header('خروجی‌ها', 'exports');
?>
<div class="page-head">
    <div><h2>خروجی‌های اپلیکیشن</h2><p><?= e(fa_number((string)$total)) ?> رکورد ثبت‌شده از اپ اندروید.</p></div>
</div>
<div class="tabs">
    <?php foreach (['all' => 'همه', 'success' => 'موفق', 'failed' => 'ناموفق', 'cancelled' => 'لغوشده'] as $key => $label): ?>
        <a class="<?= $status === $key ? 'active' : '' ?>" href="exports.php?status=<?= e($key) ?>"><?= e($label) ?></a>
    <?php endforeach; ?>
</div>
<div class="panel">
    <div class="table-wrap">
        <table><thead><tr><th>کاربر</th><th>نوع</th><th>رزولوشن</th><th>مدت</th><th>حجم</th><th>وضعیت</th><th>نسخه</th><th>زمان</th></tr></thead><tbody>
        <?php if (!$rows): ?><tr><td colspan="8" class="table-empty">خروجی‌ای ثبت نشده است. اپ باید با توکن کاربر به API متصل شود.</td></tr><?php endif; ?>
        <?php foreach ($rows as $row): ?>
            <tr>
                <td><a href="user.php?id=<?= (int)$row['user_id'] ?>"><?= e($row['display_name'] ?: substr($row['public_id'], 0, 10)) ?></a></td>
                <td><?= e($row['project_type']) ?></td>
                <td class="mono"><?= e($row['resolution'] ?: '—') ?></td>
                <td class="mono"><?= e(gmdate('i:s', (int)round($row['duration_ms'] / 1000))) ?></td>
                <td class="mono"><?= e(number_format((int)$row['file_size_bytes'] / 1048576, 1)) ?> MB</td>
                <td><span class="badge <?= $row['status'] === 'success' ? 'badge-success' : ($row['status'] === 'failed' ? 'badge-danger' : 'badge-warn') ?>"><?= e($row['status']) ?></span></td>
                <td class="mono"><?= e($row['app_version'] ?: '—') ?></td>
                <td class="mono"><?= e(jdate($row['created_at'], 'Y/m/d H:i')) ?></td>
            </tr>
        <?php endforeach; ?>
        </tbody></table>
    </div>
    <?php if ($pages > 1): ?><div class="pagination"><?php for ($i = 1; $i <= $pages; $i++): ?><a class="<?= $i === $page ? 'current' : '' ?>" href="exports.php?status=<?= e($status) ?>&page=<?= $i ?>"><?= e(fa_number((string)$i)) ?></a><?php endfor; ?></div><?php endif; ?>
</div>
<?php admin_footer(); ?>
