package com.groovycow.misionessecundarias.ui.missions

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import com.groovycow.misionessecundarias.domain.util.LocationValidator

@Composable
internal fun rememberArrivalLocationAction(
    missionId: String?,
    point: GeoPoint?,
    onArrived: (Double, Double) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val locationClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }
    val cancellation = remember(missionId, point) { CancellationTokenSource() }
    var isLocating by remember(cancellation) { mutableStateOf(false) }
    val reportError by rememberUpdatedState(onError)
    val registerArrival by rememberUpdatedState(onArrived)
    DisposableEffect(cancellation) {
        onDispose { cancellation.cancel() }
    }

    val validate: () -> Unit = validate@{
        if (point == null || isLocating || cancellation.token.isCancellationRequested) return@validate
        isLocating = true
        try {
            locationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token)
                .addOnCompleteListener { task ->
                    if (cancellation.token.isCancellationRequested) return@addOnCompleteListener
                    isLocating = false
                    val location = if (task.isSuccessful) task.result else null
                    when {
                        location == null -> reportError(GPS_ERROR)
                        LocationValidator.isWithinRange(location.latitude, location.longitude, point) ->
                            registerArrival(location.latitude, location.longitude)
                        else -> reportError("Estás muy lejos. Debes estar a menos de 50 metros.")
                    }
                }
        } catch (_: SecurityException) {
            isLocating = false
            reportError(PERMISSION_ERROR)
        }
    }

    val permissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) validate() else reportError(PERMISSION_ERROR)
        }
    return {
        if (point != null) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                validate()
            } else {
                permissions.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }
}

private const val GPS_ERROR = "No fue posible obtener tu ubicación GPS."
private const val PERMISSION_ERROR = "Debes conceder el permiso de ubicación para validar tu llegada."
