package com.mochi.emulator

import org.junit.Test

class CoverIndexTest {
    @Test fun preservesCatalogueEscapesAndRegion() {
        val fr = "Pokemon%20-%20Version%20Noire%20%28France%29%20%28NDSi%20Enhanced%29"
        val eu = "Pokemon%20Version%20Noire%20%28Europe%29"
        val index = CoverIndex(listOf(eu, fr))
        check(index.best("5588 - Pokémon Version Noire [FR]") == fr)
        check(index.best("Pokemon - Version Noire (Europe)") == eu)
        check(index.best("Pokémon Version Noire 2") == null)
    }
}
