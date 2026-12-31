package com.mochi.emulator

import org.junit.Test

class DsProfileTest {
    @Test fun clampsTextAndAccountsForLeapDay() {
        check(dsText("a\u0000bc", 10) == "abc")
        check(dsText("123456789🚀", 10) == "123456789")
        check(dsText("x".repeat(32), 26).length == 26)
        check(dsDays(2) == 29 && dsDays(4) == 30 && dsDays(12) == 31)
    }
}
