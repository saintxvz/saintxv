package com.walletz.app

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.walletz.app.ui.WalletzViewModel
import com.walletz.app.ui.compose.ObserveAnimatorDurationScale
import com.walletz.app.ui.compose.WalletzAppScreen
import com.walletz.app.ui.compose.WalletzMotion
import com.walletz.app.ui.hig.MotionLabStore
import com.walletz.app.ui.theme.ThemePreferenceStore
import com.walletz.app.ui.theme.WalletzTheme
import com.walletz.app.ui.theme.WalletzThemeMode
import com.walletz.app.util.AppIconManager

class MainActivity : ComponentActivity() {

    private val viewModel: WalletzViewModel by viewModels()
    private var showRecentsBlackout by mutableStateOf(false)
    private var pendingQuickAction by mutableStateOf<String?>(null)

    private fun handleQuickActionIntent(intent: Intent?) {
        when (intent?.action) {
            "com.walletz.app.ACTION_ADD_EXPENSE",
            "com.walletz.app.ACTION_ADD_INCOME",
            "com.walletz.app.ACTION_ADD_NEED" -> {
                pendingQuickAction = intent.action
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setOnExitAnimationListener { provider -> provider.remove() }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        ThemePreferenceStore.load(this)
        MotionLabStore.load(this)
        WalletzMotion.syncFrom(this)
        handleQuickActionIntent(intent)

        setContent {
            ObserveAnimatorDurationScale()
            val themeMode by ThemePreferenceStore.mode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                WalletzThemeMode.SYSTEM -> systemDark
                WalletzThemeMode.LIGHT -> false
                WalletzThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
                AppIconManager.queueThemeIcon(isDark)
            }

            val themeVeilAlpha = remember { Animatable(0f) }
            val themeBreathScale = remember { Animatable(1f) }
            var lastAppliedDark by remember { mutableStateOf(isDark) }
            var outgoingDark by remember { mutableStateOf(isDark) }

            LaunchedEffect(isDark) {
                if (isDark != lastAppliedDark && !WalletzMotion.isReduced) {
                    outgoingDark = lastAppliedDark
                    lastAppliedDark = isDark
                    launch {
                        themeVeilAlpha.snapTo(0.32f)
                        themeVeilAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                        )
                    }
                    launch {
                        themeBreathScale.snapTo(0.992f)
                        themeBreathScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f)
                        )
                    }
                } else {
                    lastAppliedDark = isDark
                }
            }

            WalletzTheme(darkTheme = isDark) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = themeBreathScale.value
                                scaleY = themeBreathScale.value
                            }
                            .then(if (showRecentsBlackout) Modifier.blur(24.dp) else Modifier)
                    ) {
                        WalletzAppScreen(
                            viewModel = viewModel,
                            pendingQuickAction = pendingQuickAction,
                            onQuickActionConsumed = { pendingQuickAction = null }
                        )
                    }

                    if (themeVeilAlpha.value > 0.005f) {
                        val dissolveColor = if (outgoingDark) ComposeColor(0xFF000000) else ComposeColor(0xFFF2F2F7)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = themeVeilAlpha.value }
                                .background(dissolveColor)
                        )
                    }

                    if (showRecentsBlackout) {
                        val veilColor = if (isDark) ComposeColor(0xFF000000) else ComposeColor(0xFFF2F2F7)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(veilColor.copy(alpha = 0.45f))
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuickActionIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || !isInMultiWindowMode) {
            showRecentsBlackout = true
        }
    }

    override fun onStop() {
        super.onStop()
        showRecentsBlackout = true
        if (!isChangingConfigurations) {
            AppIconManager.applyPendingIfNeeded(applicationContext)
        }
    }

    override fun onStart() {
        super.onStart()
        showRecentsBlackout = false
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        if (isInPictureInPictureMode) {
            showRecentsBlackout = false
        }
    }
}
