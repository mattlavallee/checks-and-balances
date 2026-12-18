package io.github.mattlavallee.checksandbalances.core.currency

import kotlinx.serialization.Serializable

@Serializable
data class CurrencyData(
    var expirationDate: Long = 0,
    var currencies: Map<String, Double> = emptyMap()
)
