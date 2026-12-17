<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/layout.php';

$lang = landing_lang();
$GLOBALS['MX_LANG'] = $lang;
$plans = public_plans();
$stores = public_stores();
$heroTitle = setting('hero_title_' . $lang);
$heroSub = setting('hero_sub_' . $lang);
$siteTitle = setting('site_title_' . $lang, '');
if ($siteTitle === '') {
    $siteTitle = t('seo_title', $lang);
}
$siteDesc = setting('site_tagline_' . $lang, '');
if ($siteDesc === '') {
    $siteDesc = t('seo_desc', $lang);
}

// FAQ structured data for rich results in both languages.
$faqEntities = [];
for ($i = 1; $i <= 8; $i++) {
    $faqEntities[] = [
        '@type' => 'Question',
        'name' => t('faq_q' . $i, $lang),
        'acceptedAnswer' => ['@type' => 'Answer', 'text' => t('faq_a' . $i, $lang)],
    ];
}
$GLOBALS['MX_FAQ_JSONLD'] = json_encode(
    ['@context' => 'https://schema.org', '@type' => 'FAQPage', 'mainEntity' => $faqEntities],
    JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES
);

landing_head($lang, $siteTitle, $siteDesc);

function icon_svg(string $name): string
{
    $paths = [
        'video' => '<rect x="3" y="6" width="13" height="12" rx="3" stroke="currentColor" stroke-width="1.6"/><path d="m16 10 5-3v10l-5-3" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
        'sparkles' => '<path d="M12 3.5 13.7 9l5.3 1.7-5.3 1.8L12 18l-1.7-5.5L5 10.7 10.3 9 12 3.5Z" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round"/><path d="M19 16.5l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8.8-2.2Z" fill="currentColor"/>',
        'cpu' => '<rect x="6" y="6" width="12" height="12" rx="3" stroke="currentColor" stroke-width="1.6"/><path d="M9 1.5v3M15 1.5v3M9 19.5v3M15 19.5v3M1.5 9h3M1.5 15h3M19.5 9h3M19.5 15h3" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/><rect x="10" y="10" width="4" height="4" rx="1" fill="currentColor"/>',
        'photo' => '<rect x="3" y="4" width="18" height="16" rx="3" stroke="currentColor" stroke-width="1.6"/><circle cx="9" cy="10" r="2" stroke="currentColor" stroke-width="1.4"/><path d="m4 18 5.5-5 4 3.2L17 13l3 3.5" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
        'timeline' => '<path d="M3 5h18M3 12h18M3 19h18" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/><rect x="5" y="3.2" width="6" height="3.6" rx="1" fill="currentColor"/><rect x="10" y="10.2" width="8" height="3.6" rx="1" fill="currentColor"/><rect x="6" y="17.2" width="5" height="3.6" rx="1" fill="currentColor"/>',
        'shield' => '<path d="M12 2.8 19 6v5.2c0 4.4-2.9 7.8-7 10-4.1-2.2-7-5.6-7-10V6l7-3.2Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><path d="m9 11.8 2 2 4-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/>',
        'play' => '<path d="M9 7.5v9l7-4.5-7-4.5Z" fill="currentColor"/>',
        'check' => '<path d="m5 12.5 4.2 4.2L19 7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
        'arrow' => '<path d="M5 12h14M13 6l6 6-6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
        'mobile' => '<rect x="6" y="2.5" width="12" height="19" rx="3" stroke="currentColor" stroke-width="1.6"/><path d="M10 18.5h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/>',
        'cube' => '<path d="M12 2.6 20 7v10l-8 4.4L4 17V7l8-4.4Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><path d="M4.3 7.2 12 11.6l7.7-4.4M12 11.6v9.6" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
        'layers' => '<path d="m12 3 9 4.8-9 4.8-9-4.8L12 3Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><path d="m3 12.2 9 4.8 9-4.8M3 16.4l9 4.8 9-4.8" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
        'blur' => '<circle cx="12" cy="12" r="3.2" fill="currentColor"/><circle cx="12" cy="12" r="6.4" stroke="currentColor" stroke-width="1.4" stroke-dasharray="2.6 3.4"/><circle cx="12" cy="12" r="9.4" stroke="currentColor" stroke-width="1.2" stroke-dasharray="1.5 4.5"/>',
        'keyframe' => '<path d="M12 3.2 20.8 12 12 20.8 3.2 12 12 3.2Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><path d="M12 8.4 15.6 12 12 15.6 8.4 12 12 8.4Z" fill="currentColor"/>',
        'palette' => '<path d="M12 3a9 9 0 1 0 0 18c1.5 0 2.2-.9 2.2-2 0-1.1-.8-1.8-.8-2.7 0-1 .8-1.6 2-1.6h2.1c1.9 0 3.5-1.4 3.5-3.6C21 6.6 17 3 12 3Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><circle cx="8" cy="10" r="1.3" fill="currentColor"/><circle cx="12" cy="7.4" r="1.3" fill="currentColor"/><circle cx="16" cy="10" r="1.3" fill="currentColor"/>',
        'light' => '<path d="M9 18h6M10 21h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/><path d="M12 3a6 6 0 0 0-3.6 10.8c.7.5 1.1 1.2 1.1 2h5c0-.8.4-1.5 1.1-2A6 6 0 0 0 12 3Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
        'camera' => '<rect x="3" y="6.5" width="12.5" height="11" rx="2.6" stroke="currentColor" stroke-width="1.6"/><path d="m15.5 10.5 5-3v9l-5-3" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><circle cx="7.4" cy="9.6" r="1.4" fill="currentColor"/>',
        'import' => '<path d="M12 3v12m0 0 4.2-4.2M12 15l-4.2-4.2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/><path d="M4 16.5V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/>',
        'render' => '<rect x="3" y="4" width="18" height="14" rx="3" stroke="currentColor" stroke-width="1.6"/><path d="M8 21h8M12 18v3" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/><path d="M9.5 8.8v4.4l3.8-2.2-3.8-2.2Z" fill="currentColor"/>',
        'globe' => '<circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="1.6"/><path d="M3.4 12h17.2M12 3c2.6 2.4 4 5.5 4 9s-1.4 6.6-4 9c-2.6-2.4-4-5.5-4-9s1.4-6.6 4-9Z" stroke="currentColor" stroke-width="1.5"/>',
    ];
    return '<svg viewBox="0 0 24 24" fill="none" aria-hidden="true">' . ($paths[$name] ?? $paths['sparkles']) . '</svg>';
}

