<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_once __DIR__ . '/includes/revenue.php';
require_admin();

$pdo = db();
$totalUsers = (int)$pdo->query('SELECT COUNT(*) FROM users')->fetchColumn();
$activePremium = (int)$pdo->query("SELECT COUNT(DISTINCT user_id) FROM subscriptions WHERE status IN ('active','grace') AND expires_at > NOW()")->fetchColumn();
$exportsToday = (int)$pdo->query('SELECT COUNT(*) FROM exports WHERE created_at >= CURDATE()')->fetchColumn();
$downloadsToday = (int)$pdo->query('SELECT COUNT(*) FROM download_clicks WHERE created_at >= CURDATE()')->fetchColumn();
$dau = (int)$pdo->query('SELECT COUNT(*) FROM users WHERE last_seen_at >= CURDATE()')->fetchColumn();
$mau = (int)$pdo->query('SELECT COUNT(*) FROM users WHERE last_seen_at >= (NOW() - INTERVAL 30 DAY)')->fetchColumn();
$successExports = (int)$pdo->query("SELECT COUNT(*) FROM exports WHERE status = 'success'")->fetchColumn();
$failedExports = (int)$pdo->query("SELECT COUNT(*) FROM exports WHERE status = 'failed'")->fetchColumn();
$rev = admin_revenue_summary($pdo);
$mrr = $rev['mrr'];
$arr = $rev['arr'];
$revContract = $rev['contract_value'];
$revPaidCount = $rev['paid_count'];
$revenueLabels = array_map(static fn ($m) => $m['label'], $rev['months']);
$revenueValues = array_map(static fn ($m) => (int)round($m['value']), $rev['months']);

$days = [];
$labels = [];
$usersSeries = [];
$exportsSeries = [];
$downloadsSeries = [];
for ($i = 13; $i >= 0; $i--) {
    $date = date('Y-m-d', strtotime("-$i days"));
    $days[$date] = true;
    $labels[] = $date;
}
$startDate = array_key_first($days);
$stmt = $pdo->prepare('SELECT DATE(created_at) d, COUNT(*) c FROM users WHERE created_at >= ? GROUP BY DATE(created_at)');
$stmt->execute([$startDate]);
$userCounts = $stmt->fetchAll(PDO::FETCH_KEY_PAIR);
$stmt = $pdo->prepare('SELECT DATE(created_at) d, COUNT(*) c FROM exports WHERE created_at >= ? GROUP BY DATE(created_at)');
$stmt->execute([$startDate]);
$exportCounts = $stmt->fetchAll(PDO::FETCH_KEY_PAIR);
$stmt = $pdo->prepare('SELECT DATE(created_at) d, COUNT(*) c FROM download_clicks WHERE created_at >= ? GROUP BY DATE(created_at)');
$stmt->execute([$startDate]);
$downloadCounts = $stmt->fetchAll(PDO::FETCH_KEY_PAIR);
foreach ($days as $date => $_) {
    $usersSeries[] = (int)($userCounts[$date] ?? 0);
    $exportsSeries[] = (int)($exportCounts[$date] ?? 0);
    $downloadsSeries[] = (int)($downloadCounts[$date] ?? 0);
}

$planRows = $pdo->query(
    "SELECT COALESCE(p.title_fa, 'بدون پلن') label, COUNT(*) c
     FROM subscriptions s LEFT JOIN plans p ON p.id = s.plan_id
     WHERE s.status IN ('active','grace') AND s.expires_at > NOW()
     GROUP BY s.plan_id, p.title_fa ORDER BY c DESC"
)->fetchAll();

$recentUsers = $pdo->query('SELECT * FROM users ORDER BY created_at DESC LIMIT 6')->fetchAll();
$recentExports = $pdo->query(
    'SELECT e.*, u.display_name, u.public_id FROM exports e JOIN users u ON u.id = e.user_id ORDER BY e.created_at DESC LIMIT 7'
)->fetchAll();

