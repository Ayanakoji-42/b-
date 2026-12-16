package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.TimerStatus
import com.example.ui.CadenceUiState
import com.example.ui.CadenceViewModel
import com.example.ui.components.SettingsNudgeSheet
import com.example.ui.screens.ConsistencyScreen
import com.example.ui.screens.FocusHistoryScreen
import com.example.ui.screens.PhoneTimeScreen
import com.example.ui.screens.PomodoroScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.CadenceTheme
import com.example.ui.theme.LocalConsistencyTokens
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.isThemeDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class CadenceTab(val pageIndex: Int) {
    TODAY(0),
    PHONE_TIME(1),
    CONSISTENCY(2),
    HISTORY(3),
}

class MainActivity : ComponentActivity() {
    private var launchTargetTab by mutableIntStateOf(CadenceTab.TODAY.pageIndex)
    private var launchOpenPomodoro by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLaunchIntent(intent)
        enableEdgeToEdge()
        val app = application as CadenceApplication
        setContent {
            val viewModel: CadenceViewModel = viewModel(
                factory = CadenceViewModel.factory(app),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = isThemeDark(uiState.preferences.themeMode)

            var showFullTimer by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(launchOpenPomodoro) {
                if (launchOpenPomodoro) {
                    showFullTimer = true
                    launchOpenPomodoro = false
                }
            }

            val activePomodoro = uiState.pomodoroSnapshot?.activeState
            val timerOverlayVisible = showFullTimer &&
                activePomodoro != null &&
                activePomodoro.status != TimerStatus.IDLE &&
                activePomodoro.sessionId != null

            val effectiveDarkBars = darkTheme || timerOverlayVisible

            LaunchedEffect(effectiveDarkBars) {
                enableEdgeToEdge(
                    statusBarStyle = if (effectiveDarkBars) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT,
                        )
                    },
                    navigationBarStyle = if (effectiveDarkBars) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT,
                        )
                    },
                )
            }

            CadenceTheme(themeMode = uiState.preferences.themeMode) {
                CadenceAppShell(
                    uiState = uiState,
                    viewModel = viewModel,
                    requestedTabIndex = launchTargetTab,
                    onConsumeRequestedTab = { launchTargetTab = -1 },
                    showFullTimer = timerOverlayVisible,
                    onSetFullTimerVisible = { showFullTimer = it },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_OPEN_POMODORO, false)) {
            launchOpenPomodoro = true
            launchTargetTab = CadenceTab.TODAY.pageIndex
            return
        }
        when (intent.getStringExtra(EXTRA_OPEN_TAB)) {
            TAB_CONSISTENCY -> launchTargetTab = CadenceTab.CONSISTENCY.pageIndex
            TAB_PHONE_TIME -> launchTargetTab = CadenceTab.PHONE_TIME.pageIndex
            TAB_HISTORY -> launchTargetTab = CadenceTab.HISTORY.pageIndex
            TAB_TODAY -> launchTargetTab = CadenceTab.TODAY.pageIndex
        }
    }

    companion object {
        const val EXTRA_OPEN_POMODORO = "extra_open_pomodoro"
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_TODAY = "today"
        const val TAB_PHONE_TIME = "phone_time"
        const val TAB_CONSISTENCY = "consistency"
        const val TAB_HISTORY = "history"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceAppShell(
    uiState: CadenceUiState,
    viewModel: CadenceViewModel,
    requestedTabIndex: Int,
    onConsumeRequestedTab: () -> Unit,
    showFullTimer: Boolean,
    onSetFullTimerVisible: (Boolean) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { CadenceTab.entries.size })
    val coroutineScope = rememberCoroutineScope()

    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showStartupIntro by rememberSaveable { mutableStateOf(!reducedMotion) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(requestedTabIndex) {
        if (requestedTabIndex in CadenceTab.entries.indices) {
            pagerState.scrollToPage(requestedTabIndex)
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            showStartupIntro = false
        } else if (showStartupIntro) {
            delay(700L)
            showStartupIntro = false
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
    }

    if (pagerState.currentPage != CadenceTab.TODAY.pageIndex && !showFullTimer) {
        BackHandler {
            coroutineScope.launch {
                if (reducedMotion) {
                    pagerState.scrollToPage(CadenceTab.TODAY.pageIndex)
                } else {
                    pagerState.animateScrollToPage(
                        page = CadenceTab.TODAY.pageIndex,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
        }
    }

    val animateToTab: (CadenceTab) -> Unit = { tab ->
        coroutineScope.launch {
            if (reducedMotion) {
                pagerState.scrollToPage(tab.pageIndex)
            } else {
                pagerState.animateScrollToPage(
                    page = tab.pageIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }
    }

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val railItemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            actionColor = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                },
                topBar = {
                    Column {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = { showSettingsSheet = true },
                                    modifier = Modifier.testTag("open_settings_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = stringResource(R.string.settings_title),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                                CadenceTab.entries.forEach { tab ->
                                    val selected = pagerState.currentPage == tab.pageIndex
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { animateToTab(tab) },
                                        colors = navItemColors,
                                        icon = { TabIcon(tab = tab, selected = selected) },
                                        label = {
                                            Text(
                                                text = tabLabel(tab),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}_tab"),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            CadenceTab.entries.forEach { tab ->
                                val selected = pagerState.currentPage == tab.pageIndex
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { animateToTab(tab) },
                                    colors = railItemColors,
                                    icon = { TabIcon(tab = tab, selected = selected) },
                                    label = { Text(tabLabel(tab)) },
                                )
                            }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outline)
                    }

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("main_horizontal_pager"),
                    ) { page ->
                        when (page) {
                            CadenceTab.TODAY.pageIndex -> TodayScreen(
                                uiState = uiState,
                                entranceActive = !showStartupIntro,
                                onStartPomodoro = { mins, task, cat, desc ->
                                    viewModel.startPomodoroSession(mins, task, cat, desc) {
                                        onSetFullTimerVisible(true)
                                    }
                                },
                                onOpenFullTimer = { onSetFullTimerVisible(true) },
                                onOpenPhoneTime = { animateToTab(CadenceTab.PHONE_TIME) },
                                onOpenConsistency = { animateToTab(CadenceTab.CONSISTENCY) },
                                onOpenSettings = { showSettingsSheet = true },
                            )
                            CadenceTab.PHONE_TIME.pageIndex -> PhoneTimeScreen(
                                uiState = uiState,
                                onGrantUsageAccess = viewModel::openUsageAccessSettings,
                                onRefreshUsage = viewModel::refreshPhoneUsage,
                                onCycleAppBucket = viewModel::cycleAppBucket,
                            )
                            CadenceTab.CONSISTENCY.pageIndex -> ConsistencyScreen(
                                uiState = uiState,
                                onSelectPeriod = viewModel::selectAnalyticsPeriod,
                                onStepOffset = viewModel::stepAnalyticsOffset,
                                onResetToCurrent = viewModel::resetAnalyticsToCurrent,
                            )
                            CadenceTab.HISTORY.pageIndex -> FocusHistoryScreen(
                                uiState = uiState,
                                onSelectDate = viewModel::selectHistoryDate,
                            )
                        }
                    }
                }
            }
        }

        // Full-screen distraction-free Pomodoro Focus overlay
        val pomodoroSnap = uiState.pomodoroSnapshot
        AnimatedVisibility(
            visible = showFullTimer && pomodoroSnap != null && pomodoroSnap.activeState.status != TimerStatus.IDLE,
            enter = fadeIn(tween(if (reducedMotion) 0 else 220)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 200)),
        ) {
            if (pomodoroSnap != null) {
                PomodoroScreen(
                    snapshot = pomodoroSnap,
                    onPause = viewModel::pausePomodoro,
                    onResume = viewModel::resumePomodoro,
                    onRestart = viewModel::restartPomodoro,
                    onEndSession = {
                        viewModel.endPomodoroEarly {
                            onSetFullTimerVisible(false)
                        }
                    },
                    onMinimize = { onSetFullTimerVisible(false) },
                )
            }
        }

        AnimatedVisibility(
            visible = showStartupIntro && !showFullTimer,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(320)) + scaleOut(targetScale = 1.04f, animationSpec = tween(320)),
        ) {
            StartupAnimationOverlay()
        }
    }

    if (showSettingsSheet) {
        SettingsNudgeSheet(
            preferences = uiState.preferences,
            onDismiss = { showSettingsSheet = false },
            onUpdateGoal = viewModel::updateGoalMinutes,
            onUpdateFocusPriority = viewModel::updateFocusPriority,
            onUpdateThemeMode = viewModel::updateThemeMode,
            onUpdateDefaultWidgetFocusMinutes = viewModel::updateDefaultWidgetFocusMinutes,
            onUpdateNudgeSettings = viewModel::updateNudgeSettings,
            onSendTestNudge = viewModel::sendTestNudge,
        )
    }
}

