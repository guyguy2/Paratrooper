package com.happypuppy.paratrooper

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.happypuppy.paratrooper.ui.AppBuildInfo
import com.happypuppy.paratrooper.ui.SafeInsetsPx

class AndroidLauncher : AndroidApplication() {
    @Volatile
    private var firstFrameRendered: Boolean = false

    @Volatile
    private var safeInsetsPx: SafeInsetsPx = SafeInsetsPx()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartMs = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            !firstFrameRendered && (SystemClock.uptimeMillis() - splashStartMs) < SPLASH_MAX_HOLD_MS
        }
        super.onCreate(savedInstanceState)
        configureEdgeToEdgeDarkSystemBars()
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = false
        }
        val game = ParatrooperTacticalGdxGame(
            buildInfo = readBuildInfo(),
            onRateApp = { openPlayStore() },
            onFirstFrameRendered = { firstFrameRendered = true },
            safeInsetsPxProvider = { safeInsetsPx },
        )
        initialize(game, config)
        installWindowInsetsListener(game)
    }

    private fun installWindowInsetsListener(game: ParatrooperTacticalGdxGame) {
        val decor = window.decorView
        decor.setOnApplyWindowInsetsListener { view, insets ->
            val extracted = extractSafeInsets(insets)
            if (extracted != safeInsetsPx) {
                safeInsetsPx = extracted
                game.notifySafeInsetsChanged()
            }
            view.onApplyWindowInsets(insets)
        }
        decor.requestApplyInsets()
    }

    private fun extractSafeInsets(insets: WindowInsets): SafeInsetsPx {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val barsAndCutout = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            SafeInsetsPx(
                top = barsAndCutout.top.toFloat(),
                bottom = barsAndCutout.bottom.toFloat(),
                left = barsAndCutout.left.toFloat(),
                right = barsAndCutout.right.toFloat(),
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cutout = insets.displayCutout
            @Suppress("DEPRECATION")
            SafeInsetsPx(
                top = maxOf(insets.systemWindowInsetTop, cutout?.safeInsetTop ?: 0).toFloat(),
                bottom = maxOf(insets.systemWindowInsetBottom, cutout?.safeInsetBottom ?: 0).toFloat(),
                left = maxOf(insets.systemWindowInsetLeft, cutout?.safeInsetLeft ?: 0).toFloat(),
                right = maxOf(insets.systemWindowInsetRight, cutout?.safeInsetRight ?: 0).toFloat(),
            )
        } else {
            @Suppress("DEPRECATION")
            SafeInsetsPx(
                top = insets.systemWindowInsetTop.toFloat(),
                bottom = insets.systemWindowInsetBottom.toFloat(),
                left = insets.systemWindowInsetLeft.toFloat(),
                right = insets.systemWindowInsetRight.toFloat(),
            )
        }
    }

    private fun configureEdgeToEdgeDarkSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }

    private fun openPlayStore() {
        runOnUiThread {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(ParatrooperTacticalGdxGame.playStoreMarketUri(packageName)),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(ParatrooperTacticalGdxGame.playStoreWebUrl(packageName)),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    startActivity(webIntent)
                } catch (_: ActivityNotFoundException) {
                    // No Play Store or browser installed; ignore safely.
                }
            }
        }
    }

    private fun readBuildInfo(): AppBuildInfo {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        val vName = pkgInfo.versionName ?: "1.0.0"
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        return AppBuildInfo(
            versionName = vName,
            versionCode = vCode,
            systemReducedMotion = readSystemReducedMotion(),
            systemReducedMotionProvider = ::readSystemReducedMotion,
        )
    }

    private fun readSystemReducedMotion(): Boolean {
        val animScale = try {
            Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        return animScale == 0f
    }

    companion object {
        private const val SPLASH_MAX_HOLD_MS = 1_200L
    }
}
