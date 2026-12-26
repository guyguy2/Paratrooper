package com.happypuppy.paratrooper

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must define ParatrooperTheme.Base",
            stylesV35Xml.contains("ParatrooperTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun manifestOmitsInternetAndBuildTargetsApi36OrHigher() {
        val appDir = resolveAppDir()
        val manifestXml = File(appDir, "src/main/AndroidManifest.xml").readText()
        assertTrue(
            "Paratrooper must remain offline-first with zero INTERNET permission",
            !manifestXml.contains("android.permission.INTERNET"),
        )
        assertTrue(
            "AndroidManifest.xml must declare android:appCategory=\"game\" for Android 16 large screens",
            manifestXml.contains("""android:appCategory="game""""),
        )
        val configChangesMatch = Regex("""android:configChanges="([^"]+)"""").find(manifestXml)
        assertTrue("android:configChanges must be declared on AndroidLauncher", configChangesMatch != null)
        val configTokens = configChangesMatch!!.groupValues[1].split("|").toSet()
        for (required in listOf("smallestScreenSize", "density", "uiMode")) {
            assertTrue(
                "android:configChanges missing '$required' (found: $configTokens)",
                required in configTokens,
            )
        }

        val buildGradle = File(appDir, "build.gradle.kts").readText()
        val targetMatch = Regex("""targetSdk\s*=\s*(\d+)""").find(buildGradle)
        assertTrue("targetSdk must be declared in app/build.gradle.kts", targetMatch != null)
        val targetSdk = targetMatch!!.groupValues[1].toInt()
        assertTrue("targetSdk ($targetSdk) must be >= 36", targetSdk >= 36)
    }

    @Test
    fun iosPlistAndLauncherMeetAppStoreCapabilitiesAndReviewContract() {
        val repoRoot = resolveAppDir().parentFile
        val infoPlist = File(repoRoot, "ios/Info.plist.xml").readText()
        assertTrue(
            "ios/Info.plist.xml must declare UIRequiredDeviceCapabilities",
            infoPlist.contains("<key>UIRequiredDeviceCapabilities</key>"),
        )
        assertTrue(
            "ios/Info.plist.xml UIRequiredDeviceCapabilities must include arm64",
            infoPlist.contains("<string>arm64</string>"),
        )
        assertTrue(
            "ios/Info.plist.xml must declare ITSAppUsesNonExemptEncryption false",
            Regex("""<key>ITSAppUsesNonExemptEncryption</key>\s*<false\s*/>""").containsMatchIn(infoPlist),
        )
        assertTrue(
            "ios/Info.plist.xml must inject AppleAppId via robovm.properties",
            Regex("""<key>AppleAppId</key>\s*<string>\$\{app\.appleAppId\}</string>""").containsMatchIn(infoPlist),
        )

        val iosLauncher = File(
            repoRoot,
            "ios/src/main/kotlin/com/happypuppy/paratrooper/IOSLauncher.kt",
        ).readText()
        assertTrue(
            "IOSLauncher.kt must not call deprecated SKStoreReviewController.requestReview()",
            !iosLauncher.contains("requestReview()"),
        )
        assertTrue(
            "IOSLauncher.kt must use requestReviewInScene(scene) fallback",
            iosLauncher.contains("requestReviewInScene("),
        )
        assertTrue(
            "IOSLauncher.kt must read AppleAppId from NSBundle",
            iosLauncher.contains("\"AppleAppId\""),
        )
    }
}
