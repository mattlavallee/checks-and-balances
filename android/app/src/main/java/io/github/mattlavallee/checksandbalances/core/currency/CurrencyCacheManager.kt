package io.github.mattlavallee.checksandbalances.core.currency

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

class CurrencyCacheManager {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun writeToCache(context: Context, currencyCode: String, content: CurrencyData) {
            val cacheFile = File(context.cacheDir, "currency_$currencyCode.json")
            FileOutputStream(cacheFile).use { fos ->
                val jsonString = json.encodeToString(CurrencyData.serializer(), content)
                fos.write(jsonString.toByteArray())
            }
        }

        fun getCachedData(context: Context, currencyCode: String): CurrencyData? {
            val cacheFile = File(context.cacheDir, "currency_$currencyCode.json")
            if (cacheFile.exists()) {
                try {
                    val content = cacheFile.readText()
                    val data = json.decodeFromString(CurrencyData.serializer(), content)
                    if (data.expirationDate > (System.currentTimeMillis() / 1000)) {
                        return data
                    } else {
                        cacheFile.delete()
                    }
                } catch (_: Exception) {
                    // In case of parsing errors, we can't use the cache.
                    cacheFile.delete()
                }
            }
            return null
        }
    }
}
