<?php
declare(strict_types=1);
require_once __DIR__ . '/../includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
require_once __DIR__ . '/includes/revenue.php';
require_admin();

$pdo = db();
$rev = admin_revenue_summary($pdo);
$mrr = $rev['mrr'];
$arr = $rev['arr'];
$contract = $rev['contract_value'];
$paidCount = $rev['paid_count'];
$activePremium = $rev['active_premium_count'];
$complimentary = $rev['complimentary_count'];
$arppu = $rev['arppu'];
$demoActive = $rev['demo_active_count'];
$byPlan = $rev['by_plan'];
$byStore = $rev['by_store'];
$months = $rev['months'];

$monthLabels = array_map(static fn ($m) => $m['label'], $months);
$monthValues = array_map(static fn ($m) => (int)round($m['value']), $months);
$planLabels = array_map(static fn ($p) => $p['label'], array_values($byPlan));
$planValues = array_map(static fn ($p) => (int)round($p['mrr']), array_values($byPlan));
$storeLabels = array_map(static fn ($s) => $s['label'], array_values($byStore));
$storeValues = array_map(static fn ($s) => (int)round($s['mrr']), array_values($byStore));

$GLOBALS['ADMIN_CHARTS'] = '
(function(){
  const money = v => Intl.NumberFormat("fa-IR", {notation:"compact", maximumFractionDigits:1}).format(v) + " ت";
  const grid = {color: "rgba(255,255,255,.06)"};
  const tick = {color: "#929caf", font: {family: "Vazirmatn", size: 9}};
  const base = {responsive:true, maintainAspectRatio:false, plugins:{legend:{display:false}, tooltip:{callbacks:{label: c => Intl.NumberFormat("fa-IR").format(c.raw) + " تومان"}}}, scales:{x:{grid:{display:false},ticks:tick},y:{grid:grid,ticks:{...tick, callback: money},beginAtZero:true}}};
  const trendEl = document.getElementById("revenueTrendChart");
  if (trendEl) new Chart(trendEl, {type:"bar", data:{labels:' . json_encode($monthLabels, JSON_UNESCAPED_UNICODE) . ', datasets:[{label:"MRR جدید", data:' . json_encode($monthValues) . ', backgroundColor:"rgba(139,92,246,.62)", hoverBackgroundColor:"#a78bfa", borderRadius:6, barThickness:14}]}, options:base});
  const plansEl = document.getElementById("revenuePlansChart");
  if (plansEl && ' . json_encode(count($planLabels) > 0) . ') new Chart(plansEl, {type:"doughnut", data:{labels:' . json_encode($planLabels, JSON_UNESCAPED_UNICODE) . ', datasets:[{data:' . json_encode($planValues) . ', backgroundColor:["#8b5cf6","#22d3ee","#ffb547","#d946ef","#34d399"], borderWidth:0, hoverOffset:6}]}, options:{responsive:true, maintainAspectRatio:false, cutout:"66%", plugins:{legend:{position:"bottom",labels:{color:"#929caf", boxWidth:8, font:{family:"Vazirmatn", size:9}}}, tooltip:{callbacks:{label: c => c.label + ": " + Intl.NumberFormat("fa-IR").format(c.raw) + " تومان"}}}}});
  const storesEl = document.getElementById("revenueStoresChart");
  if (storesEl && ' . json_encode(count($storeLabels) > 0) . ') new Chart(storesEl, {type:"doughnut", data:{labels:' . json_encode($storeLabels, JSON_UNESCAPED_UNICODE) . ', datasets:[{data:' . json_encode($storeValues) . ', backgroundColor:["#22d3ee","#8b5cf6","#ffb547"], borderWidth:0, hoverOffset:6}]}, options:{responsive:true, maintainAspectRatio:false, cutout:"66%", plugins:{legend:{position:"bottom",labels:{color:"#929caf", boxWidth:8, font:{family:"Vazirmatn", size:9}}}, tooltip:{callbacks:{label: c => c.label + ": " + Intl.NumberFormat("fa-IR").format(c.raw) + " تومان"}}}}});
})();';

