package com.urgebreaker

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.urgebreaker.monitor.UrgeMonitorService
import com.urgebreaker.ui.dashboard.DashboardScreen
import com.urgebreaker.ui.dashboard.DashboardViewModel
import com.urgebreaker.ui.distraction.DistractionManagerScreen
import com.urgebreaker.ui.distraction.DistractionManagerViewModel
import com.urgebreaker.ui.onboarding.OnboardingScreen
import com.urgebreaker.ui.settings.PaymentAppsScreen
import com.urgebreaker.ui.settings.SettingsScreen
import com.urgebreaker.ui.theme.DarkBg
import com.urgebreaker.ui.theme.UrgeBreakerTheme
import com.urgebreaker.util.PermissionHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class Screen {
    DASHBOARD,
    SETTINGS,
    ONBOARDING,
    DISTRACTION_MANAGER,
    PAYMENT_APPS
}

class MainActivity : ComponentActivity() {

    private val dashboardViewModel: DashboardViewModel by viewModels()
    private val distractionManagerViewModel: DistractionManagerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleDevIntent(intent)

        // Native Android Activity close transition for legacy or 3-button navigation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        }

        setContent {
            UrgeBreakerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DarkBg
                ) {
                    AppNavigation(
                        dashboardViewModel = dashboardViewModel,
                        distractionManagerViewModel = distractionManagerViewModel
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDevIntent(intent)
    }

    private fun handleDevIntent(intent: Intent?) {
        if (intent == null) return
        val testSec = intent.getIntExtra("DEV_TEST_INTERVAL_SECONDS", -1)
        if (testSec > 0) {
            UrgeMonitorService.DEV_TEST_INTERVAL_SECONDS = testSec
        } else if (intent.getBooleanExtra("RESET_DEV_TEST_INTERVAL", false)) {
            UrgeMonitorService.DEV_TEST_INTERVAL_SECONDS = null
        }

        val testCountdown = intent.getIntExtra("DEV_TEST_COUNTDOWN_SECONDS", -1)
        if (testCountdown > 0) {
            dashboardViewModel.setCountdownDuration(testCountdown)
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-check permissions and refresh installed apps state when returning to foreground
        dashboardViewModel.refreshPermissions(this)
        dashboardViewModel.refreshStatistics()
        distractionManagerViewModel.loadApps(forceRefresh = false)

        val prefs = UrgeApplication.instance.preferencesRepository
        if (prefs.isMonitoringEnabledSync() && PermissionHelper.isFullyProtected(this)) {
            if (!UrgeMonitorService.isRunning) {
                UrgeMonitorService.startService(this)
            }
            com.urgebreaker.receiver.UrgeWatchdogJobService.scheduleWatchdog(this)
        }
    }
}

@Composable
fun AppNavigation(
    dashboardViewModel: DashboardViewModel,
    distractionManagerViewModel: DistractionManagerViewModel
) {
    val uiState by dashboardViewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val preferencesRepository = UrgeApplication.instance.preferencesRepository
    val context = LocalContext.current

    // Synchronously initialize the initial screen so the first drawn frame is never blank
    val initialScreen = remember {
        val onboarded = preferencesRepository.isOnboardingCompletedSync()
        val isProtected = PermissionHelper.isFullyProtected(context)
        if (!onboarded && !isProtected) {
            Screen.ONBOARDING
        } else {
            Screen.DASHBOARD
        }
    }

    var currentScreen by remember { mutableStateOf(initialScreen) }

    // Verify state in background without delaying first frame render
    LaunchedEffect(Unit) {
        val onboarded = preferencesRepository.onboardingCompletedFlow.first()
        val fullyProtected = uiState.isFullyProtected
        if (!onboarded && !fullyProtected) {
            if (currentScreen != Screen.ONBOARDING) {
                currentScreen = Screen.ONBOARDING
            }
        } else {
            preferencesRepository.setOnboardingCompletedSync(true)
        }
    }

    val screen = currentScreen

    // Native Material 3 motion: 260ms duration with FastOutSlowInEasing for snappy, responsive feel
    val standardEasing = FastOutSlowInEasing
    val animDuration = 260

    AnimatedContent(
        targetState = screen,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val isGoingBack = (initialState == Screen.SETTINGS && targetState == Screen.DASHBOARD) ||
                    (initialState == Screen.DISTRACTION_MANAGER && targetState == Screen.DASHBOARD) ||
                    (initialState == Screen.ONBOARDING && targetState == Screen.DASHBOARD) ||
                    (initialState == Screen.PAYMENT_APPS && targetState == Screen.SETTINGS)

            val isGoingForward = (initialState == Screen.DASHBOARD && targetState == Screen.SETTINGS) ||
                    (initialState == Screen.DASHBOARD && targetState == Screen.DISTRACTION_MANAGER) ||
                    (initialState == Screen.DASHBOARD && targetState == Screen.ONBOARDING) ||
                    (initialState == Screen.SETTINGS && targetState == Screen.PAYMENT_APPS)

            if (isGoingForward) {
                // Forward navigation: new screen slides in from right with subtle parallax push on background
                (slideInHorizontally(
                    initialOffsetX = { width -> (width * 0.28f).toInt() },
                    animationSpec = tween(durationMillis = animDuration, easing = standardEasing)
                ) + fadeIn(
                    animationSpec = tween(durationMillis = animDuration, easing = standardEasing)
                )).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { width -> -(width * 0.12f).toInt() },
                        animationSpec = tween(durationMillis = animDuration, easing = standardEasing)
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = (animDuration * 0.75f).toInt(), easing = standardEasing)
                    )
                )
            } else if (isGoingBack) {
                // Back navigation: child screen slides back out to right, dashboard emerges from parallax left
                (slideInHorizontally(
                    initialOffsetX = { width -> -(width * 0.12f).toInt() },
                    animationSpec = tween(durationMillis = animDuration, easing = standardEasing)
                ) + fadeIn(
                    animationSpec = tween(durationMillis = animDuration, easing = standardEasing)
                )).togetherWith(
                    slideOutHorizontally(
                        targetOffsetX = { width -> (width * 0.28f).toInt() },
                        animationSpec = tween(durationMillis = animDuration, easing = standardEasing)
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = (animDuration * 0.75f).toInt(), easing = standardEasing)
                    )
                )
            } else {
                // Completion / cross-dissolve: clean scale & fade
                (fadeIn(animationSpec = tween(animDuration, easing = standardEasing)) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(animDuration, easing = standardEasing)))
                    .togetherWith(
                        fadeOut(animationSpec = tween(animDuration, easing = standardEasing)) +
                                scaleOut(targetScale = 1.04f, animationSpec = tween(animDuration, easing = standardEasing))
                    )
            }
        },
        label = "ScreenTransition"
    ) { targetScreen ->
        when (targetScreen) {
            Screen.DASHBOARD -> {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onNavigateToSettings = { currentScreen = Screen.SETTINGS },
                    onNavigateToOnboarding = { currentScreen = Screen.ONBOARDING },
                    onNavigateToDistractionManager = { currentScreen = Screen.DISTRACTION_MANAGER }
                )
            }

            Screen.DISTRACTION_MANAGER -> {
                BackHandler {
                    currentScreen = Screen.DASHBOARD
                }
                DistractionManagerScreen(
                    viewModel = distractionManagerViewModel,
                    onNavigateBack = { currentScreen = Screen.DASHBOARD }
                )
            }

            Screen.SETTINGS -> {
                BackHandler {
                    currentScreen = Screen.DASHBOARD
                }
                SettingsScreen(
                    viewModel = dashboardViewModel,
                    onNavigateBack = { currentScreen = Screen.DASHBOARD },
                    onNavigateToPaymentApps = { currentScreen = Screen.PAYMENT_APPS }
                )
            }

            Screen.PAYMENT_APPS -> {
                BackHandler {
                    currentScreen = Screen.SETTINGS
                }
                PaymentAppsScreen(
                    viewModel = dashboardViewModel,
                    onNavigateBack = { currentScreen = Screen.SETTINGS }
                )
            }

            Screen.ONBOARDING -> {
                BackHandler {
                    currentScreen = Screen.DASHBOARD
                }
                OnboardingScreen(
                    isUsageAccessGranted = uiState.isUsageAccessGranted,
                    isOverlayGranted = uiState.isOverlayGranted,
                    onComplete = {
                        scope.launch {
                            preferencesRepository.setOnboardingCompleted(true)
                            preferencesRepository.setMonitoringEnabled(true)
                            com.urgebreaker.monitor.UrgeMonitorService.startService(context)
                            currentScreen = Screen.DASHBOARD
                        }
                    }
                )
            }
        }
    }
}