function store_buttons(array $stores, string $lang, string $planCode = ''): string
{
    $html = '';
    foreach (['myket', 'bazaar'] as $key) {
        $store = $stores[$key] ?? null;
        $active = $store && $store['is_active'] === '1' && trim((string)$store['url']) !== '';
        $label = t($key, $lang);
        if ($active) {
            $href = url('download.php?store=' . $key . ($planCode !== '' ? '&plan=' . urlencode($planCode) : ''));
            $html .= '<a class="btn btn-store" href="' . e($href) . '" rel="noopener">' . icon_svg('mobile') . '<span>' . e($label) . '</span></a>';
        } else {
            $html .= '<span class="btn btn-store is-disabled" aria-disabled="true">' . icon_svg('mobile') . '<span>' . e($label) . ' · ' . e(t('coming_soon', $lang)) . '</span></span>';
        }
    }
    return $html;
}
?>
<section class="hero">
    <div class="container hero-grid">
        <div class="hero-copy">
            <span class="eyebrow reveal"><span class="eyebrow-dot"></span><?= e(t('hero_badge', $lang)) ?></span>
            <h1 class="reveal">
                <?= e($heroTitle !== '' ? $heroTitle : t('hero_title', $lang)) ?>
                <span class="gradient-text"><?= e(t('hero_highlight', $lang)) ?></span><?= e(t('hero_title_end', $lang)) ?>
            </h1>
            <p class="hero-sub reveal"><?= e($heroSub !== '' ? $heroSub : t('hero_sub', $lang)) ?></p>
            <div class="hero-actions reveal">
                <a class="btn btn-primary btn-lg" href="#download">
                    <?= e(t('get_app', $lang)) ?>
                    <?= icon_svg('arrow') ?>
                </a>
                <a class="btn btn-ghost btn-lg" href="#studio3d"><?= icon_svg('cube') ?><?= e(t('see_studio3d', $lang)) ?></a>
            </div>
            <div class="hero-stats reveal">
                <div><strong>3D</strong><span><?= e(t('stat_3d', $lang)) ?></span></div>
                <div><strong>4K</strong><span><?= e(t('stat_4k', $lang)) ?></span></div>
                <div><strong>60</strong><span><?= e(t('stat_fps', $lang)) ?></span></div>
                <div><strong>AI</strong><span><?= e(t('stat_ai', $lang)) ?></span></div>
            </div>
            <p class="trust-line reveal"><?= e(t('trusted', $lang)) ?> · <?= e(t('stat_glb', $lang)) ?></p>
        </div>
        <div class="hero-visual reveal" aria-hidden="true">
            <div class="phone-glow"></div>
            <div class="phone">
                <div class="phone-notch"></div>
                <div class="app-screen">
                    <div class="app-top">
                        <span class="app-logo">MOTION<span>X</span></span>
                        <span class="app-pill">3D STUDIO · PBR</span>
                    </div>
                    <div class="app-preview">
                        <span class="preview-glow preview-glow-a"></span>
                        <span class="preview-glow preview-glow-b"></span>
                        <div class="preview-caption"><?= $lang === 'fa' ? 'ایده‌ها در حرکت' : 'Ideas in motion' ?></div>
                        <div class="preview-cube" aria-hidden="true"><i class="cube-top"></i><i class="cube-left"></i><i class="cube-right"></i></div>
                        <div class="selection-box">
                            <span class="handle handle-tl"></span><span class="handle handle-br"></span>
                            <span class="selection-label">◈ 3D</span>
                        </div>
                    </div>
                    <div class="app-layers">
                        <span class="layer-dot violet"></span> Hero Cube · <span class="layer-meta">◆ 0s — 5s</span>
                        <span class="layer-trim"></span>
                    </div>
                    <div class="app-timeline">
                        <span class="timeline-ruler"></span>
                        <div class="lane"><div class="clip clip-video"><i></i><i></i><i></i></div></div>
                        <div class="lane"><div class="clip clip-audio"></div></div>
                        <div class="lane"><div class="clip clip-text"></div></div>
                        <span class="playhead"></span>
                    </div>
                    <div class="app-dock">
                        <span class="dock-plus">+</span>
                        <span class="dock-item">◈</span>
                        <span class="dock-item">✦</span>
                        <span class="dock-item">◆</span>
                    </div>
                </div>
            </div>
            <span class="float-chip chip-a"><?= icon_svg('cube') ?> 3D Studio · PBR</span>
            <span class="float-chip chip-b"><?= icon_svg('blur') ?> Rotational blur</span>
            <span class="float-chip chip-c"><?= icon_svg('import') ?> GLB / glTF import</span>
        </div>
    </div>
