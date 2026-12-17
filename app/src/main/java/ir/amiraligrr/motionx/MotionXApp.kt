package ir.amiraligrr.motionx

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.amiraligrr.motionx.core.data.ThemeMode
import ir.amiraligrr.motionx.core.designsystem.components.MotionXAttribution
import ir.amiraligrr.motionx.core.designsystem.components.MotionXLogo
import ir.amiraligrr.motionx.core.designsystem.components.MotionXPrimaryButton
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.designsystem.theme.MotionXTheme
import ir.amiraligrr.motionx.core.model.ProjectType
import ir.amiraligrr.motionx.feature.about.AboutRoute
import ir.amiraligrr.motionx.feature.ai.AiStudioRoute
import ir.amiraligrr.motionx.feature.home.HomeRoute
import ir.amiraligrr.motionx.feature.photo.PhotoEditorRoute
import ir.amiraligrr.motionx.feature.projects.ProjectsRoute
import ir.amiraligrr.motionx.feature.settings.SettingsRoute
import ir.amiraligrr.motionx.feature.three.ThreeEditorRoute
import ir.amiraligrr.motionx.feature.three.ThreeStudioRoute
import ir.amiraligrr.motionx.feature.video.VideoEditorRoute

@Composable
private fun SystemBars(darkTheme: Boolean) {
    val view = LocalView.current
    val context = LocalContext.current
    SideEffect {
        val activity = context as? android.app.Activity ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
    }
}

object Routes {
    const val HOME = "home"
    const val VIDEO_STUDIO = "video_studio"
    const val PHOTO_STUDIO = "photo_studio"
    const val PROJECTS = "projects"
    const val AI_STUDIO = "ai_studio"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val PREMIUM = "premium"
    const val VIDEO_EDITOR = "video_editor/{projectId}"
    const val PHOTO_EDITOR = "photo_editor/{projectId}"
    const val THREE_STUDIO = "three_studio"
    const val THREE_EDITOR = "three_editor/{projectId}"

    fun videoEditor(id: String) = "video_editor/$id"
    fun photoEditor(id: String) = "photo_editor/$id"
    fun threeEditor(id: String) = "three_editor/$id"
}

private val topLevelRoutes = setOf(
    Routes.HOME,
    Routes.VIDEO_STUDIO,
    Routes.PHOTO_STUDIO,
    Routes.AI_STUDIO,
    Routes.PROJECTS,
)