$chartLabels = array_map(static fn ($d) => date('m/d', strtotime($d)), $labels);
$planLabels = array_column($planRows, 'label');
$planValues = array_map('intval', array_column($planRows, 'c'));
$GLOBALS['ADMIN_CHARTS'] = '
(function(){
  const labels = ' . json_encode($chartLabels, JSON_UNESCAPED_UNICODE) . ';
  const grid = {color: "rgba(255,255,255,.06)"};
  const tick = {color: "#929caf", font: {family: "Vazirmatn", size: 9}};
  const base = {responsive:true, maintainAspectRatio:false, plugins:{legend:{display:false}}, scales:{x:{grid:{display:false},ticks:tick},y:{grid:grid,ticks:tick,beginAtZero:true}}};
  new Chart(document.getElementById("usersChart"), {type:"line", data:{labels:labels,datasets:[{data:' . json_encode($usersSeries) . ',borderColor:"#8b5cf6",backgroundColor:"rgba(139,92,246,.12)",fill:true,tension:.42,borderWidth:2,pointRadius:0,pointHoverRadius:4}]}, options:base});
  new Chart(document.getElementById("exportsChart"), {type:"bar", data:{labels:labels,datasets:[{data:' . json_encode($exportsSeries) . ',backgroundColor:"rgba(34,211,238,.55)",borderRadius:4,barThickness:10}]}, options:base});
  new Chart(document.getElementById("plansChart"), {type:"doughnut", data:{labels:' . json_encode($planLabels, JSON_UNESCAPED_UNICODE) . ',datasets:[{data:' . json_encode($planValues) . ',backgroundColor:["#8b5cf6","#22d3ee","#ffb547","#d946ef"],borderWidth:0}]}, options:{responsive:true,maintainAspectRatio:false,cutout:"68%",plugins:{legend:{position:"bottom",labels:{color:"#929caf",boxWidth:8,font:{family:"Vazirmatn",size:9}}}}}});
  new Chart(document.getElementById("downloadsChart"), {type:"line", data:{labels:labels,datasets:[{data:' . json_encode($downloadsSeries) . ',borderColor:"#ffb547",backgroundColor:"rgba(255,181,71,.10)",fill:true,tension:.42,borderWidth:2,pointRadius:0}]}, options:base});
  const revCtx = document.getElementById("revenueChart");
  if (revCtx) {
    const revGrad = revCtx.getContext("2d").createLinearGradient(0,0,0,220);
    revGrad.addColorStop(0,"rgba(52,211,153,.32)"); revGrad.addColorStop(1,"rgba(52,211,153,0)");
    new Chart(revCtx, {type:"line", data:{labels:' . json_encode($revenueLabels, JSON_UNESCAPED_UNICODE) . ',datasets:[{data:' . json_encode($revenueValues) . ',borderColor:"#34d399",backgroundColor:revGrad,fill:true,tension:.42,borderWidth:2,pointRadius:3,pointBackgroundColor:"#34d399"}]}, options:{responsive:true,maintainAspectRatio:false,plugins:{legend:{display:false},tooltip:{callbacks:{label:function(c){return new Intl.NumberFormat("fa-IR").format(c.parsed.y)+" تومان";}}}},scales:{x:{grid:{display:false},ticks:tick},y:{grid:grid,ticks:{color:"#929caf",font:{family:"Vazirmatn",size:9},callback:function(v){return new Intl.NumberFormat("fa-IR",{notation:"compact"}).format(v);}},beginAtZero:true}}}});
  }
})();';

admin_header('داشبورد', 'dashboard');
?>
<div class="page-head">
    <div>
        <h2>نمای کلی MotionX</h2>
        <p>کاربران، اشتراک‌ها، خروجی‌ها و عملکرد فروشگاه‌ها در یک نگاه.</p>
    </div>
    <div class="page-actions">
        <a class="btn-admin" href="<?= e(url()) ?>" target="_blank" rel="noopener">مشاهده لندینگ</a>
        <a class="btn-admin" href="revenue.php">گزارش کامل درآمد</a>
        <a class="btn-admin" href="users.php">مدیریت کاربران</a>
    </div>
