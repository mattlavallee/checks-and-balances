package io.github.mattlavallee.checksandbalances.ui.currency

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.github.mattlavallee.checksandbalances.BuildConfig
import io.github.mattlavallee.checksandbalances.core.currency.CurrencyCacheManager
import io.github.mattlavallee.checksandbalances.core.currency.CurrencyData
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.Currency
import java.util.Locale

class CurrencyViewModel(application: Application) : AndroidViewModel(application) {
    enum class CurrencyTarget {
        STARTING,
        TARGET
    }

    private val _startingCurrency = MutableLiveData<String>()
    val startingCurrency: LiveData<String> = _startingCurrency

    private val _targetCurrency = MutableLiveData<String>()
    val targetCurrency: LiveData<String> = _targetCurrency

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _exchangeRates = MutableLiveData<CurrencyData>()
    val exchangeRates: LiveData<CurrencyData> = _exchangeRates

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
            })
        }
    }

    init {
        _targetCurrency.value = Currency.getInstance(Locale.getDefault()).currencyCode
    }

    fun setCurrencyCode(currencyCode: String, target: CurrencyTarget) {
        when (target) {
            CurrencyTarget.STARTING -> _startingCurrency.value = currencyCode
            CurrencyTarget.TARGET -> _targetCurrency.value = currencyCode
        }
    }

    fun fetchExchangeRates() {
        val currency = targetCurrency.value ?: return
        if (BuildConfig.EXCHANGERATE_API_KEY.isEmpty()) {
            _error.value = "API Key is missing. Please add it to your local.properties."
            return
        }

        val cachedData = CurrencyCacheManager.getCachedData(getApplication(), currency)
        if (cachedData != null) {
            _exchangeRates.value = cachedData
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val url = "https://v6.exchangerate-api.com/v6/${BuildConfig.EXCHANGERATE_API_KEY}/latest/$currency"
                val response: JsonObject = client.get(url).body()

                val nextUpdate = response["time_next_update_unix"]?.jsonPrimitive?.longOrNull
                val ratesObject = response["conversion_rates"] as? JsonObject

                if (nextUpdate != null && ratesObject != null) {
                    val ratesMap = ratesObject.entries.associate { (key, value) ->
                        key to value.jsonPrimitive.double
                    }
                    val currencyData = CurrencyData(nextUpdate, ratesMap)
                    _exchangeRates.value = currencyData
                    CurrencyCacheManager.writeToCache(getApplication(), currency, currencyData)
                } else {
                    _error.value = "Could not parse exchange rate response."
                }
            } catch (e: Exception) {
                _error.value = "Error fetching exchange rates: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun getExchangeRate(fromCode: String): Double? {
        return _exchangeRates.value?.currencies?.get(fromCode)
    }

    override fun onCleared() {
        super.onCleared()
        client.close()
    }
}