</section>

<section class="section" id="features">
    <div class="container">
        <div class="section-head reveal">
            <span class="kicker"><?= e(t('features_kicker', $lang)) ?></span>
            <h2><?= e(t('features_title', $lang)) ?></h2>
            <p><?= e(t('features_sub', $lang)) ?></p>
        </div>
        <div class="feature-grid feature-grid-4">
            <?php
            $features = [
                ['video', 'feature_video_title', 'feature_video_desc'],
                ['cube', 'feature_3d_title', 'feature_3d_desc'],
                ['sparkles', 'feature_effects_title', 'feature_effects_desc'],
                ['blur', 'feature_motion_title', 'feature_motion_desc'],
                ['keyframe', 'feature_keys_title', 'feature_keys_desc'],
                ['cpu', 'feature_ai_title', 'feature_ai_desc'],
                ['photo', 'feature_photo_title', 'feature_photo_desc'],
                ['shield', 'feature_privacy_title', 'feature_privacy_desc'],
            ];
            foreach ($features as $index => [$icon, $titleKey, $descKey]): ?>
                <article class="feature-card reveal" style="--delay: <?= $index * 50 ?>ms">
                    <span class="feature-icon"><?= icon_svg($icon) ?></span>
                    <h3><?= e(t($titleKey, $lang)) ?></h3>
                    <p><?= e(t($descKey, $lang)) ?></p>
                </article>
            <?php endforeach; ?>
        </div>
    </div>
