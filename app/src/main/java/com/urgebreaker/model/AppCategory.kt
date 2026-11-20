package com.urgebreaker.model

import android.content.pm.ApplicationInfo
import android.os.Build

enum class AppCategory(val displayName: String) {
    ALL("All"),
    SOCIAL("Social"),
    ENTERTAINMENT("Entertainment"),
    GAMES("Games"),
    BROWSERS("Browsers"),
    SHOPPING("Shopping"),
    FINANCE("Finance"),
    OTHER("Other");

    companion object {
        fun classify(packageName: String, appName: String, appInfo: ApplicationInfo?): AppCategory {
            val pkg = packageName.lowercase()
            val name = appName.lowercase()

            // 1. Android official category metadata (Android 8.0+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
                when (appInfo.category) {
                    ApplicationInfo.CATEGORY_GAME -> return GAMES
                    ApplicationInfo.CATEGORY_VIDEO,
                    ApplicationInfo.CATEGORY_AUDIO -> return ENTERTAINMENT
                    ApplicationInfo.CATEGORY_SOCIAL -> return SOCIAL
                    ApplicationInfo.CATEGORY_NEWS,
                    ApplicationInfo.CATEGORY_IMAGE -> return SOCIAL
                }
            }

            // Flag check for games
            if (appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
                return GAMES
            }

            // 2. Browsers
            if (pkg.contains("browser") || name.contains("browser") ||
                pkg == "com.android.chrome" || pkg == "org.mozilla.firefox" ||
                pkg == "com.microsoft.emmx" || pkg == "com.opera.browser" ||
                pkg == "com.brave.browser" || pkg == "com.duckduckgo.mobile.android" ||
                pkg == "com.sec.android.app.sbrowser" || pkg == "com.vivo.browser"
            ) {
                return BROWSERS
            }

            // 3. Social Media
            if (pkg.contains("instagram") || pkg.contains("facebook") || pkg.contains("twitter") ||
                pkg.contains("snapchat") || pkg.contains("reddit") || pkg.contains("pinterest") ||
                pkg.contains("tiktok") || pkg.contains("zhiliaoapp.musically") || pkg.contains("ss.android.ugc.trill") ||
                pkg.contains("linkedin") || pkg.contains("threads") || pkg.contains("tumblr") ||
                pkg.contains("whatsapp") || pkg.contains("telegram") || pkg.contains("discord") ||
                name.contains("instagram") || name.contains("facebook") || name.contains("twitter") ||
                name.contains("snapchat") || name.contains("reddit") || name.contains("tiktok") ||
                pkg.contains("social") || name.contains("social")
            ) {
                return SOCIAL
            }

            // 4. Video & Entertainment
            if (pkg.contains("youtube") || pkg.contains("netflix") || pkg.contains("spotify") ||
                pkg.contains("twitch") || pkg.contains("primevideo") || pkg.contains("disney") ||
                pkg.contains("hotstar") || pkg.contains("hulu") || pkg.contains("vlc") ||
                name.contains("youtube") || name.contains("netflix") || name.contains("spotify") ||
                name.contains("prime video") || name.contains("twitch") ||
                pkg.contains("video") || pkg.contains("music") || pkg.contains("podcast") ||
                pkg.contains("cinema") || pkg.contains("stream")
            ) {
                return ENTERTAINMENT
            }

            // 5. Finance, UPI & Banking
            if (pkg.contains("paisa") || pkg.contains("bank") || pkg.contains("upi") ||
                pkg.contains("wallet") || pkg.contains("paytm") || pkg.contains("phonepe") ||
                pkg.contains("cred") || pkg.contains("money") || pkg.contains("finance") ||
                pkg.contains("yono") || pkg.contains("fampay") || pkg.contains("jupiter") ||
                name.contains("pay") || name.contains("bank") || name.contains("upi") ||
                name.contains("wallet") || name.contains("yono") || name.contains("cred")
            ) {
                return FINANCE
            }

            // 6. Shopping
            if (pkg.contains("amazon.mshop") || pkg.contains("ebay") || pkg.contains("flipkart") ||
                pkg.contains("walmart") || pkg.contains("aliexpress") || pkg.contains("shopee") ||
                pkg.contains("shein") || pkg.contains("temu") || pkg.contains("target") ||
                pkg.contains("myntra") || pkg.contains("meesho") || pkg.contains("etsy") ||
                pkg.contains("zomato") || pkg.contains("swiggy") ||
                pkg.contains("shopping") || pkg.contains("shop") || pkg.contains("store") ||
                name.contains("shopping") || name.contains("store")
            ) {
                return SHOPPING
            }

            // 6. Games
            if (pkg.contains("supercell") || pkg.contains("king.") || pkg.contains("ea.") ||
                pkg.contains("epicgames") || pkg.contains("roblox") || pkg.contains("mihoyo") ||
                pkg.contains("activision") || pkg.contains(".game") || pkg.contains("games.") ||
                name.contains("game")
            ) {
                return GAMES
            }

            return OTHER
        }
    }
}
