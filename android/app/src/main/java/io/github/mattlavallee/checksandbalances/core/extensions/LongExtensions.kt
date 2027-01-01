package io.github.mattlavallee.checksandbalances.core.extensions

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun Long.toMmmDd(): String {
    val formatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    return Instant.ofEpochMilli(this)
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}