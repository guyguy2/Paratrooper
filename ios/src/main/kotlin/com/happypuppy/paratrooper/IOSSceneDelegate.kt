package com.happypuppy.paratrooper

import org.robovm.apple.uikit.UIApplication
import org.robovm.apple.uikit.UIScene
import org.robovm.apple.uikit.UISceneConnectionOptions
import org.robovm.apple.uikit.UISceneSession
import org.robovm.apple.uikit.UIWindowScene
import org.robovm.apple.uikit.UIWindowSceneDelegateAdapter
import org.robovm.objc.annotation.CustomClass

/**
 * UIScene lifecycle adapter for libGDX RoboVM on iOS 27+.
 * Attaches libGDX's UIWindow to the active UIWindowScene and forwards lifecycle
 * callbacks to [IOSLauncher] so pause() and resume() continue firing reliably.
 */
@CustomClass("IOSSceneDelegate")
class IOSSceneDelegate : UIWindowSceneDelegateAdapter() {

    private fun launcher(): IOSLauncher? =
        UIApplication.getSharedApplication().delegate as? IOSLauncher

    override fun willConnect(
        scene: UIScene,
        session: UISceneSession,
        connectionOptions: UISceneConnectionOptions,
    ) {
        val windowScene = scene as? UIWindowScene ?: return
        val window = launcher()?.iosApplication?.uiWindow ?: return
        window.windowScene = windowScene
        setWindow(window)
        window.makeKeyAndVisible()
        launcher()?.notifySafeInsetsChanged()
    }

    override fun sceneWillEnterForeground(scene: UIScene) {
        launcher()?.willEnterForeground(UIApplication.getSharedApplication())
    }

    override fun sceneDidBecomeActive(scene: UIScene) {
        launcher()?.didBecomeActive(UIApplication.getSharedApplication())
        launcher()?.notifySafeInsetsChanged()
    }

    override fun sceneWillResignActive(scene: UIScene) {
        launcher()?.willResignActive(UIApplication.getSharedApplication())
    }
}