</div>

<div class="stats-grid">
    <div class="stat-card" style="--stat-color:#34d399">
        <span class="stat-icon"><?= admin_icon('plans') ?></span>
        <span class="stat-label">درآمد ماهانه تکرارشونده (MRR)</span>
        <div class="stat-value"><?= e(money_toman($mrr)) ?> <small style="font-size:10px;font-family:var(--font);font-weight:500;color:var(--muted)">تومان</small></div>
        <div class="stat-foot">ARR: <?= e(money_toman($arr)) ?> تومان · قرارداد فعال: <?= e(money_toman($revContract)) ?> تومان · پرداختی: <?= e(fa_number((string)$revPaidCount)) ?></div>
    </div>
    <div class="stat-card" style="--stat-color:#8b5cf6">
        <span class="stat-icon"><?= admin_icon('users') ?></span>
        <span class="stat-label">کل کاربران</span>
        <div class="stat-value"><?= e(fa_number((string)$totalUsers)) ?></div>
        <div class="stat-foot">DAU امروز: <?= e(fa_number((string)$dau)) ?> · MAU: <?= e(fa_number((string)$mau)) ?></div>
    </div>
    <div class="stat-card" style="--stat-color:#34d399">
        <span class="stat-icon"><?= admin_icon('plans') ?></span>
        <span class="stat-label">اشتراک فعال</span>
        <div class="stat-value"><?= e(fa_number((string)$activePremium)) ?></div>
        <div class="stat-foot">از <?= e(fa_number((string)$totalUsers)) ?> کاربر</div>
    </div>
    <div class="stat-card" style="--stat-color:#22d3ee">
        <span class="stat-icon"><?= admin_icon('exports') ?></span>
        <span class="stat-label">خروجی امروز</span>
        <div class="stat-value"><?= e(fa_number((string)$exportsToday)) ?></div>
        <div class="stat-foot">موفق: <?= e(fa_number((string)$successExports)) ?> · ناموفق: <?= e(fa_number((string)$failedExports)) ?></div>
    </div>
    <div class="stat-card" style="--stat-color:#ffb547">
        <span class="stat-icon"><?= admin_icon('stores') ?></span>
        <span class="stat-label">کلیک دانلود امروز</span>
        <div class="stat-value"><?= e(fa_number((string)$downloadsToday)) ?></div>
        <div class="stat-foot">مایکت و بازار</div>
    </div>
</div>

<div class="dashboard-grid">
    <div class="panel">
        <div class="panel-head"><h3>کاربران جدید · ۱۴ روز</h3><span>ثبت‌نام</span></div>
        <div class="chart-wrap"><canvas id="usersChart"></canvas></div>
    </div>
    <div class="panel">
        <div class="panel-head"><h3>ترکیب اشتراک‌ها</h3><span>فعال</span></div>
        <div class="chart-wrap small"><canvas id="plansChart"></canvas></div>
        <div class="legend-list" style="margin-top:10px">
            <?php foreach ($planRows as $row): ?>
                <div class="legend-row"><span class="legend-dot" style="background:#8b5cf6"></span><?= e($row['label']) ?><strong><?= e(fa_number((string)$row['c'])) ?></strong></div>
            <?php endforeach; ?>
        </div>
    </div>
</div>

<div class="dashboard-grid two">
    <div class="panel">
        <div class="panel-head"><h3>خروجی‌ها · ۱۴ روز</h3><span>رندر</span></div>
        <div class="chart-wrap small"><canvas id="exportsChart"></canvas></div>
    </div>
    <div class="panel">
        <div class="panel-head"><h3>کلیک دانلود · ۱۴ روز</h3><span>فروشگاه</span></div>
        <div class="chart-wrap small"><canvas id="downloadsChart"></canvas></div>
    </div>
