package com.mochi.emulator.features.library.ui

enum class SortOption(val displayName: String) {
    ALPHA("A-Z"),
    RECENT("Recently Played"),
    PLAYTIME("Most Played"),
    DATE_ADDED("Date Added");

    companion object {
        fun getDisplayName(option: SortOption): String = option.displayName
    }
}

enum class ViewMode {
    GRID,
    LIST,
}