admin_header('درآمد و اشتراک‌ها', 'revenue');
?>
<div class="page-head">
    <div>
        <h2>نمای درآمد MotionX</h2>
        <p>درآمد ماهانه تکرارشونده، ارزش قراردادهای فعال و درآمد به تفکیک پلن و فروشگاه — همه بر اساس اشتراک‌های واقعی ثبت‌شده در دیتابیس.</p>
    </div>
    <div class="page-actions">
        <a class="btn-admin" href="index.php">بازگشت به داشبورد</a>
        <a class="btn-admin btn-primary-admin" href="plans.php">مدیریت قیمت پلن‌ها</a>
    </div>
</div>

<div class="revenue-note">
    <span>
        <strong>روش محاسبه:</strong> MRR از اشتراک‌های فعال و پرداختی غیرنمونه با فروشگاه مایکت/بازار و قیمت پلن بیشتر از صفر محاسبه می‌شود
        (پلن سالانه تقسیم بر ۱۲). اشتراک‌های اهدایی ادمین، کاربران رایگان و داده‌های نمونه در درآمد محاسبه نمی‌شوند.
        هنوز درگاه پرداخت/جدول تراکنش متصل نیست، بنابراین این اعداد «درآمد قراردادی جاری» هستند، نه گزارش تسویه بانکی.
        <?php if ($demoActive > 0): ?>
            <br>در حال حاضر <strong><?= e(fa_number((string)$demoActive)) ?></strong> اشتراک نمونه فعال نیز در سیستم است که کنار گذاشته شده؛ برای حذف داده نمونه به <a href="settings.php">تنظیمات</a> بروید.
        <?php endif; ?>
    </span>
</div>

<div class="revenue-hero">
    <div class="stat-card" style="--stat-color:#8b5cf6">
        <span class="stat-icon"><?= admin_icon('revenue') ?></span>
        <span class="stat-label">درآمد ماهانه تکرارشونده (MRR)</span>
        <div class="stat-value money"><?= e(revenue_toman($mrr)) ?> <small style="font-size:10px;color:var(--muted);font-weight:400">تومان</small></div>
        <div class="stat-foot">سالانه‌شده (ARR): <span class="money"><?= e(revenue_toman($arr)) ?></span> تومان</div>
    </div>
    <div class="stat-card" style="--stat-color:#22d3ee">
        <span class="stat-icon"><?= admin_icon('plans') ?></span>
        <span class="stat-label">ارزش کل قراردادهای فعال</span>
        <div class="stat-value money"><?= e(revenue_toman($contract)) ?> <small style="font-size:10px;color:var(--muted);font-weight:400">تومان</small></div>
        <div class="stat-foot">جمع مبلغ کامل پلن‌های فعال (ماهانه + سالانه)</div>
    </div>
    <div class="stat-card" style="--stat-color:#34d399">
        <span class="stat-icon"><?= admin_icon('users') ?></span>
        <span class="stat-label">مشترک پرداختی فعال</span>
        <div class="stat-value"><?= e(fa_number((string)$paidCount)) ?></div>
        <div class="stat-foot">ARPPU ماهانه: <span class="money"><?= e(revenue_toman($arppu)) ?></span> تومان</div>
    </div>
    <div class="stat-card" style="--stat-color:#ffb547">
        <span class="stat-icon"><?= admin_icon('stores') ?></span>
        <span class="stat-label">کل ویژه فعال (شامل اهدایی)</span>
        <div class="stat-value"><?= e(fa_number((string)$activePremium)) ?></div>
        <div class="stat-foot">پرداختی: <?= e(fa_number((string)$paidCount)) ?> · اهدایی ادمین: <?= e(fa_number((string)$complimentary)) ?></div>
    </div>
</div>

