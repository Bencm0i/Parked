package com.bartixxx.parked.monitor

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.IntentCompat
import com.bartixxx.parked.ParkedApp
import com.bartixxx.parked.capture.CaptureRequest
import com.bartixxx.parked.capture.CaptureTrigger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Saves a separate spot when earbuds (name containing "Buds") disconnect. */
class BudsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_DISCONNECTED) return
        val device = IntentCompat.getParcelableExtra(
            intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java,
        ) ?: return
        val name = try {
            device.name
        } catch (e: SecurityException) {
            null
        } ?: return
        if (!name.contains("Buds", ignoreCase = true)) return

        val container = (context.applicationContext as ParkedApp).container
        val pending = goAsync()
        container.applicationScope.launch {
            try {
                val settings = container.settingsRepository.settings.first()
                // A receiver only has about 10 seconds.
                val outcome = withTimeoutOrNull(9_000L) {
                    container.captureEngine.capture(
                        CaptureRequest(
                            trigger = CaptureTrigger.MANUAL,
                            deviceAddress = device.address,
                            deviceName = name,
                        ),
                        settings.copy(gpsTimeoutSeconds = 7),
                    )
                }
                Log.i("BudsReceiver", "Capture: $outcome")
            } finally {
                pending.finish()
            }
        }
    }
}
