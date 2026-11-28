package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.bluetooth.CompatibilityChecker
import com.example.model.DiagnosticLevel
import com.example.model.DiscoverabilityState
import com.example.model.HidConnectionState
import com.example.model.HidDescriptorMode
import com.example.model.HidProxyState
import com.example.model.HidRegistrationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches LG Bluetooth Remote Pro`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("LG Bluetooth Remote Pro", appName)
    }

    @Test
    fun `compatibility checker evaluates all 10 diagnostic steps accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val checker = CompatibilityChecker(context)
        val caps = checker.inspectHardwareCapabilities(HidProxyState.UNAVAILABLE)

        val checks = checker.evaluateTenPointDiagnostics(
            capabilities = caps,
            registrationState = HidRegistrationState.UNREGISTERED,
            discoverabilityState = DiscoverabilityState.NONE,
            pairedDevices = emptyList(),
            connectionState = HidConnectionState.DISCONNECTED,
            connectedDeviceName = null,
            descriptorMode = HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER,
            commandStatuses = emptyMap(),
            lastKnownTvAddress = null,
            reconnectAttempted = false,
            reconnectSucceeded = false
        )

        assertEquals(10, checks.size)
        assertEquals(DiagnosticLevel.RED, checks[1].level) // Step 2: HID Device Profile Unavailable
        assertEquals(DiagnosticLevel.RED, checks[5].level) // Step 6: Disconnected
        assertTrue(caps.meetsMinApi28)
    }
}
