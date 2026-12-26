package com.happypuppy.paratrooper

import com.badlogic.gdx.backends.iosrobovm.IOSApplication
import com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration
import com.badlogic.gdx.graphics.glutils.HdpiMode
import com.happypuppy.paratrooper.ui.AppBuildInfo
import com.happypuppy.paratrooper.ui.SafeInsetsPx
import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.foundation.NSAutoreleasePool
import org.robovm.apple.foundation.NSBundle
import org.robovm.apple.foundation.NSThread
import org.robovm.apple.foundation.NSURL
import org.robovm.apple.uikit.UIAccessibilityGlobals
import org.robovm.apple.uikit.UIApplication
import org.robovm.apple.uikit.UIApplicationOpenURLOptions
import org.robovm.apple.uikit.UIImpactFeedbackGenerator
import org.robovm.apple.uikit.UIImpactFeedbackStyle
import org.robovm.apple.uikit.UINotificationFeedbackGenerator
import org.robovm.apple.uikit.UINotificationFeedbackType
import org.robovm.objc.ObjCClass
import org.robovm.objc.block.VoidBooleanBlock

class IOSLauncher : IOSApplication.Delegate() {
    /** The libGDX application; [IOSSceneDelegate] attaches its window to the UIWindowScene. */
    internal var iosApplication: IOSApplication? = null
        private set

    private var gameInstance: ParatrooperTacticalGdxGame? = null

    private var lightImpact: UIImpactFeedbackGenerator? = null
    private var mediumImpact: UIImpactFeedbackGenerator? = null
    private var heavyImpact: UIImpactFeedbackGenerator? = null
    private var errorNotification: UINotificationFeedbackGenerator? = null

    override fun createApplication(): IOSApplication {
        val config = IOSApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useHaptics = false
            allowIpod = true
            statusBarVisible = true
            orientationPortrait = true
            orientationLandscape = false
            // Logical mode keeps UIKit safeAreaInsets (points) aligned with Gdx.graphics.height.
            hdpiMode = HdpiMode.Logical
        }
        val (versionName, versionCode) = readBundleVersion()
        val appleAppId = readAppleAppId()
        val buildInfo = AppBuildInfo(
            versionName = versionName,
            versionCode = versionCode,
            systemReducedMotion = readSystemReducedMotion(),
            systemReducedMotionProvider = { readSystemReducedMotion() },
            storeLabel = APP_STORE_LABEL,
            showRateApp = AppStoreLinks.writeReviewUrl(appleAppId) != null,
        )
        val game = ParatrooperTacticalGdxGame(
            buildInfo = buildInfo,
            onRateApp = { openRateApp() },
            safeInsetsPxProvider = { readSafeAreaInsets() },
            onHapticTap = { durationMs -> triggerHaptic(durationMs) },
        )
        gameInstance = game
        return IOSApplication(game, config).also { iosApplication = it }
    }

    internal fun notifySafeInsetsChanged() {
        gameInstance?.notifySafeInsetsChanged()
    }

    private fun triggerHaptic(durationMs: Int) {
        runOnMainThread {
            try {
                when {
                    durationMs >= 50 -> {
                        val gen = errorNotification
                            ?: UINotificationFeedbackGenerator().also { errorNotification = it }
                        gen.prepare()
                        gen.notificationOccurred(UINotificationFeedbackType.Error)
                    }
                    durationMs >= 30 -> {
                        val gen = heavyImpact
                            ?: createImpactGenerator(UIImpactFeedbackStyle.Heavy).also { heavyImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                    durationMs >= 20 -> {
                        val gen = mediumImpact
                            ?: createImpactGenerator(UIImpactFeedbackStyle.Medium).also { mediumImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                    else -> {
                        val gen = lightImpact
                            ?: createImpactGenerator(UIImpactFeedbackStyle.Light).also { lightImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                }
            } catch (_: Throwable) {
                // Ignore simulator/hardware haptic failures.
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun createImpactGenerator(style: UIImpactFeedbackStyle): UIImpactFeedbackGenerator =
        UIImpactFeedbackGenerator(style)

    private fun openRateApp() {
        runOnMainThread {
            try {
                val reviewUrl = AppStoreLinks.writeReviewUrl(readAppleAppId())
                if (reviewUrl != null) {
                    UIApplication.getSharedApplication().openURL(
                        NSURL(reviewUrl),
                        UIApplicationOpenURLOptions(),
                        VoidBooleanBlock { success ->
                            if (!success) {
                                requestInAppReviewFallback()
                            }
                        },
                    )
                } else {
                    requestInAppReviewFallback()
                }
            } catch (_: Throwable) {
                // Best-effort rating trigger; never crash the game.
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestInAppReviewFallback() {
        val scene = iosApplication?.uiWindow?.windowScene ?: return
        org.robovm.apple.storekit.SKStoreReviewController.requestReviewInScene(scene)
    }

    private fun readAppleAppId(): String {
        return try {
            NSBundle.getMainBundle()
                .getInfoDictionaryObject("AppleAppId")
                ?.toString()
                ?.trim()
                .orEmpty()
        } catch (_: Throwable) {
            ""
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (NSThread.isCurrentThreadMainThread()) {
            block()
        } else {
            DispatchQueue.getMainQueue().async { block() }
        }
    }

    private fun readBundleVersion(): Pair<String, Long> {
        return try {
            val bundle = NSBundle.getMainBundle()
            val versionName = bundle.getInfoDictionaryObject("CFBundleShortVersionString")
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_VERSION_NAME
            val versionCode = bundle.getInfoDictionaryObject("CFBundleVersion")
                ?.toString()
                ?.toLongOrNull()
                ?: DEFAULT_VERSION_CODE
            versionName to versionCode
        } catch (_: Throwable) {
            DEFAULT_VERSION_NAME to DEFAULT_VERSION_CODE
        }
    }

    private fun readSafeAreaInsets(): SafeInsetsPx {
        return try {
            val insets = iosApplication?.uiWindow?.safeAreaInsets ?: return SafeInsetsPx()
            SafeInsetsPx(
                top = insets.top.toFloat(),
                bottom = insets.bottom.toFloat(),
                left = insets.left.toFloat(),
                right = insets.right.toFloat(),
            )
        } catch (_: Throwable) {
            SafeInsetsPx()
        }
    }

    private fun readSystemReducedMotion(): Boolean {
        return try {
            UIAccessibilityGlobals.isReduceMotionEnabled()
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val DEFAULT_VERSION_NAME = "1.0.0"
        private const val DEFAULT_VERSION_CODE = 1L
        private const val APP_STORE_LABEL = "App Store"

        @JvmStatic
        fun main(argv: Array<String>) {
            val pool = NSAutoreleasePool()
            // Register @CustomClass before UIApplication.main so iOS 27 UIKit resolves IOSSceneDelegate.
            ObjCClass.getByType(IOSSceneDelegate::class.java)
            UIApplication.main<UIApplication, IOSLauncher>(argv, null, IOSLauncher::class.java)
            pool.close()
        }
    }
}