<div class="dashboard-grid">
    <div class="panel">
        <div class="panel-head"><h3>درآمد ماهانه اشتراک‌های شروع‌شده · ۱۲ ماه</h3><span>تومان</span></div>
        <div class="chart-wrap small"><canvas id="revenueTrendChart"></canvas></div>
    </div>
    <div class="panel">
        <div class="panel-head"><h3>سهم پلن‌ها از MRR</h3><span>فعال پرداختی</span></div>
        <div class="chart-wrap small"><canvas id="revenuePlansChart"></canvas></div>
    </div>
</div>

<div class="dashboard-grid two" style="margin-top:12px">
    <div class="panel">
        <div class="panel-head"><h3>تفکیک پلن‌ها</h3><span>تعداد و سهم درآمد</span></div>
        <div class="plan-share">
            <?php if (!$byPlan): ?>
                <p style="color:var(--muted);font-size:11px">هنوز اشتراک پرداختی فعالی ثبت نشده است.</p>
            <?php endif; ?>
            <?php foreach ($byPlan as $plan): ?>
                <?php $share = $mrr > 0 ? ($plan['mrr'] / $mrr) * 100 : 0; ?>
                <div class="plan-share-row">
                    <span><?= e($plan['label']) ?> <small style="color:var(--muted)">(<?= e(fa_number((string)$plan['count'])) ?>)</small></span>
                    <span class="plan-share-bar"><i style="width:<?= e(number_format($share, 1, '.', '')) ?>%"></i></span>
                    <strong class="money"><?= e(number_format($share, 1)) ?>٪</strong>
                </div>
            <?php endforeach; ?>
        </div>
    </div>
    <div class="panel">
        <div class="panel-head"><h3>سهم فروشگاه‌ها از MRR</h3><span>مایکت / بازار</span></div>
        <div class="chart-wrap small"><canvas id="revenueStoresChart"></canvas></div>
    </div>
</div>

<div class="revenue-card-head"><h3>اشتراک‌های پرداختی فعال</h3><span>مبنای محاسبه MRR · مرتب‌شده بر اساس نزدیک‌ترین انقضا</span></div>
<div class="panel">
    <div class="table-wrap">
        <table>
            <thead><tr><th>کاربر</th><th>پلن</th><th>فروشگاه</th><th>وضعیت</th><th>شروع</th><th>انقضا</th><th>ارزش ماهانه (تومان)</th><th>ارزش قرارداد (تومان)</th></tr></thead>
            <tbody>
            <?php if (!$rev['paid_rows']): ?>
                <tr><td colspan="8" class="table-empty">هنوز اشتراک پرداختی فعال غیرنمونه‌ای وجود ندارد. پس از خرید واقعی از مایکت/بازار یا ثبت اشتراک با فروشگاه و پلن قیمت‌دار، این جدول پر می‌شود.</td></tr>
            <?php endif; ?>
            <?php foreach ($rev['paid_rows'] as $row): ?>
                <tr>
                    <td><a href="user.php?id=<?= (int)$row['user_id'] ?>"><?= e($row['display_name'] ?: substr((string)$row['public_id'], 0, 10)) ?></a></td>
                    <td><?= e($row['plan_title_fa'] ?: $row['plan_code'] ?: '—') ?> <small class="mono"><?= e($row['period'] ?? '') ?></small></td>
                    <td><?= e($row['store'] === 'myket' ? 'مایکت' : ($row['store'] === 'bazaar' ? 'بازار' : (string)$row['store'])) ?></td>
                    <td><span class="badge <?= $row['status'] === 'grace' ? 'badge-warn' : 'badge-success' ?>"><?= e($row['status']) ?></span></td>
                    <td class="mono"><?= e(jdate((string)$row['starts_at'], 'Y/m/d')) ?></td>
                    <td class="mono"><?= e(jdate((string)$row['expires_at'], 'Y/m/d')) ?></td>
                    <td class="money"><?= e(revenue_toman($row['monthly_value'])) ?></td>
                    <td class="money"><?= e(revenue_toman((int)$row['price_toman'])) ?></td>
                </tr>
            <?php endforeach; ?>
            </tbody>
        </table>
    </div>
