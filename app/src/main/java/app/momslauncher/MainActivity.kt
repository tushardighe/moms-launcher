package app.momslauncher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.momslauncher.ui.admin.AdminScreen
import app.momslauncher.ui.her.BackgroundFlowers
import app.momslauncher.ui.her.HerHomeScreen
import app.momslauncher.ui.her.HerYouTubeScreen
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalScale
import app.momslauncher.ui.theme.MomsLauncherTheme
import app.momslauncher.ui.theme.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The single activity. It is the HOME activity (singleTask), so every Home press either starts it
 * or delivers [onNewIntent]; both land on her home screen. Rotation and other config changes are
 * handled in place (manifest configChanges), and state lives in [LauncherViewModel].
 */
class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    private val homeRoleRequest = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (!isHomeRoleHeld()) vm.openHomeSettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            MomsLauncherTheme(accent = state.config.appearance.colour) {
                LauncherHost(state, vm)
            }
        }

        // Status bar hidden on her screens, shown in admin.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.uiState.map { it.screen }.distinctUntilChanged().collect(::applySystemBars)
            }
        }

        askForHomeRoleOnce()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed while the launcher exists (on top or behind another app).
        vm.onHomePressed()
    }

    override fun onStart() {
        super.onStart()
        vm.onForegrounded()
    }

    override fun onStop() {
        super.onStop()
        vm.onBackgrounded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The system can reveal bars (e.g. after a dialog or a swipe); hide them again.
        if (hasFocus) applySystemBars(vm.uiState.value.screen)
    }

    private fun applySystemBars(screen: Screen) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (screen == Screen.Admin) {
            controller.show(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    /** First run only: ask to become the Home app; if refused, open the Home settings once. */
    private fun askForHomeRoleOnce() {
        lifecycleScope.launch {
            val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val asked = withContext(Dispatchers.IO) {
                val asked = prefs.getBoolean(KEY_HOME_ROLE_ASKED, false)
                if (!asked) prefs.edit(commit = true) { putBoolean(KEY_HOME_ROLE_ASKED, true) }
                asked
            }
            if (asked || isHomeRoleHeld()) return@launch
            try {
                val roleManager = getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    homeRoleRequest.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                } else {
                    vm.openHomeSettings()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Home role request failed", e)
                vm.openHomeSettings()
            }
        }
    }

    private fun isHomeRoleHeld(): Boolean =
        try {
            getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true
        } catch (e: Exception) {
            Log.e(TAG, "Home role check failed", e)
            false
        }

    private companion object {
        const val TAG = "MainActivity"
        const val PREFS = "launcher_prefs"
        const val KEY_HOME_ROLE_ASKED = "home_role_asked"
    }
}

@Composable
private fun LauncherHost(state: LauncherUiState, vm: LauncherViewModel) {
    BackHandler {
        when (state.screen) {
            Screen.Home -> Unit // Back does nothing on her home screen.
            Screen.YouTube -> vm.resetToHome()
            Screen.Admin -> vm.closeAdmin()
        }
    }

    val ground = if (state.screen == Screen.Admin) LauncherColors.GroundAdmin else LauncherColors.GroundHer
    BoxWithConstraints(Modifier.fillMaxSize().background(ground).clipToBounds()) {
        if (!state.loaded) return@BoxWithConstraints
        // Scale is measured inside the system-bar insets but without the keyboard, so admin does not
        // shrink when it opens; the keyboard's extra height is padded inside instead, letting admin
        // content scroll above it.
        // systemBars + cutout rather than safeDrawing-minus-ime: the latter loses the navigation-bar inset
        // while the keyboard is up, which made the whole admin screen zoom slightly.
        val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val padding = insets.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val scale = Scale.of(
            width = maxWidth - padding.calculateLeftPadding(direction) - padding.calculateRightPadding(direction),
            height = maxHeight - padding.calculateTopPadding() - padding.calculateBottomPadding(),
        )
        CompositionLocalProvider(LocalScale provides scale) {
            // Her flowers sit against the physical screen edges, behind the (transparent) system bars.
            val flowersAlpha by animateFloatAsState(
                targetValue = if (state.screen != Screen.Admin && state.config.appearance.flowers) 1f else 0f,
                animationSpec = tween(SCREEN_FADE_MILLIS),
                label = "flowers",
            )
            if (flowersAlpha > 0f) BackgroundFlowers(Modifier.graphicsLayer { alpha = flowersAlpha })

            Box(Modifier.fillMaxSize().windowInsetsPadding(insets).windowInsetsPadding(WindowInsets.ime)) {
                Crossfade(
                    targetState = state.screen,
                    animationSpec = tween(SCREEN_FADE_MILLIS),
                    label = "screen",
                ) { screen ->
                    when (screen) {
                        Screen.Home -> HerHomeScreen(state, vm)
                        Screen.YouTube -> HerYouTubeScreen(state, vm)
                        Screen.Admin -> AdminScreen(state, vm)
                    }
                }
            }
        }
    }
}

private const val SCREEN_FADE_MILLIS = 150
