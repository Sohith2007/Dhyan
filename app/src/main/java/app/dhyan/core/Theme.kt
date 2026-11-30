package app.dhyan.core

/**
 * Colour palettes are kept as plain ARGB ints so the engine (overlay windows)
 * and the Compose UI can share exactly the same values without depending on
 * each other.
 */
enum class ThemeChoice {
    MIDNIGHT,
    FOREST,
    EMBER,
    OCEAN;

    val label: String
        get() = when (this) {
            MIDNIGHT -> "Midnight"
            FOREST -> "Forest"
            EMBER -> "Ember"
            OCEAN -> "Ocean"
        }
}

data class Palette(
    val bg: Int,
    val surface1: Int,
    val surface2: Int,
    val outline: Int,
    val accent: Int,
    val accentSoft: Int,
    val good: Int,
    val warn: Int,
    val bad: Int,
    val muted: Int,
    val onAccent: Int,
)

fun paletteFor(choice: ThemeChoice): Palette = when (choice) {
    ThemeChoice.MIDNIGHT -> Palette(
        bg = 0xFF0B0D10.toInt(),
        surface1 = 0xFF15181E.toInt(),
        surface2 = 0xFF1D2129.toInt(),
        outline = 0xFF2A2F3A.toInt(),
        accent = 0xFF7C5CFF.toInt(),
        accentSoft = 0xFFD8CEFF.toInt(),
        good = 0xFF4ADE80.toInt(),
        warn = 0xFFFFB020.toInt(),
        bad = 0xFFFF6B6B.toInt(),
        muted = 0xFFA7AEBB.toInt(),
        onAccent = 0xFFFFFFFF.toInt(),
    )

    ThemeChoice.FOREST -> Palette(
        bg = 0xFF07110C.toInt(),
        surface1 = 0xFF0F1D15.toInt(),
        surface2 = 0xFF16291D.toInt(),
        outline = 0xFF23402E.toInt(),
        accent = 0xFF3DDC97.toInt(),
        accentSoft = 0xFFB8F5D6.toInt(),
        good = 0xFF7CE38B.toInt(),
        warn = 0xFFE8B84B.toInt(),
        bad = 0xFFFF7A7A.toInt(),
        muted = 0xFF9DB5A8.toInt(),
        onAccent = 0xFF04170D.toInt(),
    )

    ThemeChoice.EMBER -> Palette(
        bg = 0xFF120B08.toInt(),
        surface1 = 0xFF1F1510.toInt(),
        surface2 = 0xFF2A1C15.toInt(),
        outline = 0xFF3D2A20.toInt(),
        accent = 0xFFFF8A3D.toInt(),
        accentSoft = 0xFFFFD4B0.toInt(),
        good = 0xFF7BD88F.toInt(),
        warn = 0xFFFFC24B.toInt(),
        bad = 0xFFFF6B6B.toInt(),
        muted = 0xFFC0A99C.toInt(),
        onAccent = 0xFF1A0B04.toInt(),
    )

    ThemeChoice.OCEAN -> Palette(
        bg = 0xFF061016.toInt(),
        surface1 = 0xFF0D1C25.toInt(),
        surface2 = 0xFF142833.toInt(),
        outline = 0xFF1F3B4A.toInt(),
        accent = 0xFF38BDF8.toInt(),
        accentSoft = 0xFFBAE6FD.toInt(),
        good = 0xFF5EEAD4.toInt(),
        warn = 0xFFFBBF24.toInt(),
        bad = 0xFFFB7185.toInt(),
        muted = 0xFF9FB6C3.toInt(),
        onAccent = 0xFF04141D.toInt(),
    )
}
