package com.wbcw.launcher.model

/** Categoria per la Libreria app: usa il dato di Android e, se assente, il nome del pacchetto. */
object Categories {
    private val system = mapOf(
        0 to "Giochi", 1 to "Musica e audio", 2 to "Video", 3 to "Foto", 4 to "Social",
        5 to "Notizie", 6 to "Mappe e viaggi", 7 to "Produttività", 8 to "Utilità",
    )
    private val hints = listOf(
        "Social" to listOf("whatsapp", "telegram", "instagram", "facebook", "tiktok", "musically", "twitter", "discord", "snapchat", "messag", "signal", "linkedin", "reddit", "dialer", "contacts", "mms"),
        "Giochi" to listOf("game", "supercell", "mojang", "roblox"),
        "Musica e audio" to listOf("music", "spotify", "audio", "podcast", "radio", "soundcloud", "deezer"),
        "Video" to listOf("youtube", "netflix", "video", "twitch", "disney", "primevideo"),
        "Foto" to listOf("camera", "photo", "gallery", "snapseed"),
        "Mappe e viaggi" to listOf("maps", "waze", "uber", "booking", "airbnb", "trainline"),
        "Acquisti e finanza" to listOf("bank", "paypal", "wallet", "amazon", "ebay", "shop", "poste", "revolut", "vending"),
        "Produttività" to listOf("docs", "office", "calendar", "mail", "gm", "drive", "note", "keep", "slack", "zoom", "teams"),
        "Utilità" to listOf("settings", "clock", "deskclock", "calculator", "files", "documentsui", "browser", "chrome", "weather", "recorder"),
    )

    fun of(pkg: String, category: Int): String {
        system[category]?.let { return it }
        val parts = pkg.lowercase().split('.')
        return hints.firstOrNull { (_, words) ->
            words.any { w -> parts.any { if (w.length < 3) it == w else it.contains(w) } }
        }?.first ?: "Altro"
    }
}
