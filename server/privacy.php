<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';
$lang = landing_lang();
$GLOBALS['MX_LANG'] = $lang;
$copy = [
    'fa' => [
        'title' => 'حریم خصوصی MotionX',
        'lead' => 'این سند توضیح می‌دهد MotionX چه داده‌ای را روی دستگاه نگه می‌دارد، چه چیزی را به سرور می‌فرستد و چگونه می‌توانی کنترل کامل داشته باشی.',
        'sections' => [
            ['ویرایش محلی', 'ویدیو، عکس، پروژه‌ها و رسانه‌های اصلی روی دستگاه تو پردازش و نگهداری می‌شوند. MotionX فایل اصلی گالری را تغییر نمی‌دهد.'],
            ['داده‌ای که به سرور می‌رود', 'برای مدیریت اشتراک و آمار پایه، ممکن است شناسه دستگاه، زبان، نسخه اپ، فروشگاه نصب، رویدادهای خروجی و وضعیت اشتراک ثبت شود. رسانه یا محتوای پروژه بدون رضایت صریح برای یک کار ابری آپلود نمی‌شود.'],
            ['هوش مصنوعی', 'ابزارهای AI فعلی روی دستگاه اجرا می‌شوند. اگر در آینده یک کار ابری فعال شود، قبل از هر آپلود رضایت صریح گرفته می‌شود و نوع داده و مقصد نمایش داده می‌شود.'],
            ['خرید و اشتراک', 'خرید از مایکت یا بازار انجام می‌شود و توکن خرید برای بررسی وضعیت اشتراک ذخیره می‌شود. توکن خرید یک فروشگاه با فروشگاه دیگر قابل استفاده نیست.'],
            ['امنیت و نگهداری', 'اتصال‌ها با HTTPS محافظت می‌شوند. رمز مدیر با password_hash ذخیره می‌شود. داده‌های تحلیلی حداقل و بدون رسانه شخصی نگهداری می‌شوند.'],
            ['حقوق تو', 'می‌توانی پروژه‌ها را از اپ حذف کنی و برای حذف داده حساب/دستگاه با پشتیبانی تماس بگیری. حذف پروژه، فایل اصلی گالری را حذف نمی‌کند.'],
        ],
    ],
    'en' => [
        'title' => 'MotionX Privacy',
        'lead' => 'This page explains what MotionX keeps on your device, what it sends to the server, and how you stay in control.',
        'sections' => [
            ['Local editing', 'Videos, photos, projects and source media are processed and stored on your device. MotionX never modifies the original gallery file.'],
            ['Data sent to the server', 'For subscription management and basic analytics, the server may receive a device identifier, language, app version, store, export events and entitlement status. Media and project contents are never uploaded without explicit consent for a remote AI job.'],
            ['AI', 'Current AI tools run on device. If a remote AI job is enabled in the future, explicit consent is requested before every upload and the data type and destination are shown.'],
            ['Purchases and subscriptions', 'Purchases are made through Myket or Bazaar, and the purchase token is stored to verify entitlement. A token from one store is not valid for the other store.'],
            ['Security and retention', 'Connections use HTTPS. Admin passwords are stored with password_hash. Analytics are minimal and never contain personal media.'],
            ['Your rights', 'You can delete projects in the app and contact support to delete account/device data. Deleting a project never deletes your gallery original.'],
        ],
    ],
];
$c = $copy[$lang];
landing_head($lang, $c['title'] . ' — MotionX', $c['lead']);
?>
<div class="container prose">
    <span class="eyebrow"><span class="eyebrow-dot"></span>MotionX · <?= e(t('privacy', $lang)) ?></span>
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
