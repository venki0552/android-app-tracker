package dev.ambati.apptracker.ui

import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.ChangeEvent
import dev.ambati.apptracker.model.ManifestQueries
import dev.ambati.apptracker.model.PermissionEntry
import dev.ambati.apptracker.model.QueryIntent
import dev.ambati.apptracker.model.ScanResult
import dev.ambati.apptracker.model.SpecialAccess
import dev.ambati.apptracker.model.TrackerSdk
import dev.ambati.apptracker.scan.PermissionCatalog
import dev.ambati.apptracker.scan.RiskEngine

/** Fictional apps with realistic data, run through the real RiskEngine. */
object SampleData {
    const val NOW = 1_797_018_000_000L
    private const val DAY = 86_400_000L

    private val bigQueryList = buildList {
        addAll(listOf(
            "com.chase.sig.android", "com.wf.wellsfargomobile", "com.infonow.bofa", "com.venmo",
            "com.squareup.cash", "com.paypal.android.p2pmobile", "com.phonepe.app", "net.one97.paytm",
            "com.google.android.apps.nbu.paisa.user", "com.coinbase.android", "com.robinhood.android",
            "com.binance.dev", "com.tinder", "com.bumble.app", "co.hinge.app", "com.grindrapp.android",
            "com.flo.health.tracker", "com.clue.android", "com.muslimpro", "com.sirma.mobile.bible.android",
            "com.anydesk.anydeskandroid", "com.teamviewer.quicksupport.market", "com.topjohnwu.magisk",
            "com.earnin.earninapp", "com.moneylion", "com.whatsapp", "com.instagram.android",
            "com.amazon.mShop.android.shopping", "com.einnovation.temu",
        ))
        repeat(683) { add("com.example.game$it.play") }
    }

    private fun perms(vararg granted: String, denied: List<String> = emptyList()) =
        granted.map { PermissionEntry(it, PermissionCatalog.friendly(it), true, true) } +
            denied.map { PermissionEntry(it, PermissionCatalog.friendly(it), false, true) }

    private fun report(
        pkg: String, label: String, installer: String? = "com.android.vending",
        permissions: List<PermissionEntry> = emptyList(), special: Set<SpecialAccess> = emptySet(),
        queries: ManifestQueries = ManifestQueries(), trackers: List<String> = emptyList(), codeScanned: Boolean = true,
        qap: Boolean = false, installedHere: Int = 0, isSystem: Boolean = false, target: Int = 35,
        installedDaysAgo: Int = 30,
    ): AppReport {
        val sdks = trackers.map { TrackerSdk(it, CATS[it] ?: listOf("Analytics")) }
        val concerns = RiskEngine.evaluate(
            RiskEngine.Input(
                isSystem, installer, target, permissions, qap, special, queries, sdks, installedHere,
                installerVerified = installer != null, codeScanError = null, defaultRoles = emptySet(),
            )
        )
        return AppReport(
            pkg, label, "4.12.0", 412, NOW - installedDaysAgo * DAY, NOW - 2 * DAY, installer,
            isSystem, target, qap, permissions, special, queries, sdks, codeScanned, concerns,
        )
    }

    private val CATS = mapOf(
        "AppsFlyer" to listOf("Analytics", "Profiling"),
        "Adjust" to listOf("Analytics"),
        "CleverTap" to listOf("Analytics", "Profiling"),
        "AppLovin (MAX and SparkLabs)" to listOf("Advertisement"),
        "Facebook Ads" to listOf("Advertisement"),
        "Google AdMob" to listOf("Advertisement"),
        "Google Firebase Analytics" to listOf("Analytics"),
        "Google CrashLytics" to listOf("Crash reporting"),
        "Unity3d Ads" to listOf("Advertisement"),
        "ironSource" to listOf("Advertisement"),
        "Vungle" to listOf("Advertisement"),
        "Mintegral" to listOf("Advertisement"),
        "Inmobi" to listOf("Advertisement", "Location"),
        "Amplitude" to listOf("Analytics"),
        "Braze (formerly Appboy)" to listOf("Analytics", "Profiling"),
        "Pilgrim by Foursquare" to listOf("Location"),
    )

    val installedPkgs = setOf(
        "com.chase.sig.android", "com.venmo", "com.phonepe.app", "com.robinhood.android",
        "com.coinbase.android", "com.whatsapp", "com.amazon.mShop.android.shopping",
        "com.flo.health.tracker", "com.instagram.android",
    )

