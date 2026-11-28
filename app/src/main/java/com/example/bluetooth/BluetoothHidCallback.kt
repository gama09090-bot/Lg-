package com.example.bluetooth

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.util.Log

/**
 * Dedicated BluetoothHidDevice.Callback implementation handling SDP app status,
 * HID Host connection state transitions, and host GET_REPORT / SET_REPORT requests
 * from LG webOS 22 televisions.
 */
class BluetoothHidCallback(
    private val onAppRegistrationChanged: (pluggedDevice: BluetoothDevice?, registered: Boolean) -> Unit,
    private val onHostConnectionStateChanged: (device: BluetoothDevice?, state: Int) -> Unit,
    private val onGetReportRequested: (device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) -> Unit,
    private val onSetReportRequested: (device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray?) -> Unit,
    private val onProtocolChanged: (device: BluetoothDevice?, protocol: Byte) -> Unit = { _, _ -> },
    private val onVirtualCableUnplugged: (device: BluetoothDevice?) -> Unit = {}
) : BluetoothHidDevice.Callback() {

    override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
        Log.i(TAG, "HID onAppStatusChanged: registered=$registered, pluggedDevice=${pluggedDevice?.address}")
        onAppRegistrationChanged(pluggedDevice, registered)
    }

    override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
        Log.i(TAG, "HID onConnectionStateChanged: device=${device?.address}, state=$state")
        onHostConnectionStateChanged(device, state)
    }

    override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
        Log.d(TAG, "HID onGetReport: device=${device?.address}, type=$type, id=$id, bufferSize=$bufferSize")
        if (device != null) {
            onGetReportRequested(device, type, id, bufferSize)
        }
    }

    override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
        Log.d(TAG, "HID onSetReport: device=${device?.address}, type=$type, id=$id, bytes=${data?.size ?: 0}")
        if (device != null) {
            onSetReportRequested(device, type, id, data)
        }
    }

    override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
        Log.d(TAG, "HID onSetProtocol: device=${device?.address}, protocol=$protocol")
        onProtocolChanged(device, protocol)
    }

    override fun onInterruptData(device: BluetoothDevice?, reportId: Byte, data: ByteArray?) {
        Log.d(TAG, "HID onInterruptData: device=${device?.address}, reportId=$reportId, bytes=${data?.size ?: 0}")
    }

    override fun onVirtualCableUnplug(device: BluetoothDevice?) {
        Log.w(TAG, "HID onVirtualCableUnplug: device=${device?.address}")
        onVirtualCableUnplugged(device)
    }

    companion object {
        private const val TAG = "BluetoothHidCallback"
    }
}