@Composable
private fun TabIcon(tab: CadenceTab, selected: Boolean) {
    val vector = when (tab) {
        CadenceTab.TODAY -> if (selected) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle
        CadenceTab.PHONE_TIME -> if (selected) Icons.Rounded.PhoneAndroid else Icons.Outlined.PhoneAndroid
        CadenceTab.CONSISTENCY -> if (selected) Icons.Rounded.AutoGraph else Icons.Outlined.AutoGraph
        CadenceTab.HISTORY -> if (selected) Icons.Rounded.History else Icons.Outlined.History
    }
    Icon(
        imageVector = vector,
        contentDescription = tabLabel(tab),
    )
}

@Composable
private fun tabLabel(tab: CadenceTab): String = when (tab) {
    CadenceTab.TODAY -> stringResource(R.string.nav_today)
    CadenceTab.PHONE_TIME -> stringResource(R.string.nav_phone_time)
    CadenceTab.CONSISTENCY -> stringResource(R.string.nav_consistency)
    CadenceTab.HISTORY -> stringResource(R.string.nav_history)
}

@Composable
private fun StartupAnimationOverlay() {
    val logoScale = remember { Animatable(0.84f) }
    val ringProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }

    val consistency = LocalConsistencyTokens.current

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        launch {
            ringProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(90L)
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(180.dp)) {
            val baseRadius = size.minDimension * 0.34f
            val outerRadius = baseRadius + (size.minDimension * 0.14f * ringProgress.value)
            drawCircle(
                color = consistency.primaryGreen.copy(alpha = (1f - ringProgress.value * 0.65f) * 0.28f),
                radius = outerRadius,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .size(84.dp)
                    .scale(logoScale.value),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = consistency.primaryGreen,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Deep work & daily rhythm",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alpha(textAlpha.value),
            )
        }
    }
}