</section>

<section class="section studio3d" id="studio3d">
    <div class="container">
        <div class="section-head reveal">
            <span class="kicker"><?= e(t('studio3d_kicker', $lang)) ?></span>
            <h2><?= e(t('studio3d_title', $lang)) ?></h2>
            <p><?= e(t('studio3d_sub', $lang)) ?></p>
        </div>
        <div class="studio3d-grid">
            <article class="studio3d-card studio3d-lead reveal">
                <div class="studio3d-visual" aria-hidden="true">
                    <span class="s3d-glow"></span>
                    <span class="s3d-grid"></span>
                    <div class="s3d-cube">
                        <span class="s3d-face s3d-top"></span>
                        <span class="s3d-face s3d-left"></span>
                        <span class="s3d-face s3d-right"></span>
                    </div>
                    <span class="s3d-ring"></span>
                    <span class="s3d-sphere"></span>
                    <span class="s3d-badge s3d-badge-a">PBR · Metallic 0.55</span>
                    <span class="s3d-badge s3d-badge-b">◆ keyframe @ 1.25s</span>
                    <span class="s3d-badge s3d-badge-c">Rotational blur · 180°</span>
                    <span class="s3d-axis s3d-axis-x">X</span>
                    <span class="s3d-axis s3d-axis-y">Y</span>
                    <span class="s3d-axis s3d-axis-z">Z</span>
                </div>
                <div class="studio3d-lead-copy">
                    <h3><?= e(t('studio3d_kicker', $lang)) ?></h3>
                    <p><?= e(t('studio3d_lead', $lang)) ?></p>
                    <div class="studio3d-tags">
                        <span><?= icon_svg('globe') ?> OpenGL ES 3</span>
                        <span><?= icon_svg('palette') ?> PBR + SSAO + FXAA</span>
                        <span><?= icon_svg('camera') ?> Multi-camera</span>
                        <span><?= icon_svg('render') ?> PNG · JPEG · MP4</span>
                    </div>
                </div>
            </article>
            <?php
            $caps = [
                ['layers', 'studio3d_cap1_title', 'studio3d_cap1_desc'],
                ['import', 'studio3d_cap2_title', 'studio3d_cap2_desc'],
                ['cube', 'studio3d_cap3_title', 'studio3d_cap3_desc'],
                ['light', 'studio3d_cap4_title', 'studio3d_cap4_desc'],
                ['keyframe', 'studio3d_cap5_title', 'studio3d_cap5_desc'],
                ['render', 'studio3d_cap6_title', 'studio3d_cap6_desc'],
            ];
            foreach ($caps as $index => [$icon, $titleKey, $descKey]): ?>
                <article class="studio3d-card reveal" style="--delay: <?= 60 + $index * 45 ?>ms">
                    <span class="feature-icon"><?= icon_svg($icon) ?></span>
                    <h3><?= e(t($titleKey, $lang)) ?></h3>
                    <p><?= e(t($descKey, $lang)) ?></p>
                </article>
            <?php endforeach; ?>
        </div>

        <div class="studio3d-workflow">
            <h3 class="subhead reveal"><?= e(t('studio3d_flow_title', $lang)) ?></h3>
            <div class="workflow-grid">
                <?php for ($i = 1; $i <= 4; $i++): ?>
                    <article class="workflow-step reveal" style="--delay: <?= $i * 60 ?>ms">
                        <span class="workflow-num">۰<?= e((string)$i) ?></span>
                        <h4><?= e(t('studio3d_step' . $i . '_title', $lang)) ?></h4>
                        <p><?= e(t('studio3d_step' . $i . '_desc', $lang)) ?></p>
                    </article>
                <?php endfor; ?>
            </div>
        </div>

        <div class="studio3d-notes">
            <article class="note-card reveal">
                <span class="feature-icon"><?= icon_svg('import') ?></span>
                <div>
                    <h3><?= e(t('studio3d_formats_title', $lang)) ?></h3>
                    <p><?= e(t('studio3d_formats_desc', $lang)) ?></p>
                </div>
            </article>
            <article class="note-card reveal">
                <span class="feature-icon"><?= icon_svg('shield') ?></span>
                <div>
                    <h3><?= e(t('studio3d_license_title', $lang)) ?></h3>
                    <p><?= e(t('studio3d_license_desc', $lang)) ?></p>
                </div>
            </article>
        </div>
    </div>
