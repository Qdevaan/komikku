package eu.kanade.presentation.privatelibrary

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Locks the private library when the phone is shaken. The sensor only runs while something private is open.
 */
fun AppCompatActivity.hidePrivateLibraryOnShake() {
    val lock = Injekt.get<PrivateLibraryLock>()
    val isNeeded = combine(
        Injekt.get<PrivateLibrary>().subscribeIsAnythingOpen(),
        Injekt.get<PrivateLibraryPreferences>().shakeToHide.changes(),
    ) { isAnythingOpen, isTurnedOn -> isAnythingOpen && isTurnedOn }

    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.RESUMED) {
            isNeeded.collectLatest { if (it) shakes().collect { lock.lock() } }
        }
    }
}

private fun Context.shakes(): Flow<Unit> = callbackFlow {
    val sensorManager = getSystemService<SensorManager>()
    val detector = ShakeDetector()
    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val (x, y, z) = event.values
            if (detector.onAcceleration(x, y, z, timeMillis = event.timestamp / 1_000_000)) trySend(Unit)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }
    // Null on devices without this sensor
    sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
        sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
    }
    awaitClose { sensorManager?.unregisterListener(listener) }
}
