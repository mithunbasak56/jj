package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

sealed interface LocationResult {
  data class Success(
    val latitude: String,
    val longitude: String,
    val accuracyMeters: String,
    val capturedAt: Long
  ) : LocationResult

  data object PermissionDenied : LocationResult
  data object LocationServicesDisabled : LocationResult
  data class Error(val message: String) : LocationResult
}

object LocationCaptureHelper {

  fun hasLocationPermission(context: Context): Boolean {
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

  fun isLocationEnabled(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      lm.isLocationEnabled
    } else {
      @Suppress("DEPRECATION")
      lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
        lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentCoordinates(context: Context): LocationResult {
    if (!hasLocationPermission(context)) {
      return LocationResult.PermissionDenied
    }
    if (!isLocationEnabled(context)) {
      return LocationResult.LocationServicesDisabled
    }

    val location = withTimeoutOrNull(12_000L) {
      fetchFromFusedClient(context) ?: fetchFromLocationManager(context)
    } ?: fetchLastKnownFallback(context)

    return if (location != null) {
      val latStr = String.format(Locale.US, "%.6f", location.latitude)
      val lonStr = String.format(Locale.US, "%.6f", location.longitude)
      val accStr = if (location.hasAccuracy()) {
        String.format(Locale.US, "%.1f", location.accuracy)
      } else {
        "—"
      }
      LocationResult.Success(
        latitude = latStr,
        longitude = lonStr,
        accuracyMeters = accStr,
        capturedAt = System.currentTimeMillis()
      )
    } else {
      LocationResult.Error("Unable to acquire GPS fix. Move outdoors or retry.")
    }
  }

  @SuppressLint("MissingPermission")
  private suspend fun fetchFromFusedClient(context: Context): Location? {
    return try {
      val client = LocationServices.getFusedLocationProviderClient(context)
      val cts = CancellationTokenSource()
      val current = suspendCancellableCoroutine<Location?> { cont ->
        cont.invokeOnCancellation { cts.cancel() }
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
          .addOnSuccessListener { loc ->
            if (cont.isActive) cont.resume(loc)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      }
      if (current != null) return current

      suspendCancellableCoroutine { cont ->
        client.lastLocation
          .addOnSuccessListener { loc ->
            if (cont.isActive) cont.resume(loc)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      }
    } catch (_: Exception) {
      null
    }
  }

  @SuppressLint("MissingPermission")
  private suspend fun fetchFromLocationManager(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
      for (provider in providers) {
        if (!lm.isProviderEnabled(provider)) continue
        val loc = suspendCancellableCoroutine<Location?> { cont ->
          val signal = CancellationSignal()
          cont.invokeOnCancellation { signal.cancel() }
          try {
            lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { l ->
              if (cont.isActive) cont.resume(l)
            }
          } catch (_: Exception) {
            if (cont.isActive) cont.resume(null)
          }
        }
        if (loc != null) return loc
      }
    }
    return fetchLastKnownFallback(context)
  }

  @SuppressLint("MissingPermission")
  private fun fetchLastKnownFallback(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = lm.getProviders(true)
    var best: Location? = null
    for (p in providers) {
      val loc = try {
        lm.getLastKnownLocation(p)
      } catch (_: Exception) {
        null
      } ?: continue
      if (best == null || loc.accuracy < best.accuracy) {
        best = loc
      }
    }
    return best
  }
}
