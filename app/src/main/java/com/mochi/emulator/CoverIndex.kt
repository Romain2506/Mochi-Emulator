package com.mochi.emulator

import java.text.Normalizer

internal class CoverIndex(paths: List<String>) {
    private val editions = Regex("""\([^)]*\)|\[[^]]*]""")
    private val prefix = Regex("""^\s*\d{3,5}\s*[-_.]\s*""")
    private val extra = Regex("[^a-z0-9]")
    private fun key(title: String) = Normalizer.normalize(title.removePrefix("\uFEFF")
        .replace(prefix, "").replace(editions, ""), Normalizer.Form.NFD)
        .lowercase().replace(extra, "")

    private val aliases = mapOf(
        "pokemonemeraude" to "pokemonversionemeraude",
        "pokemonemerald" to "pokemonemeraldversion",
        "pokemonred" to "pokemonredversion",
        "pokemonrouge" to "pokemonversionrouge",
        "pokemonnoir" to "pokemonversionnoire",
        "pokemonnoire" to "pokemonversionnoire",
        "pokemonblanche" to "pokemonversionblanche"
    )

    private val files = paths.associateBy {
        java.net.URLDecoder.decode(it.replace("+", "%2B"), "UTF-8")
    }
    private val matches = files.keys.groupBy { key(it) }

    fun best(title: String): String? {
        val wanted = key(title)
        if (wanted.isEmpty()) return null
        val options = matches[wanted] ?: matches[aliases[wanted]] ?: return null
        val regions = listOf("France", "Europe", "USA", "World", "Japan")
        val region = regions.firstOrNull { title.contains("($it)", true) }
        val best = options.minByOrNull { name ->
            when {
                name.equals(title, true) -> -2
                region != null && name.contains("($region)", true) -> -1
                else -> regions.indexOfFirst { name.contains("($it)", true) }.let { if (it < 0) 10 else it }
            }
        }
        return files[best]
    }
}