@Composable
fun MotionXApp(viewModel: AppViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MotionXTheme(darkTheme = darkTheme) {
        SystemBars(darkTheme)
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val showBottomBar = currentRoute in topLevelRoutes

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showBottomBar) {
                    MotionXBottomBar(
                        currentRoute = currentRoute,
                        onNavigate = { route -> navController.navigateTopLevel(route) },
                    )
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) },
                exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(110)) },
                popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) },
                popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(110)) },
            ) {
                composable(Routes.HOME) {
                    HomeRoute(
                        onOpenProject = { id, type ->
                            when (type) {
                                ProjectType.VIDEO -> navController.navigate(Routes.videoEditor(id))
                                ProjectType.PHOTO -> navController.navigate(Routes.photoEditor(id))
                                ProjectType.THREE_D -> navController.navigate(Routes.threeEditor(id))
                                ProjectType.DESIGN -> Unit
                            }
                        },
                        onOpenEditor = { id -> navController.navigate(Routes.videoEditor(id)) },
                        onOpenPhotoEditor = { projectId, _ -> navController.navigate(Routes.photoEditor(projectId)) },
                        onOpenAi = { navController.navigateTopLevel(Routes.AI_STUDIO) },
                        onOpenThree = { navController.navigate(Routes.THREE_STUDIO) },
                        onOpenDesign = null,
                        onOpenPremium = { navController.navigate(Routes.PREMIUM) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenProjects = { navController.navigateTopLevel(Routes.PROJECTS) },
                    )
                }
                composable(Routes.VIDEO_STUDIO) {
                    ProjectsRoute(
                        initialType = ProjectType.VIDEO,
                        onOpenProject = { id, type ->
                            when (type) {
                                ProjectType.VIDEO -> navController.navigate(Routes.videoEditor(id))
                                ProjectType.PHOTO -> navController.navigate(Routes.photoEditor(id))
                                ProjectType.THREE_D -> navController.navigate(Routes.threeEditor(id))
                                ProjectType.DESIGN -> Unit
                            }
                        },
                    )
                }
                composable(Routes.PHOTO_STUDIO) {
                    ProjectsRoute(
                        initialType = ProjectType.PHOTO,
                        onOpenProject = { id, type ->
                            when (type) {
                                ProjectType.VIDEO -> navController.navigate(Routes.videoEditor(id))
                                ProjectType.PHOTO -> navController.navigate(Routes.photoEditor(id))
                                ProjectType.THREE_D -> navController.navigate(Routes.threeEditor(id))
                                ProjectType.DESIGN -> Unit
                            }
                        },
                    )
                }
                composable(Routes.AI_STUDIO) {
                    AiStudioRoute()
                }
                composable(Routes.PROJECTS) {
                    ProjectsRoute(
                        initialType = null,
                        onOpenProject = { id, type ->
                            when (type) {
                                ProjectType.VIDEO -> navController.navigate(Routes.videoEditor(id))
                                ProjectType.PHOTO -> navController.navigate(Routes.photoEditor(id))
                                ProjectType.THREE_D -> navController.navigate(Routes.threeEditor(id))
                                ProjectType.DESIGN -> Unit
                            }
                        },
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsRoute(
                        onOpenPremium = { navController.navigate(Routes.PREMIUM) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    )
                }
                composable(Routes.ABOUT) {
                    AboutRoute(onBack = { navController.popBackStack() })
                }
                composable(Routes.PREMIUM) {
                    PremiumPlaceholder(onBack = { navController.popBackStack() })
                }
                composable(
                    route = Routes.VIDEO_EDITOR,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                ) { entry ->
                    val projectId = entry.arguments?.getString("projectId").orEmpty()
                    VideoEditorRoute(
                        projectId = projectId,
                        onBack = { navController.popBackStack() },
                        onOpenPremium = { navController.navigate(Routes.PREMIUM) },
                    )
                }
                composable(
                    route = Routes.PHOTO_EDITOR,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                ) { entry ->
                    val projectId = entry.arguments?.getString("projectId").orEmpty()
                    PhotoEditorRoute(
                        projectId = projectId,
                        onBack = { navController.popBackStack() },
                        onOpenPremium = { navController.navigate(Routes.PREMIUM) },
                    )
                }
                composable(Routes.THREE_STUDIO) {
                    ThreeStudioRoute(
                        onBack = { navController.popBackStack() },
                        onOpenProject = { id -> navController.navigate(Routes.threeEditor(id)) },
                    )
                }
                composable(
                    route = Routes.THREE_EDITOR,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                ) { entry ->
                    val projectId = entry.arguments?.getString("projectId").orEmpty()
                    ThreeEditorRoute(
                        projectId = projectId,
                        onBack = { navController.popBackStack() },
                        onOpenPremium = { navController.navigate(Routes.PREMIUM) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MotionXBottomBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 10.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                BottomBarItem(
                    icon = Icons.Rounded.Home,
                    label = stringResource(R.string.nav_home),
                    selected = currentRoute == Routes.HOME,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.HOME) },
                )
                BottomBarItem(
                    icon = Icons.Rounded.Movie,
                    label = stringResource(R.string.nav_video),
                    selected = currentRoute == Routes.VIDEO_STUDIO,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.VIDEO_STUDIO) },
                )
                BottomBarItem(
                    icon = Icons.Rounded.PhotoCamera,
                    label = stringResource(R.string.nav_photo),
                    selected = currentRoute == Routes.PHOTO_STUDIO,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.PHOTO_STUDIO) },
                )
                BottomBarItem(
                    icon = Icons.Rounded.AutoAwesome,
                    label = stringResource(R.string.nav_ai),
                    selected = currentRoute == Routes.AI_STUDIO,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.AI_STUDIO) },
                )
                BottomBarItem(
                    icon = Icons.Rounded.FolderOpen,
                    label = stringResource(R.string.nav_projects),
                    selected = currentRoute == Routes.PROJECTS,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.PROJECTS) },
                )
            }
        }
    }
}

@Composable
private fun BottomBarItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val color by androidx.compose.animation.animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "navColor",
    )
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (selected) 1f else 0.94f,
        label = "navScale",
    )
    val itemBackground by androidx.compose.animation.animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
        label = "navItemBackground",
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(17.dp))
            .background(itemBackground)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(19.dp).scale(scale),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = color,
            maxLines = 1,
        )
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun PremiumPlaceholder(onBack: () -> Unit) {
    var annual by remember { mutableStateOf(true) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.premium_back))
            }
            Text(stringResource(R.string.premium_placeholder_title), style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(14.dp))
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.09f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)) {
                    Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.padding(14.dp).size(28.dp),
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                MotionXLogo(fontSize = 32.sp)
                Spacer(Modifier.height(4.dp))
                MotionXAttribution()
                Spacer(Modifier.height(12.dp))
                PremiumBadge()
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.premium_placeholder_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        PlanCard(
            title = stringResource(R.string.premium_monthly),
            price = "—",
            selected = !annual,
            onClick = { annual = false },
        )
        Spacer(Modifier.height(8.dp))
        PlanCard(
            title = stringResource(R.string.premium_annual),
            price = stringResource(R.string.premium_best_value),
            selected = annual,
            onClick = { annual = true },
        )
        Spacer(Modifier.height(14.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                stringResource(R.string.premium_billing_pending),
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        MotionXPrimaryButton(
            text = stringResource(R.string.premium_back),
            modifier = Modifier.fillMaxWidth(),
            onClick = onBack,
        )
    }
}

@Composable
private fun PlanCard(title: String, price: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(price, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}
