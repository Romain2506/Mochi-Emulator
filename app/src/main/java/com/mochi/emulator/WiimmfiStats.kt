package com.mochi.emulator

internal fun serverGroup(id: String): String = when (val prefix = id.take(3)) {
    "IRB" -> "IRA"
    "APA", "CPU", "IPK", "IPG" -> "ADA"
    else -> prefix
}

// Refuse ambiguous layouts, missing cells and challenge pages instead of displaying a false zero.
internal fun onlineCount(html: String, id: String): Int? {
    if (!id.matches(Regex("[A-Z0-9]{4}"))) return null
    val tags = Regex("<[^>]+>")
    val rows = Regex("(?is)<tr\\b[^>]*>(.*?)</tr>")
    val cells = Regex("(?is)<t[dh]\\b[^>]*>(.*?)</t[dh]>")
    var game = -1
    var online = -1
    for (row in rows.findAll(html)) {
        val fields = cells.findAll(row.groupValues[1]).map {
            it.groupValues[1].replace(tags,"").replace("&nbsp;"," ").trim()
        }.toList()
        if ("Online" in fields && "ID" in fields) {
            game = fields.indexOf("ID")
            online = fields.indexOf("Online")
        } else if (game >= 0 && fields.getOrNull(game)?.let { serverGroup(it) } == serverGroup(id)) {
            return fields.getOrNull(online)?.toIntOrNull()?.takeIf { it >= 0 }
        }
    }
    return null
}
