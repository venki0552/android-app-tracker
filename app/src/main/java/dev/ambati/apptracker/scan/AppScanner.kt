package dev.ambati.apptracker.scan

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import dev.ambati.apptracker.data.ScanCache
import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.PermissionEntry
import dev.ambati.apptracker.model.ScanResult
import java.security.MessageDigest

/**
 * Builds an [AppReport] for every installed app.
 *
 * Cost model:
 *  - Every scan: one cheap PackageManager call per app (permissions + grant state) and the
 *    device-wide special-access lists. Nothing touches APK files.
 *  - Only for apps that are new or updated since the last scan (ScanCache miss): read the
 *    manifest from the APK and list its components.
 *  - Code (DEX) tracker scan: separate step, see [scanCode], run by the repository.
 */
class AppScanner(private val context: Context, private val cache: ScanCache) {

    private val pm: PackageManager = context.packageManager
    private val dangerousCache = HashMap<String, Boolean>()
    private val verifiedStores = HashMap<String, Boolean>()
    private val dexScanner by lazy {
        val json = context.assets.open("exodus_trackers.json").bufferedReader().use { it.readText() }
        DexScanner(ExodusMatcher.fromJson(json))
    }

    private var installedNames: Set<String> = emptySet()

    /** APK manifests read during the last [scanAll] (cache misses). For logs. */
    var lastApkReads = 0
        private set
    private var special: SpecialAccessReader? = null

    fun scanAll(): ScanResult {
        special = SpecialAccessReader(context)
        verifiedStores.clear() // a store can be installed or removed between scans
        lastApkReads = 0
        val installed = installedPackages(0)
        installedNames = installed.map { it.packageName }.toHashSet()

        val reports = installed.mapNotNull { base ->
            if (base.packageName == context.packageName) return@mapNotNull null
            runCatching { buildReport(base.packageName) }.getOrNull()
        }
        cache.retainAndSave(installedNames)
        return ScanResult(
            reports = sortReports(reports),
            scannedAt = System.currentTimeMillis(),
            watchedBy = reverseIndex(reports),
        )
    }

    /** Apps whose code hasn't been scanned yet: user apps first, most recently changed first. */
    fun pendingCodeScan(result: ScanResult): List<String> =
        result.reports.filter { !it.codeScanned && !it.isSystem }
            .sortedByDescending { it.lastUpdateTime }
            .map { it.packageName }

    /** Reads the app's DEX files and stores matched trackers in the cache. */
    fun scanCode(pkg: String): DexScanner.Result? {
        val info = runCatching { packageInfo(pkg, 0) }.getOrNull() ?: return null
        val app = info.applicationInfo ?: return null
        val apks = listOfNotNull(app.sourceDir) + app.splitSourceDirs.orEmpty()
        val r = dexScanner.scanApk(apks)
        // Keep what was found, together with what could not be read, so the report says "incomplete".
        cache.setCodeTrackers(pkg, info.lastUpdateTime, r.trackers, r.error)
        return r
    }

    /** Re-creates the reports for [pkgs] from cache (cheap) and swaps them into [result]. */
    fun rebuild(result: ScanResult, pkgs: Collection<String>): ScanResult {
        val fresh = pkgs.mapNotNull { p -> runCatching { buildReport(p) }.getOrNull() }.associateBy { it.packageName }
        val merged = result.reports.map { fresh[it.packageName] ?: it }
        return result.copy(reports = sortReports(merged))
    }

    fun saveCache() = cache.retainAndSave(installedNames)

    private fun sortReports(list: List<AppReport>) =
        list.sortedWith(compareByDescending<AppReport> { it.score }.thenBy { it.label.lowercase() })

    private fun reverseIndex(reports: List<AppReport>): Map<String, List<String>> {
        val watchedBy = HashMap<String, MutableList<String>>()
        for (r in reports) for (q in r.queries.packages) {
            if (q in installedNames && q != r.packageName) watchedBy.getOrPut(q) { mutableListOf() } += r.packageName
        }
        return watchedBy
    }