</div>

<?php if ($rev['demo_active_count'] > 0): ?>
<div class="revenue-note"><span>داده‌های نمونه در محاسبه درآمد لحاظ نمی‌شوند. <strong><?= e(fa_number((string)$rev['demo_active_count'])) ?></strong> اشتراک نمونه فعال است؛ برای حذف به <a href="settings.php">تنظیمات</a> بروید. درآمد از اشتراک‌های واقعی مایکت/بازار با قیمت پلن محاسبه می‌شود (جزئیات در <a href="revenue.php">صفحه درآمد</a>).</span></div>
<?php endif; ?>
<div class="panel" style="margin-bottom:12px">
    <div class="panel-head"><h3>درآمد ماهانه · ۱۲ ماه اخیر</h3><a href="revenue.php">جزئیات، تفکیک پلن و فروشگاه ←</a></div>
    <div class="chart-wrap small"><canvas id="revenueChart"></canvas></div>
</div>

<div class="dashboard-grid two">
    <div class="panel">
        <div class="panel-head"><h3>آخرین کاربران</h3><a href="users.php">همه کاربران ←</a></div>
        <div class="table-wrap">
            <table>
                <thead><tr><th>کاربر</th><th>زبان</th><th>وضعیت</th><th>عضویت</th></tr></thead>
                <tbody>
                <?php if (!$recentUsers): ?>
                    <tr><td colspan="4" class="table-empty">هنوز کاربری ثبت نشده است.</td></tr>
                <?php endif; ?>
                <?php foreach ($recentUsers as $user): ?>
                    <?php $sub = active_subscription((int)$user['id']); ?>
                    <tr>
                        <td><div class="user-cell"><span class="avatar-sm"><?= e(mb_substr($user['display_name'] ?: 'U', 0, 1)) ?></span><div><a href="user.php?id=<?= (int)$user['id'] ?>"><?= e($user['display_name'] ?: 'کاربر بدون نام') ?></a><small class="mono"><?= e(substr($user['public_id'], 0, 12)) ?>…</small></div></div></td>
                        <td><?= e(strtoupper($user['locale'])) ?></td>
                        <td><?= $sub ? '<span class="badge badge-success">ویژه</span>' : '<span class="badge">رایگان</span>' ?></td>
                        <td class="mono"><?= e(jdate($user['created_at'], 'Y/m/d')) ?></td>
                    </tr>
                <?php endforeach; ?>
                </tbody>
            </table>
        </div>
    </div>
    <div class="panel">
        <div class="panel-head"><h3>آخرین خروجی‌ها</h3><a href="exports.php">همه خروجی‌ها ←</a></div>
        <div class="table-wrap">
            <table>
                <thead><tr><th>کاربر</th><th>رزولوشن</th><th>وضعیت</th><th>زمان</th></tr></thead>
                <tbody>
                <?php if (!$recentExports): ?>
                    <tr><td colspan="4" class="table-empty">هنوز خروجی‌ای ثبت نشده است.</td></tr>
                <?php endif; ?>
                <?php foreach ($recentExports as $row): ?>
                    <tr>
                        <td><?= e($row['display_name'] ?: substr($row['public_id'], 0, 10)) ?></td>
                        <td class="mono"><?= e($row['resolution'] ?: '—') ?></td>
                        <td><span class="badge <?= $row['status'] === 'success' ? 'badge-success' : ($row['status'] === 'failed' ? 'badge-danger' : 'badge-warn') ?>"><?= e($row['status']) ?></span></td>
                        <td class="mono"><?= e(jdate($row['created_at'], 'm/d H:i')) ?></td>
                    </tr>
                <?php endforeach; ?>
                </tbody>
            </table>
        </div>
    </div>
</div>

<?php admin_footer(); ?>
