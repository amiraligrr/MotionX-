<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
$lang = landing_lang();
$GLOBALS['MX_LANG'] = $lang;
$copy = [
    'fa' => [
        'title' => 'شرایط استفاده',
        'lead' => 'با استفاده از MotionX و خرید اشتراک، با شرایط زیر موافقت می‌کنی.',
        'sections' => [
            ['مجوز استفاده', 'MotionX یک مجوز شخصی و غیرانحصاری برای استفاده از اپ می‌دهد. بازتوزیع، مهندسی معکوس برای دور زدن اشتراک، یا استفاده تجاری از دارایی‌های برند بدون اجازه مجاز نیست.'],
            ['اشتراک و تمدید', 'اشتراک ماهانه و سالانه از طریق مایکت یا بازار خریداری می‌شود. تمدید، لغو و بازپرداخت تابع قوانین همان فروشگاه است. وضعیت اشتراک در اپ بررسی می‌شود.'],
            ['واترمارک', 'خروجی رایگان شامل واترمارک MotionX است. اشتراک فعال واترمارک را از فریم‌های خروجی حذف می‌کند. حذف واترمارک در پیش‌نمایش به‌تنهایی ملاک نیست.'],
            ['محتوای کاربر', 'مسئولیت رسانه، حق نشر، موسیقی و محتوایی که وارد می‌کنی با توست. از MotionX برای نقض حقوق دیگران استفاده نکن.'],
            ['خروجی AI', 'خروجی ابزارهای هوش مصنوعی ممکن است ناقص باشد. قبل از انتشار، نتیجه را بازبینی کن. MotionX کیفیت مطلق یا مناسب بودن برای یک هدف خاص را تضمین نمی‌کند.'],
            ['تغییر سرویس', 'امکانات ممکن است به‌مرور بهبود یا تغییر کنند. قابلیت‌هایی که دستگاه از آن‌ها پشتیبانی نمی‌کند (مثل 4K یا HEVC) به‌صورت شفاف محدود می‌شوند.'],
            ['پشتیبانی', 'برای مشکل خرید، لینک فروشگاه، یا حذف داده با پشتیبانی تماس بگیر.'],
        ],
    ],
    'en' => [
        'title' => 'Terms of Use',
        'lead' => 'By using MotionX and purchasing a subscription, you agree to these terms.',
        'sections' => [
            ['License', 'MotionX grants a personal, non-exclusive license to use the app. Redistribution, subscription-bypass reverse engineering, or commercial use of brand assets without permission is not allowed.'],
            ['Subscriptions and renewal', 'Monthly and annual subscriptions are purchased through Myket or Bazaar. Renewal, cancellation and refunds follow that store’s rules. Entitlement is checked in the app.'],
            ['Watermark', 'Free exports contain a MotionX watermark. An active subscription removes the watermark from rendered frames. Hiding it in the preview alone is not sufficient.'],
            ['User content', 'You are responsible for the media, copyrights, music and content you import. Do not use MotionX to infringe the rights of others.'],
            ['AI output', 'AI output may be imperfect. Review it before publishing. MotionX does not guarantee absolute quality or fitness for a particular purpose.'],
            ['Service changes', 'Features may improve or change over time. Capabilities the device cannot support (such as 4K or HEVC) are clearly limited rather than advertised as available.'],
            ['Support', 'For purchase issues, store links or data deletion, contact support.'],
        ],
    ],
];
$c = $copy[$lang];
landing_head($lang, $c['title'] . ' — MotionX', $c['lead']);
?>
<div class="container prose">
    <span class="eyebrow"><span class="eyebrow-dot"></span>MotionX · <?= e(t('terms', $lang)) ?></span>
    <h1><?= e($c['title']) ?></h1>
    <p class="prose-lead"><?= e($c['lead']) ?></p>
    <p class="updated"><?= $lang === 'fa' ? 'آخرین به‌روزرسانی: آذر ۱۴۰۵' : 'Last updated: December 2026' ?></p>
    <?php foreach ($c['sections'] as [$heading, $body]): ?>
        <h2><?= e($heading) ?></h2>
        <p><?= e($body) ?></p>
    <?php endforeach; ?>
    <h2><?= e(t('contact', $lang)) ?></h2>
    <p><a href="mailto:<?= e(setting('support_email', 'support@amiraligrr.ir')) ?>"><?= e(setting('support_email', 'support@amiraligrr.ir')) ?></a></p>
</div>
<?php landing_footer($lang); ?>
