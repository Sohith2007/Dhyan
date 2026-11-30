package app.dhyan.core

enum class FocusSound {
    OFF,
    BROWN,
    RAIN,
    DRONE;

    val label: String
        get() = when (this) {
            OFF -> "Off"
            BROWN -> "Brown noise"
            RAIN -> "Rain"
            DRONE -> "Deep drone"
        }
}
