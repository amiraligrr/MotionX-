<?php
// Copy to includes/config.php on the server. Never commit real credentials.
define('DB_HOST', 'localhost');
define('DB_NAME', 'motionx');
define('DB_USER', 'motionx_user');
define('DB_PASS', 'change-me');

define('APP_URL', 'https://motionx.amiraligrr.ir');
define('APP_NAME', 'MotionX');
define('APP_ENV', 'production');

// Used only by setup.php. Use a long random string, then delete setup.php.
define('SETUP_KEY', 'change-to-a-long-random-string');

// Used only by setup.php to create the first admin. Change after first login.
define('ADMIN_NAME', 'MotionX Admin');
define('ADMIN_EMAIL', 'admin@example.com');
define('ADMIN_PASSWORD', 'change-me-now');
