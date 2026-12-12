package dev.ambati.apptracker.scan

/**
 * Groups the package names an app checks for into categories that say something about
 * the person (money, dating, health, religion...). Known packages first, then keyword guesses.
 * Extend KNOWN freely — this list is the main thing that makes a 700-entry query list readable.
 */
object PackageCategories {

    enum class Category(val label: String, val sensitive: Boolean) {
        FINANCE("Banking & payments", true),
        CRYPTO("Crypto & trading", true),
        LOANS("Loans & credit", true),
        DATING("Dating", true),
        HEALTH("Health & period tracking", true),
        RELIGION("Religion", true),
        REMOTE_ACCESS("Remote-control tools", true),
        ROOT_TOOLS("Root / modding tools", true),
        VPN("VPN & privacy", false),
        SOCIAL("Social & messaging", false),
        SHOPPING("Shopping", false),
        GAMES("Games", false),
        OTHER("Other", false),
    }

    private val KNOWN: Map<String, Category> = buildMap {
        // US banking & payments
        listOf(
            "com.chase.sig.android", "com.wf.wellsfargomobile", "com.infonow.bofa",
            "com.citi.citimobile", "com.usbank.mobilebanking", "com.capitalone.mobile",
            "com.americanexpress.android.acctsvcs.us", "com.discoverfinancial.mobile",
            "com.paypal.android.p2pmobile", "com.venmo", "com.squareup.cash",
            "com.zellepay.zelle", "com.sofi.mobile", "com.chime.android",
            "com.ally.MobileBanking", "com.pnc.ecommerce.mobile", "com.truist.mobile",
            "com.schwab.mobile", "com.fidelity.android", "com.vanguard",
            "com.intuit.mint", "com.creditkarma.mobile", "com.google.android.apps.walletnfcrel",
            "com.samsung.android.spay",
        ).forEach { put(it, Category.FINANCE) }
        // India banking & UPI
        listOf(
            "net.one97.paytm", "com.phonepe.app", "com.google.android.apps.nbu.paisa.user",
            "in.org.npci.upiapp", "in.amazon.mShop.android.shopping",
            "com.sbi.lotusintouch", "com.sbi.SBIFreedomPlus", "com.snapwork.hdfc",
            "com.csam.icici.bank.imobile", "com.axis.mobile", "com.msf.kbank.mobile",
            "com.bankofbaroda.mconnect", "com.mobikwik_new", "com.freecharge.android",
            "com.dreamplug.androidapp",
        ).forEach { put(it, Category.FINANCE) }
        // Crypto & trading
        listOf(
            "com.coinbase.android", "com.binance.dev", "com.robinhood.android",
            "com.webull.trade", "com.zerodha.kite3", "com.nextbillion.groww",
            "io.metamask",
            "com.wallet.crypto.trustapp", "com.etrade.mobilepro.activity", "com.upstox.pro",
        ).forEach { put(it, Category.CRYPTO) }
        // Loans
        listOf(
            "com.earnin.earninapp", "com.moneylion",
            "com.navi.android", 
            
        ).forEach { put(it, Category.LOANS) }
        // Dating
        listOf(
            "com.tinder", "com.bumble.app", "co.hinge.app", "com.okcupid.okcupid",
            "com.grindrapp.android", "com.match.android.matchmobile", "com.pof.android",
            "com.badoo.mobile", 
            "com.trulymadly.android.app", "com.shaadi.android",
            "com.jeevansathi.android", "com.bharatmatrimony",
        ).forEach { put(it, Category.DATING) }
        // Health
        listOf(
            "com.clue.android", "com.period.tracker.lite", "com.flo.health.tracker",
            "org.iggymedia.periodtracker", "com.glow.android", "com.myfitnesspal.android",
            "com.headspace.android", "com.calm.android", 
            "com.talkspace.talkspaceapp", "com.mysugr.android.companion",
            "com.practo.fabric", "com.teladoc.members",
            "com.google.android.apps.fitness", "com.fitbit.FitbitMobile",
        ).forEach { put(it, Category.HEALTH) }
        // Religion
        listOf(
            "com.sirma.mobile.bible.android", "com.muslimpro", "com.athan",
            "com.quran.labs.androidquran", "com.hallow.android", "com.drikpanchang.android",
            
        ).forEach { put(it, Category.RELIGION) }
        // Remote access (fraud checks look for these)
        listOf(
            "com.anydesk.anydeskandroid", "com.teamviewer.teamviewer.market.mobile",
            "com.teamviewer.quicksupport.market", "com.rsupport.mvagent",
            "com.splashtop.remote.pad.v2", "com.microsoft.rdc.androidx",
            "com.realvnc.viewer.android", "com.google.chromeremotedesktop",
            "com.airdroid.mirroring", "com.sand.airdroid",
        ).forEach { put(it, Category.REMOTE_ACCESS) }
        // Root & modding
        listOf(
            "com.topjohnwu.magisk", "eu.chainfire.supersu", "com.koushikdutta.superuser",
            "me.weishu.kernelsu", "de.robv.android.xposed.installer", "org.lsposed.manager",
            "com.chelpus.lackypatch", "com.android.vending.billing.InAppBillingService.COIN",
            "catch_.me_.if_.you_.can_", "com.saurik.substrate", "moe.shizuku.privileged.api",
        ).forEach { put(it, Category.ROOT_TOOLS) }
        // VPN
        listOf(
            "com.nordvpn.android", "com.expressvpn.vpn", "ch.protonvpn.android",
            "com.wireguard.android", "de.blinkt.openvpn", "net.openvpn.openvpn",
            "free.vpn.unblock.proxy.turbovpn", "com.cloudflare.onedotonedotonedotone",
            "org.torproject.android",
        ).forEach { put(it, Category.VPN) }
        // Social
        listOf(
            "com.whatsapp", "com.whatsapp.w4b", "com.facebook.katana", "com.facebook.orca", "com.instagram.android",
            "com.twitter.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
            "com.snapchat.android", "org.telegram.messenger", "org.thoughtcrime.securesms",
            "com.linkedin.android", "com.reddit.frontpage", "com.discord",
            "com.pinterest", "com.google.android.youtube",
        ).forEach { put(it, Category.SOCIAL) }
        // Shopping
        listOf(
            "com.amazon.mShop.android.shopping", "com.walmart.android", "com.target.ui",
            "com.einnovation.temu", "com.zzkko", "com.alibaba.aliexpresshd",
            "com.flipkart.android", "com.myntra.android", "com.ebay.mobile",
        ).forEach { put(it, Category.SHOPPING) }
    }

