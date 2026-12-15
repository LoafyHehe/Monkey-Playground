package com.example.model

enum class WorldThemeType {
    EMPTY_ROOM,
    INDUSTRIAL_LAB,
    UNDERGROUND_BUNKER,
    WAREHOUSE,
    CITY,
    FOREST,
    TEST_CHAMBER
}

data class WorldEntry(
    val id: String,
    val name: String,
    val theme: WorldThemeType,
    val bgColor: Long,
    val gridColor: Long,
    val floorColor: Long,
    val wallColor: Long,
    val accentColor: Long,
    val gravityMultiplier: Float = 1f,
    val isCustom: Boolean = false,
    val lastPlayedEpochMs: Long = 0L
)

object DefaultWorlds {
    val presets: List<WorldEntry> = listOf(
        WorldEntry(
            id = "empty_room",
            name = "EMPTY ROOM",
            theme = WorldThemeType.EMPTY_ROOM,
            bgColor = 0xFF7D8083,
            gridColor = 0xFF6B6E71,
            floorColor = 0xFF474A4E,
            wallColor = 0xFF393C40,
            accentColor = 0xFFD96514
        ),
        WorldEntry(
            id = "industrial_lab",
            name = "INDUSTRIAL LABORATORY",
            theme = WorldThemeType.INDUSTRIAL_LAB,
            bgColor = 0xFF677075,
            gridColor = 0xFF565E63,
            floorColor = 0xFF353B40,
            wallColor = 0xFF282D31,
            accentColor = 0xFFE5B822
        ),
        WorldEntry(
            id = "underground_bunker",
            name = "UNDERGROUND BUNKER",
            theme = WorldThemeType.UNDERGROUND_BUNKER,
            bgColor = 0xFF4D514D,
            gridColor = 0xFF3F433F,
            floorColor = 0xFF2C2F2C,
            wallColor = 0xFF202220,
            accentColor = 0xFF7ED321
        ),
        WorldEntry(
            id = "warehouse",
            name = "WAREHOUSE",
            theme = WorldThemeType.WAREHOUSE,
            bgColor = 0xFF6E6B65,
            gridColor = 0xFF5C5953,
            floorColor = 0xFF3E3B36,
            wallColor = 0xFF2B2825,
            accentColor = 0xFFD96514
        ),
        WorldEntry(
            id = "city",
            name = "CITY",
            theme = WorldThemeType.CITY,
            bgColor = 0xFF5E6D7E,
            gridColor = 0xFF4F5D6D,
            floorColor = 0xFF34393E,
            wallColor = 0xFF24282C,
            accentColor = 0xFFE5B822
        ),
        WorldEntry(
            id = "forest",
            name = "FOREST",
            theme = WorldThemeType.FOREST,
            bgColor = 0xFF566B5A,
            gridColor = 0xFF485C4C,
            floorColor = 0xFF3C3328,
            wallColor = 0xFF283529,
            accentColor = 0xFF7ED321
        ),
        WorldEntry(
            id = "test_chamber",
            name = "TEST CHAMBER",
            theme = WorldThemeType.TEST_CHAMBER,
            bgColor = 0xFF838689,
            gridColor = 0xFF707377,
            floorColor = 0xFF4A4D52,
            wallColor = 0xFF313438,
            accentColor = 0xFFD96514
        )
    )
}
