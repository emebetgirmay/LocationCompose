package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
// import com.example.location.gms // Assuming this is not essential for the core location logic
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest // Corrected import
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

@SuppressLint("MissingPermission") // Ensure you handle permissions before calling this
@Composable
fun LocationScreen() {
    val context = LocalContext.current
    var currentLocation by remember { mutableStateOf("Fetching location...") } // Provide initial feedback
    val fusedLocationProviderClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    // State to track if permissions have been granted
    var hasLocationPermission by remember { mutableStateOf(false) }

    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                super.onLocationResult(result)
                result.lastLocation?.let { location ->
                    currentLocation = "${location.latitude}, ${location.longitude}"
                } ?: run {
                    currentLocation = "Location not available in callback."
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false

        if (coarseLocationGranted || fineLocationGranted) {
            hasLocationPermission = true // Set permission granted state
            // Attempt to get last known location first
            fusedLocationProviderClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) {
                        currentLocation = "${location.latitude}, ${location.longitude}"
                    } else {
                        // If last location is null, request new updates (which will also be started by DisposableEffect)
                        currentLocation = "Last location null, requesting updates..."
                        // The DisposableEffect will handle starting updates if permissions are granted
                    }
                }
                .addOnFailureListener { exception ->
                    currentLocation = "Failed to get last location."
                    Toast.makeText(context, exception.message ?: "Failed to get last location", Toast.LENGTH_SHORT).show()
                }
        } else {
            hasLocationPermission = false
            currentLocation = "Location permission denied."
            Toast.makeText(context, "Location permission is required.", Toast.LENGTH_LONG).show()
        }
    }

    // Request permissions when the composable enters the composition
    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }

    // Start and stop location updates based on lifecycle and permission status
    DisposableEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000) // 10 seconds
                .setWaitForAccurateLocation(false)
                .setMinUpdateIntervalMillis(5000) // 5 seconds (fastest interval)
                .setMaxUpdateDelayMillis(20000) // 20 seconds (maximum batching delay) - Example, adjust as needed
                .build()

            try {
                fusedLocationProviderClient.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    Looper.getMainLooper() // Important for callbacks on the main thread
                )
                currentLocation = "Listening for location updates..."
            } catch (e: SecurityException) {
                // This should ideally not happen if hasLocationPermission is true, but good practice
                currentLocation = "SecurityException while requesting updates."
                e.printStackTrace()
            }
        }

        onDispose {
            // Stop location updates when the composable is disposed or if permissions change
            fusedLocationProviderClient.removeLocationUpdates(locationCallback)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "Current Location: $currentLocation")
    }
}

// The requestNewLocation function is now integrated into the DisposableEffect
// If you need it as a standalone function for other purposes, you can refine it
// to accept the FusedLocationProviderClient and LocationCallback as parameters.
/*
// Example of a potentially reusable function (though DisposableEffect is better for Composable lifecycle)
@SuppressLint("MissingPermission")
fun requestLocationUpdatesExplicitly(
    context: Context,
    fusedLocationProviderClient: FusedLocationProviderClient,
    locationCallback: LocationCallback,
    onUpdate: (String) -> Unit
) {
    val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000)
        .setWaitForAccurateLocation(false)
        .setMinUpdateIntervalMillis(5000)
        .setMaxUpdateDelayMillis(15000) // Corrected from setMinUpdateIntervalMillis
        .build()

    try {
        fusedLocationProviderClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
        onUpdate("Requesting location updates...")
    } catch (e: SecurityException) {
        onUpdate("Permission error for location updates.")
        e.printStackTrace()
    }
}
*/