</div>

<div class="revenue-card-head"><h3>سایر اشتراک‌های ویژه فعال</h3><span>اهدیی ادمین یا بدون قیمت — بدون اثر در درآمد</span></div>
<div class="panel">
    <div class="table-wrap">
        <table>
            <thead><tr><th>کاربر</th><th>پلن</th><th>فروشگاه / منبع</th><th>وضعیت</th><th>انقضا</th><th>یادداشت</th></tr></thead>
            <tbody>
            <?php
            $otherRows = array_values(array_filter($rev['rows'], static fn ($r) => !revenue_subscription_is_paid($r)));
            ?>
            <?php if (!$otherRows): ?>
                <tr><td colspan="6" class="table-empty">موردی وجود ندارد.</td></tr>
            <?php endif; ?>
            <?php foreach ($otherRows as $row): ?>
                <tr>
                    <td><a href="user.php?id=<?= (int)$row['user_id'] ?>"><?= e($row['display_name'] ?: substr((string)$row['public_id'], 0, 10)) ?></a></td>
                    <td><?= e($row['plan_title_fa'] ?: '—') ?></td>
                    <td><?= e((string)$row['store']) ?></td>
                    <td><span class="badge badge-success"><?= e($row['status']) ?></span></td>
                    <td class="mono"><?= e(jdate((string)$row['expires_at'], 'Y/m/d')) ?></td>
                    <td><?= $row['store'] === 'admin' ? 'اهدایی ادمین — در درآمد محاسبه نمی‌شود' : 'بدون قیمت/پلن معتبر' ?></td>
                </tr>
            <?php endforeach; ?>
            </tbody>
        </table>
    </div>
</div>

<div class="revenue-card-head"><h3>همه اشتراک‌های فعال</h3><span>شامل پرداختی و اهدایی · <?= e(fa_number((string)$activePremium)) ?> مورد</span></div>
<div class="panel">
    <div class="table-wrap">
        <table>
            <thead><tr><th>کاربر</th><th>پلن</th><th>فروشگاه</th><th>وضعیت</th><th>شروع</th><th>انقضا</th><th>نوع</th></tr></thead>
            <tbody>
            <?php if (!$rev['rows']): ?>
                <tr><td colspan="7" class="table-empty">هیچ اشتراک فعال غیرنمونه‌ای وجود ندارد.</td></tr>
            <?php endif; ?>
            <?php foreach ($rev['rows'] as $row): ?>
                <tr>
                    <td><a href="user.php?id=<?= (int)$row['user_id'] ?>"><?= e($row['display_name'] ?: substr((string)$row['public_id'], 0, 10)) ?></a></td>
                    <td><?= e($row['plan_title_fa'] ?: '—') ?></td>
                    <td><?= e((string)$row['store']) ?></td>
                    <td><span class="badge badge-success"><?= e($row['status']) ?></span></td>
                    <td class="mono"><?= e(jdate((string)$row['starts_at'], 'Y/m/d')) ?></td>
                    <td class="mono"><?= e(jdate((string)$row['expires_at'], 'Y/m/d')) ?></td>
                    <td><?= revenue_subscription_is_paid($row) ? '<span class="badge badge-success">پرداختی</span>' : '<span class="badge">اهدایی / بدون درآمد</span>' ?></td>
                </tr>
            <?php endforeach; ?>
            </tbody>
        </table>
    </div>
</div>
<p style="color:var(--muted);font-size:10px;margin-top:12px">آخرین محاسبه: <?= e(jdate($rev['generated_at'])) ?> · این صفحه فقط داده واقعی دیتابیس را نمایش می‌دهد و هیچ عدد ساختگی تولید نمی‌کند.</p>
<?php admin_footer(); ?>
