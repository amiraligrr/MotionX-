<?php
declare(strict_types=1);

/**
 * Revenue analytics derived from real subscription records.
 *
 * The database has no payment gateway ledger yet, so revenue is computed strictly
 * from active non-demo store subscriptions (store = myket/bazaar, plan price > 0).
 * Admin grants and free/demo users are excluded so the numbers are never fabricated.
 * Monthly Recurring Revenue (MRR) counts annual plans as price / 12.
 */
function revenue_subscription_is_paid(array $subscription): bool
{
    $store = (string)($subscription['store'] ?? 'none');
    $price = (int)($subscription['price_toman'] ?? 0);
    return in_array($store, ['myket', 'bazaar'], true) && $price > 0;
}

function revenue_monthly_value(array $subscription): float
{
    if (!revenue_subscription_is_paid($subscription)) {
        return 0.0;
    }
    $price = (float)(int)$subscription['price_toman'];
    return ($subscription['period'] ?? 'monthly') === 'annual' ? $price / 12.0 : $price;
}

function admin_revenue_summary(PDO $pdo): array
{
    $rows = $pdo->query(
        "SELECT s.*, p.code AS plan_code, p.period, p.price_toman, p.title_fa, p.title_en, p.title_fa AS plan_title_fa,
                u.display_name, u.public_id, u.email, u.locale, u.store AS user_store, u.is_demo
         FROM subscriptions s
         JOIN users u ON u.id = s.user_id
         LEFT JOIN plans p ON p.id = s.plan_id
         WHERE s.status IN ('active','grace') AND s.expires_at > NOW() AND u.is_demo = 0
         ORDER BY s.expires_at ASC"
    )->fetchAll();

    $demoActive = (int)$pdo->query(
        "SELECT COUNT(*) FROM subscriptions s JOIN users u ON u.id = s.user_id
         WHERE s.status IN ('active','grace') AND s.expires_at > NOW() AND u.is_demo = 1"
    )->fetchColumn();

    $mrr = 0.0;
    $contract = 0.0;
    $paidRows = [];
    $byPlan = [];
    $byStore = [];
    $months = [];
    for ($i = 11; $i >= 0; $i--) {
        $key = date('Y-m', strtotime("-$i months"));
        $months[$key] = ['label' => jdate(date('Y-m-01', strtotime("-$i months")), 'Y/m'), 'value' => 0.0, 'count' => 0];
    }

    foreach ($rows as $row) {
        if (!revenue_subscription_is_paid($row)) {
            continue;
        }
        $monthly = revenue_monthly_value($row);
        $price = (float)(int)$row['price_toman'];
        $mrr += $monthly;
        $contract += $price;
        $paidRows[] = $row + ['monthly_value' => $monthly];

        $planKey = (string)($row['plan_code'] ?? 'custom');
        if (!isset($byPlan[$planKey])) {
            $byPlan[$planKey] = ['label' => (string)($row['plan_title_fa'] ?? $planKey), 'count' => 0, 'mrr' => 0.0];
        }
        $byPlan[$planKey]['count']++;
        $byPlan[$planKey]['mrr'] += $monthly;

        $storeKey = (string)($row['store'] ?? 'none');
        if (!isset($byStore[$storeKey])) {
            $byStore[$storeKey] = ['label' => $storeKey === 'myket' ? 'مایکت' : ($storeKey === 'bazaar' ? 'بازار' : $storeKey), 'count' => 0, 'mrr' => 0.0];
        }
        $byStore[$storeKey]['count']++;
        $byStore[$storeKey]['mrr'] += $monthly;

        $startKey = date('Y-m', strtotime((string)$row['starts_at']));
        if (isset($months[$startKey])) {
            $months[$startKey]['value'] += $monthly;
            $months[$startKey]['count']++;
        }
    }

    $paidCount = count($paidRows);
    $activePremiumCount = count($rows);
    $adminGranted = 0;
    foreach ($rows as $row) {
        if (!revenue_subscription_is_paid($row)) {
            $adminGranted++;
        }
    }
    uasort($byPlan, static fn ($a, $b) => $b['mrr'] <=> $a['mrr']);
    arsort($byStore);

    return [
        'rows' => $rows,
        'paid_rows' => $paidRows,
        'mrr' => $mrr,
        'arr' => $mrr * 12.0,
        'contract_value' => $contract,
        'paid_count' => $paidCount,
        'active_premium_count' => $activePremiumCount,
        'complimentary_count' => $adminGranted,
        'arppu' => $paidCount > 0 ? $mrr / $paidCount : 0.0,
        'by_plan' => $byPlan,
        'by_store' => $byStore,
        'months' => array_values($months),
        'demo_active_count' => $demoActive,
        'generated_at' => date('Y-m-d H:i:s'),
    ];
}

function revenue_toman(float|int $amount): string
{
    return number_format((float)$amount, 0, '.', ',');
}