</section>

<section class="section showcase" id="showcase">
    <div class="container">
        <div class="section-head reveal">
            <span class="kicker"><?= e(t('showcase_kicker', $lang)) ?></span>
            <h2><?= e(t('showcase_title', $lang)) ?></h2>
            <p><?= e(t('showcase_sub', $lang)) ?></p>
        </div>
        <div class="showcase-grid">
            <article class="showcase-card reveal">
                <div class="showcase-visual visual-editor">
                    <span class="visual-grid"></span>
                    <span class="visual-caption">MOTION</span>
                    <span class="visual-select"></span>
                    <span class="visual-handle h1"></span><span class="visual-handle h2"></span>
                </div>
                <h3><?= e(t('showcase_editor', $lang)) ?></h3>
                <p><?= e(t('showcase_editor_desc', $lang)) ?></p>
            </article>
            <article class="showcase-card reveal">
                <div class="showcase-visual visual-3d" aria-hidden="true">
                    <span class="v3d-floor"></span>
                    <span class="v3d-cube"><i></i><i></i><i></i></span>
                    <span class="v3d-ring"></span>
                    <span class="v3d-sphere"></span>
                    <span class="v3d-key k1">◆</span><span class="v3d-key k2">◆</span><span class="v3d-key k3">◆</span>
                </div>
                <h3><?= e(t('showcase_3d', $lang)) ?></h3>
                <p><?= e(t('showcase_3d_desc', $lang)) ?></p>
            </article>
            <article class="showcase-card reveal">
                <div class="showcase-visual visual-timeline">
                    <div class="visual-clip vc1"><i></i><i></i><i></i><i></i></div>
                    <div class="visual-clip vc2"></div>
                    <div class="visual-clip vc3"></div>
                    <span class="visual-playhead"></span>
                </div>
                <h3><?= e(t('showcase_timeline', $lang)) ?></h3>
                <p><?= e(t('showcase_timeline_desc', $lang)) ?></p>
            </article>
        </div>
    </div>
</section>

<section class="section" id="usecases">
    <div class="container">
        <div class="section-head reveal">
            <span class="kicker"><?= e(t('usecases_kicker', $lang)) ?></span>
            <h2><?= e(t('usecases_title', $lang)) ?></h2>
            <p><?= e(t('usecases_sub', $lang)) ?></p>
        </div>
        <div class="usecase-grid">
            <?php foreach ([['sparkles', 1], ['cube', 2], ['camera', 3]] as $index => [$icon, $n]): ?>
                <article class="usecase-card reveal" style="--delay: <?= $index * 70 ?>ms">
                    <span class="feature-icon"><?= icon_svg($icon) ?></span>
                    <h3><?= e(t('usecase' . $n . '_title', $lang)) ?></h3>
                    <p><?= e(t('usecase' . $n . '_desc', $lang)) ?></p>
                </article>
            <?php endforeach; ?>
        </div>
    </div>
</section>