    val reports: List<AppReport> = listOf(
        report(
            "com.quickloan.pro", "QuickLoan Pro", installer = null,
            permissions = perms(
                "android.permission.READ_SMS", "android.permission.RECEIVE_SMS",
                "android.permission.READ_CONTACTS", "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.READ_CALL_LOG",
            ),
            special = setOf(SpecialAccess.ACCESSIBILITY, SpecialAccess.OVERLAY),
            queries = ManifestQueries(packages = bigQueryList),
            trackers = listOf("AppsFlyer", "Google Firebase Analytics", "Facebook Ads", "Adjust", "CleverTap", "AppLovin (MAX and SparkLabs)"),
            installedHere = 9, installedDaysAgo = 1,
        ),
        report(
            "com.shopnow.app", "ShopNow",
            permissions = perms("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION",
                denied = listOf("android.permission.READ_CONTACTS")),
            queries = ManifestQueries(
                packages = bigQueryList.take(120),
                intents = listOf(QueryIntent(listOf("android.intent.action.MAIN"), listOf("android.intent.category.LAUNCHER"), emptyList(), emptyList(), emptyList())),
            ),
            trackers = listOf("AppsFlyer", "Google AdMob", "Google Firebase Analytics", "Braze (formerly Appboy)"),
            installedHere = 7,
        ),
        report(
            "com.fitpulse.tracker", "FitPulse",
            permissions = perms("android.permission.ACCESS_BACKGROUND_LOCATION", "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.ACTIVITY_RECOGNITION", "android.permission.BODY_SENSORS"),
            special = setOf(SpecialAccess.NOTIFICATION_LISTENER),
            trackers = listOf("Amplitude", "Google Firebase Analytics", "Pilgrim by Foursquare"),
        ),
        report(
            "com.weathertoday", "Weather Today",
            permissions = perms("android.permission.ACCESS_FINE_LOCATION"),
            qap = true, trackers = listOf("Google AdMob", "Unity3d Ads", "ironSource", "Vungle", "Mintegral", "Inmobi"),
        ),
        report(
            "com.chatbox.messenger", "ChatBox",
            permissions = perms("android.permission.CAMERA", "android.permission.RECORD_AUDIO", "android.permission.READ_CONTACTS"),
            queries = ManifestQueries(packages = listOf("com.whatsapp", "org.telegram.messenger", "com.facebook.orca")),
            installedHere = 1,
        ),
        report(
            "com.photoedit.studio", "PhotoEdit Studio",
            permissions = perms("android.permission.READ_MEDIA_IMAGES", "android.permission.CAMERA"),
            trackers = listOf("Google Firebase Analytics", "Google CrashLytics"), codeScanned = false,
        ),
        report("org.notes.simple", "Simple Notes", installer = "org.fdroid.fdroid"),
        report("com.bankapp.mobile", "My Bank", permissions = perms("android.permission.CAMERA"),
            queries = ManifestQueries(packages = listOf("com.anydesk.anydeskandroid", "com.teamviewer.quicksupport.market", "com.topjohnwu.magisk")),
            installedHere = 0),
    )

    val result = ScanResult(
        reports = reports.sortedByDescending { it.score },
        scannedAt = NOW,
        watchedBy = mapOf(
            "com.whatsapp" to listOf("com.quickloan.pro", "com.shopnow.app", "com.chatbox.messenger"),
            "com.chase.sig.android" to listOf("com.quickloan.pro", "com.shopnow.app"),
            "com.flo.health.tracker" to listOf("com.quickloan.pro", "com.shopnow.app"),
            "com.robinhood.android" to listOf("com.quickloan.pro"),
            "com.venmo" to listOf("com.quickloan.pro", "com.shopnow.app"),
            "com.phonepe.app" to listOf("com.quickloan.pro", "com.shopnow.app"),
        ),
    )

    /** Extra installed apps (no concerns) so the reverse view can resolve labels. */
    val installedStubs: List<AppReport> = listOf(
        "com.chase.sig.android" to "Chase", "com.venmo" to "Venmo", "com.phonepe.app" to "PhonePe",
        "com.robinhood.android" to "Robinhood", "com.coinbase.android" to "Coinbase",
        "com.whatsapp" to "WhatsApp", "com.amazon.mShop.android.shopping" to "Amazon",
        "com.flo.health.tracker" to "Flo", "com.instagram.android" to "Instagram",
    ).map { (p, l) -> report(p, l) }

    val fullResult = result.copy(reports = result.reports + installedStubs)

    val events = listOf(
        ChangeEvent(NOW - 1 * DAY, ChangeEvent.Type.INSTALLED, "com.quickloan.pro", "QuickLoan Pro",
            "9 concern(s): Accessibility service ON; Allowed: Read your SMS (incl. OTPs); Allowed: Receive SMS as they arrive (incl. OTPs)"),
        ChangeEvent(NOW - 1 * DAY + 600_000, ChangeEvent.Type.SPECIAL_ACCESS_ON, "com.quickloan.pro", "QuickLoan Pro", "Accessibility service ON"),
        ChangeEvent(NOW - 2 * DAY, ChangeEvent.Type.PERMISSION_GRANTED, "com.fitpulse.tracker", "FitPulse", "Location all the time (background)"),
        ChangeEvent(NOW - 2 * DAY, ChangeEvent.Type.UPDATED, "com.shopnow.app", "ShopNow", "Version 4.12.0"),
        ChangeEvent(NOW - 2 * DAY, ChangeEvent.Type.QUERIES_CHANGED, "com.shopnow.app", "ShopNow", "Now checks for 120 apps (was 64)."),
        ChangeEvent(NOW - 5 * DAY, ChangeEvent.Type.REMOVED, "com.oldgame", "Tap Tap Hero", "Uninstalled"),
        ChangeEvent(NOW - 9 * DAY, ChangeEvent.Type.BASELINE, "", "All apps", "Recorded 214 apps as the starting point."),
    )
}
