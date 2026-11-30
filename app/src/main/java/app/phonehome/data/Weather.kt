package app.phonehome.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import android.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** Weather source decided on 16 Nov 2026: Open-Meteo, free, no account and no key. */
@Serializable
data class Weather(
    val tempC: Int,
    val condition: String,
    val minC: Int,
    val maxC: Int,
    val city: String,
    val kind: Sky = Sky.Cloudy,
    val isDay: Boolean = true,
    /** When it was fetched, epoch millis. */
    val at: Long = 0,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
)

enum class Sky { Clear, PartlyCloudy, Cloudy, Fog, Rain, Snow, Storm }

data class Place(val name: String, val lat: Double, val lon: Double)

object OpenMeteo {
    /**
     * Temperatures in Fahrenheit where the phone's region uses them (the US and a few
     * others), Celsius everywhere else. Follows the phone's region setting (29 Nov 2026).
     */
    fun fahrenheit(): Boolean = runCatching {
        android.icu.util.LocaleData.getMeasurementSystem(android.icu.util.ULocale.getDefault()) == android.icu.util.LocaleData.MeasurementSystem.US
    }.getOrDefault(false)

    fun shown(c: Int, f: Boolean): Int = if (f) (c * 9.0 / 5 + 32).roundToInt() else c

    fun url(p: Place) =
        "https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}" +
            "&current=temperature_2m,weather_code,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"

    /** WMO weather interpretation codes, as documented by Open-Meteo. */
    fun describe(code: Int): Pair<Sky, String> = when (code) {
        0 -> Sky.Clear to "Clear"
        1 -> Sky.Clear to "Mostly clear"
        2 -> Sky.PartlyCloudy to "Partly cloudy"
        3 -> Sky.Cloudy to "Overcast"
        45, 48 -> Sky.Fog to "Fog"
        51, 53, 55, 56, 57 -> Sky.Rain to "Drizzle"
        61, 63, 66, 80, 81 -> Sky.Rain to "Rain"
        65, 67, 82 -> Sky.Rain to "Heavy rain"
        71, 73, 75, 77, 85, 86 -> Sky.Snow to "Snow"
        95, 96, 99 -> Sky.Storm to "Thunderstorm"
        else -> Sky.Cloudy to "Cloudy"
    }

    fun parse(text: String, place: Place, now: Long): Weather {
        val root = Seed.json.parseToJsonElement(text).jsonObject
        val current = root["current"] as JsonObject
        val daily = root["daily"] as JsonObject
        val (sky, label) = describe(current["weather_code"]!!.jsonPrimitive.int)
        return Weather(
            tempC = current["temperature_2m"]!!.jsonPrimitive.double.roundToInt(),
            condition = label,
            minC = daily["temperature_2m_min"]!!.jsonArray[0].jsonPrimitive.double.roundToInt(),
            maxC = daily["temperature_2m_max"]!!.jsonArray[0].jsonPrimitive.double.roundToInt(),
            city = place.name,
            kind = sky,
            isDay = current["is_day"]?.jsonPrimitive?.int != 0,
            at = now,
            lat = place.lat,
            lon = place.lon,
        )
    }
}

/**
 * Keeps the last good reading on disk so the home screen opens instantly and offline.
 * Fetches again when the reading is older than 30 minutes or the phone has moved more than
 * about 5 km. A failed fetch keeps the old value.
 */
class WeatherRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val locator = Locator(context)
    private var lastLocate = 0L
    private val _weather = MutableStateFlow(
        prefs.getString("last", null)?.let { runCatching { Seed.json.decodeFromString(Weather.serializer(), it) }.getOrNull() }
    )
    val weather: StateFlow<Weather?> = _weather.asStateFlow()

    fun hasLocationPermission() = locator.hasPermission()

    fun refreshIfStale(maxAgeMs: Long = 30 * 60_000L, force: Boolean = false) {
        io.launch {
            lock.withLock {
                val last = _weather.value
                val nowMs = System.currentTimeMillis()
                // Asking for a location fix costs battery: at most every 10 minutes unless he taps.
                val recent = last != null && nowMs - last.at < maxAgeMs && nowMs - lastLocate < 10 * 60_000L
                if (recent && !force) return@withLock
                lastLocate = nowMs
                // No location allowed and nothing fetched before: no weather yet, rather than
                // the weather of a city that may not be theirs.
                val place = locator.place(last, fresh = force) ?: return@withLock
                val fresh = last != null && System.currentTimeMillis() - last.at < maxAgeMs &&
                    distanceKm(last.lat, last.lon, place.lat, place.lon) < 5.0
                if (fresh && !force) return@withLock
                runCatching {
                    val conn = URL(OpenMeteo.url(place)).openConnection() as HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000
                    try {
                        val text = conn.inputStream.bufferedReader().use { it.readText() }
                        OpenMeteo.parse(text, place, System.currentTimeMillis())
                    } finally {
                        conn.disconnect()
                    }
                }.onFailure { Log.w("Weather", "fetch failed", it) }.onSuccess { w ->
                    _weather.value = w
                    prefs.edit().putString("last", Seed.json.encodeToString(Weather.serializer(), w)).apply()
                }
            }
        }
    }
}

fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = Math.sin(dLat / 2).let { it * it } +
        Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2).let { it * it }
    return 2 * r * Math.asin(Math.sqrt(a))
}

/**
 * The phone's approximate location (decided 16 Nov 2026), through the platform
 * LocationManager so no Google Play services library is needed. Falls back to the last
 * place the weather was for; with neither, there is no weather until location is allowed
 * (it used to fall back to Porto Alegre, his city).
 */
class Locator(private val context: Context) {
    private val lm = context.getSystemService(LocationManager::class.java)

    fun hasPermission() =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun place(last: Weather?, fresh: Boolean = false): Place? {
        val fallback = if (last != null && (last.lat != 0.0 || last.lon != 0.0)) Place(last.city, last.lat, last.lon) else null
        if (!hasPermission()) return fallback
        // A fix from the last 15 minutes is good enough for weather and costs nothing.
        val loc = runCatching {
            // A tap on the weather asks for a fresh fix instead.
            lastKnown()?.takeIf { !fresh && android.os.SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 15 * 60 * 1_000_000_000L }
                ?: current() ?: lastKnown()
        }.getOrNull() ?: return fallback
        // Reuse the old name when we have not really moved, so the geocoder is not called every time.
        if (last != null && distanceKm(last.lat, last.lon, loc.latitude, loc.longitude) < 5.0 && last.city.isNotBlank()) {
            return Place(last.city, loc.latitude, loc.longitude)
        }
        return Place(cityName(loc.latitude, loc.longitude) ?: "Current location", loc.latitude, loc.longitude)
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(): Location? =
        lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }

    /** Asks each enabled provider in turn (fused, network, GPS) for a fresh fix. */
    @SuppressLint("MissingPermission")
    private suspend fun current(): Location? {
        if (Build.VERSION.SDK_INT < 30) return null
        val order = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        for (provider in order) {
            val loc = withTimeoutOrNull(6_000) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val cancel = CancellationSignal()
                    cont.invokeOnCancellation { cancel.cancel() }
                    lm.getCurrentLocation(provider, cancel, context.mainExecutor) { cont.resume(it) }
                }
            }
            if (loc != null) return loc
        }
        return null
    }

    private suspend fun cityName(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address = if (Build.VERSION.SDK_INT >= 33) {
            withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) { cont.resume(addresses.firstOrNull()) }
                        override fun onError(errorMessage: String?) { cont.resume(null) }
                    })
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
        }
        return address?.locality ?: address?.subAdminArea ?: address?.adminArea
    }
}