<section class="section" id="pricing">
    <div class="container">
        <div class="section-head reveal">
            <span class="kicker"><?= e(t('pricing_kicker', $lang)) ?></span>
            <h2><?= e(t('pricing_title', $lang)) ?></h2>
            <p><?= e(t('pricing_sub', $lang)) ?></p>
        </div>
        <div class="pricing-grid">
            <?php foreach ($plans as $plan): ?>
                <?php
                $isAnnual = $plan['period'] === 'annual';
                $title = $lang === 'fa' ? $plan['title_fa'] : $plan['title_en'];
                $subtitle = $lang === 'fa' ? $plan['subtitle_fa'] : $plan['subtitle_en'];
                $features = plan_features($plan, $lang);
                $currency = t('toman', $lang);
                $saving = 0;
                if ($isAnnual && (int)$plan['compare_price_toman'] > 0) {
                    $saving = (int)round((1 - ((int)$plan['price_toman'] / (int)$plan['compare_price_toman'])) * 100);
                }
                ?>
                <article class="price-card <?= $isAnnual ? 'price-card-featured' : '' ?> reveal">
                    <?php if ($isAnnual): ?><span class="price-badge"><?= e(t('popular', $lang)) ?></span><?php endif; ?>
                    <div class="price-head">
                        <h3><?= e($title) ?></h3>
                        <p><?= e($subtitle) ?></p>
                    </div>
                    <div class="price">
                        <span class="price-number"><?= e(money_toman((int)$plan['price_toman'])) ?></span>
                        <span class="price-currency"><?= e($currency) ?></span>
                        <span class="price-period"><?= e($isAnnual ? t('per_year', $lang) : t('per_month', $lang)) ?></span>
                    </div>
                    <?php if ($isAnnual && $saving > 0): ?>
                        <span class="save-pill"><?= e(t('save', $lang)) ?> <?= e((string)$saving) ?>٪</span>
                    <?php endif; ?>
                    <ul class="price-features">
                        <?php foreach ($features as $feature): ?>
                            <li><span class="check"><?= icon_svg('check') ?></span><?= e($feature) ?></li>
                        <?php endforeach; ?>
                    </ul>
                    <div class="price-action">
                        <span class="price-store-label"><?= e(t('choose_store', $lang)) ?></span>
                        <div class="store-buttons"><?= store_buttons($stores, $lang, (string)$plan['code']) ?></div>
                    </div>
                </article>
            <?php endforeach; ?>
        </div>
        <p class="pricing-note reveal"><?= e(t('pricing_note', $lang)) ?></p>
    </div>
</section>

<section class="section download-section" id="download">
    <div class="container">
        <div class="download-card reveal">
            <div class="download-copy">
                <span class="kicker"><?= e(t('download_kicker', $lang)) ?></span>
                <h2><?= e(t('download_title', $lang)) ?></h2>
                <p><?= e(t('download_sub', $lang)) ?></p>
                <div class="store-buttons store-buttons-lg"><?= store_buttons($stores, $lang) ?></div>
                <?php if (!(($stores['myket']['is_active'] ?? '0') === '1' && trim((string)($stores['myket']['url'] ?? '')) !== '') && !(($stores['bazaar']['is_active'] ?? '0') === '1' && trim((string)($stores['bazaar']['url'] ?? '')) !== '')): ?>
                    <span class="download-note"><?= e(t('download_soon', $lang)) ?></span>
                <?php endif; ?>
                <p class="download-features"><?= e(t('download_features', $lang)) ?></p>
            </div>
            <div class="download-art" aria-hidden="true">
                <span class="art-ring art-ring-a"></span>
                <span class="art-ring art-ring-b"></span>
                <img class="download-icon" src="<?= e(asset('img/icon-512.png')) ?>" alt="" width="168" height="168" loading="lazy">
                <span class="art-logo">MOTION<span>X</span></span>
            </div>
        </div>
    </div>
</section>

<section class="section" id="faq">
    <div class="container container-narrow">
        <div class="section-head reveal">
            <span class="kicker"><?= e(t('faq_kicker', $lang)) ?></span>
            <h2><?= e(t('faq_title', $lang)) ?></h2>
        </div>
        <div class="faq-list">
            <?php for ($i = 1; $i <= 8; $i++): ?>
                <details class="faq-item reveal" <?= $i === 1 ? 'open' : '' ?>>
                    <summary><span><?= e(t('faq_q' . $i, $lang)) ?></span><i></i></summary>
                    <p><?= e(t('faq_a' . $i, $lang)) ?></p>
                </details>
            <?php endfor; ?>
        </div>
    </div>
</section>

<?php landing_footer($lang); ?>
