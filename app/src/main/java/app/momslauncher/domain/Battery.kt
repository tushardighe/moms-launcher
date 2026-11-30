package app.momslauncher.domain

/** What her screen says about the battery. */
enum class BatteryAdvice {
    /** Enough charge and not plugged in: just the percentage. */
    Normal,

    /** Plugged in and still filling. */
    Charging,

    /** Plugged in and full: the charger can come out. */
    Full,

    /** Getting low: charge soon. */
    Low,

    /** Nearly empty: charge now. */
    VeryLow,
}

/** [percent] is 0 to 100; [plugged] is true on any charger; [full] is the system's "battery full". */
data class BatteryStatus(val percent: Int, val plugged: Boolean, val full: Boolean) {
    val advice: BatteryAdvice
        get() = when {
            plugged && (full || percent >= 100) -> BatteryAdvice.Full
            plugged -> BatteryAdvice.Charging
            percent <= VERY_LOW_PERCENT -> BatteryAdvice.VeryLow
            percent <= LOW_PERCENT -> BatteryAdvice.Low
            else -> BatteryAdvice.Normal
        }

    companion object {
        const val LOW_PERCENT = 30
        const val VERY_LOW_PERCENT = 15

        /** From the raw values of the system battery broadcast; null if they make no sense. */
        fun of(level: Int, scale: Int, plugged: Boolean, full: Boolean): BatteryStatus? {
            if (level < 0 || scale <= 0) return null
            return BatteryStatus((level * 100 / scale).coerceIn(0, 100), plugged, full)
        }
    }
}