    private val KEYWORDS: List<Pair<Regex, Category>> = listOf(
        Regex("bank|banking|upi|wallet|\\.pay\\b|payments?|cashapp|remit|creditunion|fcu") to Category.FINANCE,
        Regex("crypto|bitcoin|btc|coin|binance|trade|trading|broker|stocks?|invest") to Category.CRYPTO,
        Regex("loan|lend|credit|cash\\.?advance|emi|paylater|kredit") to Category.LOANS,
        Regex("dating|tinder|bumble|hinge|grindr|matrimony|shaadi|match\\.|flirt|singles") to Category.DATING,
        Regex("period|pregnan|fertility|ovulat|health|medic|pharma|clinic|therapy|mental|diabet|fitness") to Category.HEALTH,
        Regex("bible|quran|islam|muslim|church|prayer|hindu|panchang|gita|torah|jewish") to Category.RELIGION,
        Regex("anydesk|teamviewer|remote|vnc|rustdesk|airdroid|screenshare") to Category.REMOTE_ACCESS,
        Regex("magisk|supersu|superuser|xposed|lsposed|root|lucky.?patch|frida|kernelsu") to Category.ROOT_TOOLS,
        Regex("vpn|proxy|tor\\b|wireguard") to Category.VPN,
        Regex("game|games|\\.play\\.|casino|slots|poker|rummy|ludo") to Category.GAMES,
    )

    fun categorize(pkg: String): Category {
        KNOWN[pkg]?.let { return it }
        val p = pkg.lowercase()
        for ((rx, cat) in KEYWORDS) if (rx.containsMatchIn(p)) return cat
        return Category.OTHER
    }

    fun breakdown(packages: List<String>): Map<Category, List<String>> =
        packages.groupBy { categorize(it) }
            .toSortedMap(compareBy { it.ordinal })
}
