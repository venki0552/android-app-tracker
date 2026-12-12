package dev.ambati.apptracker.scan

import dev.ambati.apptracker.model.TrackerSdk

/**
 * Spots well-known ad/analytics SDKs from the component class names an app declares
 * (activities, services, receivers, providers). This is a lightweight, manifest-only check;
 * a deeper scan would match class names inside the app's DEX files (what Exodus does).
 */
object ManifestTrackers {

    private val SIGNATURES: List<Triple<String, String, String>> = listOf(
        Triple("com.google.android.gms.ads", "Google AdMob", "Advertisement"),
        Triple("com.google.firebase.analytics", "Firebase Analytics", "Analytics"),
        Triple("com.google.android.gms.measurement", "Google Analytics for Firebase", "Analytics"),
        Triple("com.google.firebase.messaging", "Firebase Cloud Messaging", "Messaging"),
        Triple("com.facebook.ads", "Meta Audience Network", "Advertisement"),
        Triple("com.facebook.FacebookActivity", "Facebook SDK", "Analytics"),
        Triple("com.facebook.CustomTabActivity", "Facebook Login", "Analytics"),
        Triple("com.facebook.internal", "Facebook SDK", "Analytics"),
        Triple("com.appsflyer", "AppsFlyer", "Profiling"),
        Triple("com.adjust.sdk", "Adjust", "Profiling"),
        Triple("io.branch", "Branch", "Profiling"),
        Triple("com.singular.sdk", "Singular", "Profiling"),
        Triple("com.kochava", "Kochava", "Profiling"),
        Triple("com.amplitude", "Amplitude", "Analytics"),
        Triple("com.mixpanel", "Mixpanel", "Analytics"),
        Triple("com.segment.analytics", "Segment", "Analytics"),
        Triple("com.clevertap", "CleverTap", "Analytics"),
        Triple("com.moengage", "MoEngage", "Analytics"),
        Triple("com.onesignal", "OneSignal", "Analytics"),
        Triple("com.braze", "Braze", "Analytics"),
        Triple("com.appboy", "Braze", "Analytics"),
        Triple("com.applovin", "AppLovin", "Advertisement"),
        Triple("com.ironsource", "ironSource", "Advertisement"),
        Triple("com.unity3d.ads", "Unity Ads", "Advertisement"),
        Triple("com.unity3d.services", "Unity Ads", "Advertisement"),
        Triple("com.vungle", "Vungle / Liftoff", "Advertisement"),
        Triple("com.chartboost", "Chartboost", "Advertisement"),
        Triple("com.inmobi", "InMobi", "Advertisement"),
        Triple("com.mbridge", "Mintegral", "Advertisement"),
        Triple("com.bytedance.sdk", "Pangle (ByteDance)", "Advertisement"),
        Triple("com.startapp", "Start.io", "Advertisement"),
        Triple("com.yandex.mobile.ads", "Yandex Ads", "Advertisement"),
        Triple("com.huawei.hms.ads", "Huawei Ads", "Advertisement"),
        Triple("com.tapjoy", "Tapjoy", "Advertisement"),
        Triple("com.fyber", "Digital Turbine / Fyber", "Advertisement"),
        Triple("com.smaato", "Smaato", "Advertisement"),
        Triple("com.criteo", "Criteo", "Advertisement"),
        Triple("com.taboola", "Taboola", "Advertisement"),
        Triple("com.outbrain", "Outbrain", "Advertisement"),
        Triple("com.mopub", "MoPub", "Advertisement"),
        Triple("com.adcolony", "AdColony", "Advertisement"),
        Triple("com.batch.android", "Batch", "Analytics"),
        Triple("com.airship", "Airship", "Analytics"),
        Triple("com.urbanairship", "Airship", "Analytics"),
        Triple("com.microsoft.clarity", "Microsoft Clarity", "Analytics"),
        Triple("com.uxcam", "UXCam", "Analytics"),
        Triple("com.smartlook", "Smartlook", "Analytics"),
        Triple("com.instabug", "Instabug", "Crash reporting"),
        Triple("io.sentry", "Sentry (crash reports)", "Crash reporting"),
        Triple("com.google.firebase.crashlytics", "Crashlytics (crash reports)", "Crash reporting"),
        Triple("com.newrelic", "New Relic", "Crash reporting"),
        Triple("com.datadog", "Datadog", "Crash reporting"),
        Triple("com.truecaller.android.sdk", "Truecaller SDK", "Analytics"),
    )

    /** Fallback until the app's code has been scanned with the Exodus signatures. */
    fun detect(componentNames: Collection<String>): List<TrackerSdk> {
        val found = LinkedHashMap<String, TrackerSdk>()
        for (component in componentNames) {
            for ((prefix, name, category) in SIGNATURES) {
                if (component.startsWith(prefix)) found.getOrPut(name) { TrackerSdk(name, listOf(category)) }
            }
        }
        return found.values.toList()
    }
}
