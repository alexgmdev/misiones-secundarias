package com.groovycow.misionessecundarias.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.groovycow.misionessecundarias.domain.model.DeviceLocation
import com.groovycow.misionessecundarias.domain.repository.LocationProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Ubicación con Google Play Services; devuelve `null` sin permiso, sin señal o ante cualquier error. */
class FusedLocationProvider(
    private val context: Context,
) : LocationProvider {
    @SuppressLint("MissingPermission")
    override suspend fun currentLocation(): DeviceLocation? {
        if (!hasPermission()) return null
        return suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellation.cancel() }
            try {
                LocationServices.getFusedLocationProviderClient(context)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token)
                    .addOnSuccessListener { location ->
                        val result =
                            location?.let {
                                DeviceLocation(it.latitude, it.longitude, if (it.hasAccuracy()) it.accuracy else null)
                            }
                        if (continuation.isActive) continuation.resume(result)
                    }
                    .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
            } catch (
                @Suppress("TooGenericExceptionCaught", "SwallowedException") exception: Exception,
            ) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun hasPermission(): Boolean =
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
}
