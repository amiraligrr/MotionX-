<?php
declare(strict_types=1);

function landing_head(string $lang, string $title, string $description): void
{
    $dir = $lang === 'fa' ? 'rtl' : 'ltr';
    $other = $lang === 'fa' ? 'en' : 'fa';
    $page = basename((string)($_SERVER['SCRIPT_NAME'] ?? 'index.php'));
    $base = $page === 'index.php' ? '' : $page;
    $canonical = $lang === 'en' ? url($base . '?lang=en') : url($base);
    $faUrl = url($base . ($base === '' ? '' : '?lang=fa'));
    $enUrl = url($base . '?lang=en');
    $site = 'MotionX';
    $logo = asset('img/icon-512.png');
    $graph = [
        [
            '@type' => 'Organization',
            '@id' => url() . '#organization',
            'name' => $site,
            'url' => url(),
            'logo' => $logo,
            'sameAs' => [setting('github_url', 'https://github.com/amiraligrr/MotionX-')],
            'founder' => ['@type' => 'Person', 'name' => 'Amiraligrr'],
        ],
        [
            '@type' => 'WebSite',
            '@id' => url() . '#website',
            'url' => url(),
            'name' => $site,
            'inLanguage' => ['fa-IR', 'en-US'],
            'publisher' => ['@id' => url() . '#organization'],
        ],
        [
            '@type' => 'MobileApplication',
            '@id' => url() . '#app',
            'name' => $site,
            'operatingSystem' => 'Android 8.0+',
            'applicationCategory' => 'MultimediaApplication',
            'applicationSubCategory' => 'Video Editor, 3D Animation & Motion Graphics',
            'description' => $description,
            'image' => asset('img/og-image.png'),
            'softwareVersion' => '0.3',
            'inLanguage' => ['fa-IR', 'en-US'],
            'featureList' => [
                'Video editor with multi-layer timeline',
                '3D Studio with OpenGL ES 3 PBR viewport',
                'GLB / glTF / OBJ / STL model import',
                'Per-parameter keyframes and Bézier curve editor',
                'Rotational and translational motion blur',
                '30+ GPU effects',
                'On-device AI tools',
                '4K video export and PNG/JPEG still render',
                'Persian RTL and English UI',
            ],
            'offers' => [
                '@type' => 'Offer',
                'price' => '0',
                'priceCurrency' => 'IRR',
                'description' => $lang === 'fa' ? 'نسخه رایگان با خروجی واترمارک‌دار' : 'Free plan with watermarked exports',
            ],
            'publisher' => ['@id' => url() . '#organization'],
        ],
    ];
    $jsonLd = json_encode(['@context' => 'https://schema.org', '@graph' => $graph], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    ?>
<!doctype html>
<html lang="<?= e($lang === 'fa' ? 'fa-IR' : 'en') ?>" dir="<?= e($dir) ?>" data-theme="dark" class="no-js">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
    <meta name="theme-color" content="#06070b">
    <title><?= e($title) ?></title>
    <meta name="description" content="<?= e($description) ?>">
    <meta name="keywords" content="<?= e(t('seo_keywords', $lang)) ?>">
    <meta name="author" content="Amiraligrr">
    <meta name="robots" content="index, follow, max-image-preview:large, max-snippet:-1">
    <link rel="canonical" href="<?= e($canonical) ?>">
    <link rel="alternate" hreflang="fa" href="<?= e($faUrl) ?>">
    <link rel="alternate" hreflang="fa-IR" href="<?= e($faUrl) ?>">
    <link rel="alternate" hreflang="en" href="<?= e($enUrl) ?>">
    <link rel="alternate" hreflang="x-default" href="<?= e(url($base)) ?>">
    <meta property="og:site_name" content="MotionX">
    <meta property="og:locale" content="<?= $lang === 'fa' ? 'fa_IR' : 'en_US' ?>">
    <meta property="og:locale:alternate" content="<?= $lang === 'fa' ? 'en_US' : 'fa_IR' ?>">
    <meta property="og:title" content="<?= e($title) ?>">
    <meta property="og:description" content="<?= e($description) ?>">
    <meta property="og:type" content="website">
    <meta property="og:url" content="<?= e($canonical) ?>">
    <meta property="og:image" content="<?= e(asset('img/og-image.png')) ?>">
    <meta property="og:image:width" content="1200">
    <meta property="og:image:height" content="630">
    <meta property="og:image:alt" content="MotionX — Android video, photo and 3D studio">
    <meta name="twitter:card" content="summary_large_image">
    <meta name="twitter:title" content="<?= e($title) ?>">
    <meta name="twitter:description" content="<?= e($description) ?>">
    <meta name="twitter:image" content="<?= e(asset('img/og-image.png')) ?>">
    <link rel="icon" href="<?= e(asset('img/favicon.ico')) ?>" sizes="any">
    <link rel="icon" type="image/png" sizes="32x32" href="<?= e(asset('img/favicon-32.png')) ?>">
    <link rel="icon" type="image/png" sizes="16x16" href="<?= e(asset('img/favicon-16.png')) ?>">
    <link rel="apple-touch-icon" href="<?= e(asset('img/apple-touch-icon.png')) ?>">
    <link rel="manifest" href="<?= e(url('manifest.webmanifest')) ?>">
    <link rel="preload" href="<?= e(asset('fonts/vazirmatn.ttf')) ?>" as="font" type="font/ttf" crossorigin>
    <link rel="preload" href="<?= e(asset('fonts/space-grotesk.ttf')) ?>" as="font" type="font/ttf" crossorigin>
    <link rel="stylesheet" href="<?= e(asset('css/site.css')) ?>?v=3">
    <script type="application/ld+json"><?= $jsonLd ?></script>
    <?php if (!empty($GLOBALS['MX_FAQ_JSONLD'])): ?>
    <script type="application/ld+json"><?= $GLOBALS['MX_FAQ_JSONLD'] ?></script>
    <?php endif; ?>
    <script>
    (function () {
        document.documentElement.classList.remove('no-js');
        try {
            var saved = localStorage.getItem('mx-theme');
            if (saved === 'light' || saved === 'dark') document.documentElement.setAttribute('data-theme', saved);
        } catch (e) {}
    })();
    </script>
</head>
<body>
<a class="skip-link" href="#main"><?= $lang === 'fa' ? 'رفتن به محتوا' : 'Skip to content' ?></a>
<div class="aurora" aria-hidden="true">
    <span class="orb orb-violet"></span>
    <span class="orb orb-cyan"></span>
    <span class="orb orb-magenta"></span>
    <span class="grid-overlay"></span>
</div>
<?php
    $announcement = setting($lang === 'fa' ? 'announcement_fa' : 'announcement_en');
    if ($announcement !== ''):
    ?>
    <div class="announcement" data-announcement>
        <div class="container announcement-inner">
            <span class="announcement-dot"></span>
            <span><?= e($announcement) ?></span>
            <button class="announcement-close" type="button" data-announcement-close aria-label="<?= e(t('close', $lang)) ?>">×</button>
        </div>
    </div>
    <?php endif; ?>
<header class="site-header" data-header>
    <div class="container header-inner">
        <a class="brand" href="<?= e(url()) ?>" aria-label="MotionX">
            <img class="brand-icon" src="<?= e(asset('img/icon-192.png')) ?>" alt="" width="36" height="36" loading="eager">
            <span class="brand-mark">MOTION<span>X</span></span>
        </a>
        <nav class="site-nav" data-nav aria-label="Primary">
            <a href="#features"><?= e(t('nav_features', $lang)) ?></a>
            <a href="#studio3d"><?= e(t('nav_studio3d', $lang)) ?></a>
            <a href="#showcase"><?= e(t('showcase_kicker', $lang)) ?></a>
            <a href="#pricing"><?= e(t('nav_pricing', $lang)) ?></a>
            <a href="#faq"><?= e(t('nav_faq', $lang)) ?></a>
            <a href="#download"><?= e(t('nav_download', $lang)) ?></a>
        </nav>
        <div class="header-actions">
            <a class="ghost-btn small lang-switch" href="<?= e(lang_url($other, $page)) ?>" hreflang="<?= e($other) ?>" lang="<?= e($other) ?>">
                <?= e(t('lang_switch', $lang)) ?>
            </a>
            <button class="icon-btn" type="button" data-theme-toggle aria-label="<?= e(t('theme', $lang)) ?>">
                <svg class="icon-sun" viewBox="0 0 24 24" fill="none" aria-hidden="true"><circle cx="12" cy="12" r="4" stroke="currentColor" stroke-width="1.6"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/></svg>
                <svg class="icon-moon" viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M20 14.4A8 8 0 1 1 9.6 4 6.4 6.4 0 0 0 20 14.4Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/></svg>
            </button>
            <a class="btn btn-primary header-cta" href="#download"><?= e(t('get_app', $lang)) ?></a>
            <button class="icon-btn nav-toggle" type="button" data-nav-toggle aria-label="<?= e(t('menu', $lang)) ?>">
                <svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
            </button>
        </div>
    </div>
</header>
<main id="main">
<?php
}

function landing_footer(string $lang): void
{
    $stores = public_stores();
    $github = setting('github_url', 'https://github.com/amiraligrr/MotionX-');
    $contact = setting('support_email', 'support@amiraligrr.ir');
    ?>
</main>
<footer class="site-footer">
    <div class="container footer-grid">
        <div class="footer-brand">
            <a class="brand" href="<?= e(url()) ?>"><img class="brand-icon" src="<?= e(asset('img/icon-192.png')) ?>" alt="" width="34" height="34" loading="lazy"><span class="brand-mark">MOTION<span>X</span></span></a>
            <p><?= e(t('footer_tagline', $lang)) ?></p>
            <p class="footer-attribution"><?= e(t('footer_made', $lang)) ?></p>
            <div class="footer-stores">
                <?php foreach (['myket', 'bazaar'] as $storeKey): ?>
                    <?php if (($stores[$storeKey]['is_active'] ?? '0') === '1'): ?>
                        <a class="store-mini" href="<?= e(url('download.php?store=' . $storeKey)) ?>" rel="noopener">
                            <?= e(t($storeKey, $lang)) ?>
                        </a>
                    <?php endif; ?>
                <?php endforeach; ?>
            </div>
        </div>
        <div class="footer-col">
            <h4><?= e(t('nav_features', $lang)) ?></h4>
            <a href="#features"><?= e(t('features_kicker', $lang)) ?></a>
            <a href="#studio3d"><?= e(t('nav_studio3d', $lang)) ?></a>
            <a href="#showcase"><?= e(t('showcase_kicker', $lang)) ?></a>
            <a href="#usecases"><?= e(t('usecases_kicker', $lang)) ?></a>
            <a href="#pricing"><?= e(t('nav_pricing', $lang)) ?></a>
            <a href="#download"><?= e(t('nav_download', $lang)) ?></a>
        </div>
        <div class="footer-col">
            <h4><?= e(t('nav_faq', $lang)) ?></h4>
            <a href="<?= e(url('privacy.php' . ($lang === 'en' ? '?lang=en' : ''))) ?>"><?= e(t('privacy', $lang)) ?></a>
            <a href="<?= e(url('terms.php' . ($lang === 'en' ? '?lang=en' : ''))) ?>"><?= e(t('terms', $lang)) ?></a>
            <a href="mailto:<?= e($contact) ?>"><?= e(t('contact', $lang)) ?></a>
            <a href="<?= e(url('admin/login.php')) ?>"><?= e(t('admin', $lang)) ?></a>
        </div>
        <div class="footer-col">
            <h4>MotionX</h4>
            <a href="<?= e($github) ?>" target="_blank" rel="noopener"><?= e(t('github', $lang)) ?></a>
            <a href="<?= e(lang_url('en')) ?>" hreflang="en" lang="en">English</a>
            <a href="<?= e(lang_url('fa')) ?>" hreflang="fa" lang="fa">فارسی</a>
            <span class="footer-muted">© <?= date('Y') ?> <?= e(t('footer_rights', $lang)) ?></span>
        </div>
    </div>
</footer>
<script src="<?= e(asset('js/site.js')) ?>?v=2" defer></script>
</body>
</html>
<?php
}
