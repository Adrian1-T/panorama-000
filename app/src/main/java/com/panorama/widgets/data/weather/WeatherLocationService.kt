package com.panorama.widgets.data.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

sealed interface WeatherFetchResult {
    data class Success(
        val weatherEmoji: String,
        val temperature: String,
        val weatherDesc: String,
        val locationName: String,
        val fetchedAtMs: Long
    ) : WeatherFetchResult

    data object PermissionDenied : WeatherFetchResult
    data object LocationDisabledOrUnavailable : WeatherFetchResult
    data class NetworkError(val detail: String) : WeatherFetchResult
}

object WeatherLocationService {

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    suspend fun fetchCurrentWeather(context: Context): WeatherFetchResult {
        if (!hasLocationPermission(context)) {
            return WeatherFetchResult.PermissionDenied
        }

        val location = resolveApproximateLocation(context)
            ?: return WeatherFetchResult.LocationDisabledOrUnavailable

        val city = resolveCityName(context, location.latitude, location.longitude)
        return fetchOpenMeteo(location.latitude, location.longitude, city)
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveApproximateLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }

        val allLastKnown = candidateProviders.mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }
        val maxFreshAgeMs = 4 * 60 * 60 * 1000L
        val now = System.currentTimeMillis()
        val freshLastKnown = allLastKnown
            .filter { now - it.time <= maxFreshAgeMs }
            .maxByOrNull { it.time }
        if (freshLastKnown != null) {
            return freshLastKnown
        }

        val activeProviders = candidateProviders.filter { provider ->
            provider != LocationManager.PASSIVE_PROVIDER &&
                runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
        }

        for (provider in activeProviders) {
            val current = withTimeoutOrNull(7_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    try {
                        LocationManagerCompat.getCurrentLocation(
                            lm,
                            provider,
                            signal,
                            ContextCompat.getMainExecutor(context)
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            if (current != null) return current
        }

        return allLastKnown.maxByOrNull { it.time }
    }

    private suspend fun resolveCityName(context: Context, lat: Double, lon: Double): String {
        if (!Geocoder.isPresent()) return ""
        val geocoder = Geocoder(context, Locale("es", "MX"))

        val addresses: List<Address>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3_000L) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(lat, lon, 1) }.getOrNull()
            }
        }

        val first = addresses?.firstOrNull() ?: return ""
        return first.locality
            ?.takeIf { it.isNotBlank() }
            ?: first.subAdminArea?.takeIf { it.isNotBlank() }
            ?: first.adminArea?.takeIf { it.isNotBlank() }
            ?: ""
    }

    private suspend fun fetchOpenMeteo(
        lat: Double,
        lon: Double,
        cityName: String
    ): WeatherFetchResult = withContext(Dispatchers.IO) {
        val urlStr =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "PANorama-Android/1.0")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext WeatherFetchResult.NetworkError("HTTP $code")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val tempC = current.getDouble("temperature_2m").roundToInt()
            val wmoCode = current.optInt("weather_code", 0)
            val isDay = current.optInt("is_day", 1) == 1

            val daily = json.optJSONObject("daily")
            val maxC = daily?.optJSONArray("temperature_2m_max")
                ?.takeIf { it.length() > 0 && !it.isNull(0) }
                ?.optDouble(0)
                ?.roundToInt()

            val (emoji, label) = mapWmoWeather(wmoCode, isDay)
            val desc = if (maxC != null) "$label · Máx ${maxC}°" else label

            WeatherFetchResult.Success(
                weatherEmoji = emoji,
                temperature = "${tempC}°C",
                weatherDesc = desc,
                locationName = cityName,
                fetchedAtMs = System.currentTimeMillis()
            )
        } catch (t: Throwable) {
            WeatherFetchResult.NetworkError(t.localizedMessage ?: "Error de conexión")
        } finally {
            connection?.disconnect()
        }
    }

    private fun mapWmoWeather(code: Int, isDay: Boolean): Pair<String, String> = when (code) {
        0 -> (if (isDay) "☀️" else "🌙") to "Despejado"
        1 -> (if (isDay) "🌤️" else "🌙") to "Mayormente despejado"
        2 -> (if (isDay) "⛅" else "☁️") to "Parc. nublado"
        3 -> "☁️" to "Nublado"
        45, 48 -> "🌫️" to "Neblina"
        51, 53, 55, 56, 57 -> "🌦️" to "Llovizna"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️" to "Lluvia"
        71, 73, 75, 77, 85, 86 -> "❄️" to "Nieve"
        95, 96, 99 -> "⛈️" to "Tormenta"
        else -> (if (isDay) "🌤️" else "🌙") to "Clima actual"
    }
}