    private fun buildReport(pkg: String): AppReport {
        val info = packageInfo(pkg, PackageManager.GET_PERMISSIONS)
        val app = info.applicationInfo ?: throw IllegalStateException("no app info")
        val isSystem = app.flags and ApplicationInfo.FLAG_SYSTEM != 0
        val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(pkg)

        val requested = info.requestedPermissions?.toList().orEmpty()
        val reqFlags = info.requestedPermissionsFlags
        val permissions = requested.mapIndexed { idx, name ->
            val granted = reqFlags != null && idx < reqFlags.size &&
                (reqFlags[idx] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            PermissionEntry(name, PermissionCatalog.friendly(name), granted, isDangerous(name))
        }

        val cached = cache.get(pkg, info.lastUpdateTime) ?: readApk(pkg, info.lastUpdateTime, app.sourceDir)
        val codeScanned = cached.codeTrackers != null
        val trackers = cached.codeTrackers ?: cached.manifestTrackers
        val specialAccess = special?.forPackage(pkg, app.uid, requested.toSet()).orEmpty()
        val installer = installerOf(pkg)
        val requestsQap = "android.permission.QUERY_ALL_PACKAGES" in requested

        val concerns = RiskEngine.evaluate(
            RiskEngine.Input(
                isSystem = isSystem,
                installer = installer,
                targetSdk = app.targetSdkVersion,
                permissions = permissions,
                requestsQueryAllPackages = requestsQap,
                specialAccess = specialAccess,
                queries = cached.queries,
                trackers = trackers,
                queriedInstalledCount = cached.queries.packages.count { it in installedNames },
                installerVerified = isVerifiedStore(installer),
                codeScanError = cached.codeScanError,
                defaultRoles = special?.rolesFor(pkg).orEmpty(),
            )
        )

        @Suppress("DEPRECATION")
        val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

        return AppReport(
            packageName = pkg,
            label = label,
            versionName = info.versionName,
            versionCode = versionCode,
            firstInstallTime = info.firstInstallTime,
            lastUpdateTime = info.lastUpdateTime,
            installer = installer,
            isSystem = isSystem,
            targetSdk = app.targetSdkVersion,
            requestsQueryAllPackages = requestsQap,
            permissions = permissions.sortedWith(compareByDescending<PermissionEntry> { it.granted }.thenBy { it.name }),
            specialAccess = specialAccess,
            queries = cached.queries,
            trackers = trackers,
            codeScanned = codeScanned,
            concerns = concerns,
            codeScanError = cached.codeScanError,
        )
    }

    /** Cache miss (new or updated app): read the manifest and list components once. */
    private fun readApk(pkg: String, lastUpdate: Long, apk: String?): ScanCache.Entry {
        lastApkReads++
        val queries = ManifestReader.readQueries(apk)
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
        val components = runCatching {
            val i = packageInfo(pkg, flags)
            buildList {
                i.activities?.forEach { add(it.name) }
                i.services?.forEach { add(it.name) }
                i.receivers?.forEach { add(it.name) }
                i.providers?.forEach { add(it.name) }
            }
        }.getOrDefault(emptyList()) // huge apps can overflow Binder; manifest SDK hints are optional
        val entry = ScanCache.Entry(lastUpdate, queries, ManifestTrackers.detect(components), codeTrackers = null)
        cache.put(pkg, entry)
        return entry
    }

    private fun isDangerous(name: String): Boolean = dangerousCache.getOrPut(name) {
        try {
            val pi = pm.getPermissionInfo(name, 0)
            val protection = if (Build.VERSION.SDK_INT >= 28) pi.protection
            else @Suppress("DEPRECATION") (pi.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE)
            protection == PermissionInfo.PROTECTION_DANGEROUS
        } catch (_: Exception) {
            false
        }
    }

    /**
     * True when [installer] is a pre-installed app, or is signed with a store key we know.
     * The package name alone is not proof: any app can be named "org.fdroid.fdroid".
     */
    private fun isVerifiedStore(installer: String?): Boolean {
        if (installer == null) return false
        return verifiedStores.getOrPut(installer) {
            try {
                val app = packageInfo(installer, 0).applicationInfo
                when {
                    app == null -> false
                    app.flags and ApplicationInfo.FLAG_SYSTEM != 0 -> true
                    else -> KnownStores.certificatesFor(installer).any { signedWith(installer, it) }
                }
            } catch (_: Exception) {
                false // not installed any more, or not visible: can't be confirmed
            }
        }
    }

    private fun signedWith(pkg: String, sha256: ByteArray): Boolean =
        if (Build.VERSION.SDK_INT >= 28) {
            pm.hasSigningCertificate(pkg, sha256, PackageManager.CERT_INPUT_SHA256)
        } else {
            @Suppress("DEPRECATION", "PackageManagerGetSignatures")
            val signatures = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures.orEmpty()
            signatures.any { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).contentEquals(sha256) }
        }

    private fun installerOf(pkg: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(pkg).installingPackageName
        } else {
            @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
        }
    } catch (_: Exception) {
        null
    }

    private fun installedPackages(flags: Int): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION") pm.getInstalledPackages(flags)
        }

    private fun packageInfo(pkg: String, flags: Int): PackageInfo =
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION") pm.getPackageInfo(pkg, flags)
        }
}
