package app.momslauncher.domain

enum class GreetingPeriod { Morning, Afternoon, Evening }

/** Before 12:00 morning, before 17:00 afternoon, otherwise evening (PRD 6.1). [hour] is 0..23. */
fun greetingPeriod(hour: Int): GreetingPeriod =
    when {
        hour < 12 -> GreetingPeriod.Morning
        hour < 17 -> GreetingPeriod.Afternoon
        else -> GreetingPeriod.Evening
    }
