package com.example.guardian

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale

private const val TAG = "GuardianLocation"

/**
 * Pure evaluator for GPS signal quality so tests and production code share identical logic.
 */
object GuardianLocationEvaluator {
    fun evaluate(
        hasPermission: Boolean,
        isLocationProviderEnabled: Boolean,
        latitude: Double?,
        longitude: Double?,
        accuracyMeters: Float?,
        timestampMillis: Long = System.currentTimeMillis(),
        provider: String = "fused"
    ): LocationSnapshot {
        if (!hasPermission) {
            return LocationSnapshot(
                signalQuality = GpsSignalQuality.PERMISSION_DENIED,
                warningMessage = "Location permission is denied. Enable location access to see your GPS position or share it with trusted contacts."
            )
        }
        if (!isLocationProviderEnabled) {
            return LocationSnapshot(
                signalQuality = GpsSignalQuality.UNAVAILABLE,
                warningMessage = "Device GPS / Location Services are turned off. Turn on Location in Android settings."
            )
        }
        if (latitude == null || longitude == null || accuracyMeters == null ||
            latitude.isNaN() || longitude.isNaN() || accuracyMeters < 0f
        ) {
            return LocationSnapshot(
                signalQuality = GpsSignalQuality.UNAVAILABLE,
                warningMessage = "Unable to acquire a GPS fix right now. Move outdoors or near a window and tap Refresh GPS."
            )
        }
        val inaccurate = accuracyMeters > LocationSnapshot.INACCURATE_GPS_THRESHOLD_METERS
        return LocationSnapshot(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            timestampMillis = timestampMillis,
            provider = provider,
            signalQuality = if (inaccurate) GpsSignalQuality.LOW_ACCURACY else GpsSignalQuality.GOOD,
            warningMessage = if (inaccurate) {
                "Low GPS accuracy (±${accuracyMeters.toInt()} m). Verify your landmark visually before sharing or navigating."
            } else {
                null
            }
        )
    }
}

class GuardianLocationHelper(private val context: Context) {

    private val fusedClient by lazy {
        LocationServices.getFusedLocationProviderClient(context.applicationContext)
    }

    fun hasForegroundLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    /**
     * Fetches current foreground location strictly upon user initiation.
     * Never tracks in the background.
     */
    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): LocationSnapshot {
        if (!hasForegroundLocationPermission()) {
            return GuardianLocationEvaluator.evaluate(
                hasPermission = false,
                isLocationProviderEnabled = isLocationEnabled(),
                latitude = null,
                longitude = null,
                accuracyMeters = null
            )
        }
        val enabled = isLocationEnabled()
        if (!enabled) {
            return GuardianLocationEvaluator.evaluate(
                hasPermission = true,
                isLocationProviderEnabled = false,
                latitude = null,
                longitude = null,
                accuracyMeters = null
            )
        }
        return try {
            val cancellation = CancellationTokenSource()
            val location = runCatching {
                fusedClient.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    cancellation.token
                ).await()
            }.getOrNull() ?: runCatching { fusedClient.lastLocation.await() }.getOrNull()

            GuardianLocationEvaluator.evaluate(
                hasPermission = true,
                isLocationProviderEnabled = true,
                latitude = location?.latitude,
                longitude = location?.longitude,
                accuracyMeters = location?.accuracy,
                timestampMillis = location?.time ?: System.currentTimeMillis(),
                provider = location?.provider ?: "fused"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to acquire location", e)
            LocationSnapshot(
                signalQuality = GpsSignalQuality.UNAVAILABLE,
                warningMessage = "GPS lookup failed (${e.localizedMessage ?: "unavailable"}). Offline Safety Kit remains accessible."
            )
        }
    }
}

class GuardianConnectivityMonitor(private val context: Context) {

    fun isOnlineNow(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeOnlineStatus(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        trySend(isOnlineNow())
        if (cm == null) {
            close()
            return@callbackFlow
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isOnlineNow())
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        awaitClose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
}

object GuardianSystemIntents {

    /**
     * Launches user-initiated Google Maps navigation to an address or coordinates.
     * Falls back to HTTPS Maps URL if Google Maps app is not installed.
     */
    fun openGoogleMapsNavigation(
        context: Context,
        label: String,
        address: String? = null,
        latitude: Double? = null,
        longitude: Double? = null
    ): Boolean {
        val geoUri = when {
            latitude != null && longitude != null -> {
                val encodedLabel = Uri.encode(label.ifBlank { "Destination" })
                Uri.parse(
                    String.format(
                        Locale.US,
                        "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                        latitude,
                        longitude,
                        latitude,
                        longitude,
                        encodedLabel
                    )
                )
            }
            !address.isNullOrBlank() -> {
                Uri.parse("geo:0,0?q=${Uri.encode(address)}")
            }
            else -> {
                Uri.parse("geo:0,0?q=${Uri.encode(label)}")
            }
        }

        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val genericGeoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webQuery = if (latitude != null && longitude != null) {
            String.format(Locale.US, "%.6f,%.6f", latitude, longitude)
        } else {
            Uri.encode(address?.ifBlank { label } ?: label)
        }
        val webFallback = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/search/?api=1&query=$webQuery")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return runCatching {
            when {
                mapsIntent.resolveActivity(context.packageManager) != null -> {
                    context.startActivity(mapsIntent)
                    true
                }
                genericGeoIntent.resolveActivity(context.packageManager) != null -> {
                    context.startActivity(genericGeoIntent)
                    true
                }
                else -> {
                    context.startActivity(webFallback)
                    true
                }
            }
        }.getOrDefault(false)
    }

    /**
     * Opens the Android system dialer pre-filled with a verified emergency number.
     * Uses ACTION_DIAL (zero dangerous phone permission required; user confirms call).
     */
    fun openEmergencyDialer(context: Context, phoneNumber: String): Boolean {
        val clean = phoneNumber.trim()
        if (clean.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Opens the device SMS app pre-addressed to approved trusted contacts with the SOS message.
     * Never silently fakes SMS delivery — user explicitly sees and taps Send on their device.
     */
    fun openTrustedContactSmsComposer(
        context: Context,
        phoneNumbers: List<String>,
        messageBody: String
    ): Boolean {
        val cleanNumbers = phoneNumbers.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanNumbers.isEmpty()) return false
        val recipients = cleanNumbers.joinToString(";")
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$recipients")).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openWebsiteUrl(context: Context, url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
