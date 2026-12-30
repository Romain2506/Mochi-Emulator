package com.mochi.emulator

import org.junit.Test

class BatteryTest {
    @Test fun rejectTruncatedOrIncompatibleSaves() {
        check(validBattery("nds", 524288, null))
        check(!validBattery("nds", 524287, null))
        check(!validBattery("nds", 524288, 262144))
        check(validBattery("gba", 131072, null))
        check(!validBattery("gba", 3, null))
        check(!validBattery("gb", 8192, null))
        check(validBattery("gbc", 8192, 8192))
        check(!validBattery("gbc", 0, 0))
    }
}
