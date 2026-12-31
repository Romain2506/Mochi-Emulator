package com.mochi.emulator

import org.junit.Test

class MochiCatalogueTest {
    @Test fun missingCovers() {
        val fr = "Pokemon%20-%20Version%20Emeraude%20%28France%29"
        val us = "Pokemon%20-%20Red%20Version%20%28USA%2C%20Europe%29"
        val index = CoverIndex(listOf(fr, us))
        check(index.best("Pokémon Émeraude (France)") == fr)
        check(index.best("Pokemon Red") == us)
        check(index.best("Poképsilon") == null)
    }

    @Test fun wiimmfiCountsUseOnlineColumn() {
        val table = "<tr><th>ID</th><th>Profiles</th><th>Online</th></tr>" +
            "<tr><td>AMCJ</td><td>40</td><td>0</td></tr>" +
            "<tr><td>IRAJ</td><td>300</td><td><b>25</b></td></tr>"
        check(onlineCount(table, "IRBF") == 25)
        check(onlineCount(table, "AMCE") == 0)
        check(onlineCount(table, "IPGF") == null)
        check(onlineCount("<html>challenge</html>", "IRBF") == null)
        check(onlineCount(table.replace("Online", "Logins"), "IRBF") == null)
    }
}
