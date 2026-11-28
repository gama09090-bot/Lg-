package com.example.bluetooth

import android.bluetooth.BluetoothHidDevice
import com.example.model.HidDescriptorMode

/**
 * USB HID 1.11 compliant report descriptors tailored for LG webOS 22 (LG 32LQ640BPTA).
 *
 * Supports three runtime-selectable descriptor profiles:
 * 1. FULL_ENGINE_KB_CONSUMER_GAMEPAD: Report ID 1 (Keyboard) + Report ID 2 (Consumer Control) + Report ID 3 (Gamepad)
 * 2. COMPOSITE_KEYBOARD_CONSUMER: Report ID 1 (Keyboard) + Report ID 2 (Consumer Control)
 * 3. KEYBOARD_ONLY_SAFE: Strict Report ID 1 (Keyboard) fallback
 *
 * Uses two-byte Logical Maximum (0x26) for unsigned values > 127 so signed HID parsers
 * on Linux/BlueZ (webOS 22) never misinterpret 0xE7 or 0x03FF as negative values.
 */
object HidReportDescriptor {

    const val REPORT_ID_KEYBOARD: Int = 1
    const val REPORT_ID_CONSUMER: Int = 2
    const val REPORT_ID_GAMEPAD: Int = 3

    const val KEYBOARD_REPORT_SIZE_BYTES: Int = 8
    const val CONSUMER_REPORT_SIZE_BYTES: Int = 2
    const val GAMEPAD_REPORT_SIZE_BYTES: Int = 2

    const val SDP_NAME: String = "LG BT Remote Pro"
    const val SDP_DESCRIPTION: String = "Bluetooth HID TV Remote (Keyboard, Consumer & Gamepad)"
    const val SDP_PROVIDER: String = "LG Bluetooth Remote Pro"

    /**
     * Report ID 1: Standard 8-byte Keyboard Input Report + 1-byte LED Output Report.
     */
    private val KEYBOARD_COLLECTION: ByteArray = byteArrayOf(
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop Controls)
        0x09.toByte(), 0x06.toByte(),       // Usage (Keyboard)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), REPORT_ID_KEYBOARD.toByte(), // Report ID (1)

        // Modifier byte (8 bits)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
        0x19.toByte(), 0xE0.toByte(),       //   Usage Minimum (Keyboard Left Control)
        0x29.toByte(), 0xE7.toByte(),       //   Usage Maximum (Keyboard Right GUI)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x95.toByte(), 0x08.toByte(),       //   Report Count (8)
        0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)

        // Reserved byte (1 byte)
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x81.toByte(), 0x01.toByte(),       //   Input (Constant)

        // LED output report (5 LED bits + 3 padding bits) for host SET_REPORT compliance
        0x95.toByte(), 0x05.toByte(),       //   Report Count (5)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x05.toByte(), 0x08.toByte(),       //   Usage Page (LEDs)
        0x19.toByte(), 0x01.toByte(),       //   Usage Minimum (Num Lock)
        0x29.toByte(), 0x05.toByte(),       //   Usage Maximum (Kana)
        0x91.toByte(), 0x02.toByte(),       //   Output (Data, Variable, Absolute)
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x75.toByte(), 0x03.toByte(),       //   Report Size (3)
        0x91.toByte(), 0x01.toByte(),       //   Output (Constant)

        // 6-key rollover array (6 bytes, Usage 0x0000..0x00E7)
        0x95.toByte(), 0x06.toByte(),       //   Report Count (6)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x26.toByte(), 0xE7.toByte(), 0x00.toByte(), // Logical Maximum (231 / 0x00E7)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
        0x19.toByte(), 0x00.toByte(),       //   Usage Minimum (0x00)
        0x2A.toByte(), 0xE7.toByte(), 0x00.toByte(), // Usage Maximum (0x00E7)
        0x81.toByte(), 0x00.toByte(),       //   Input (Data, Array, Absolute)

        0xC0.toByte()                       // End Collection
    )

    /**
     * Report ID 2: 16-bit Consumer Control Input Report (Usage Page 0x0C).
     * Encodes 16-bit little-endian Consumer usages 0x0000..0x03FF
     * (Power, Volume, Mute, Channel +/-, Media, AC Back, AC Home, Live TV, Input, App List, Settings).
     */
    private val CONSUMER_CONTROL_COLLECTION: ByteArray = byteArrayOf(
        0x05.toByte(), 0x0C.toByte(),       // Usage Page (Consumer)
        0x09.toByte(), 0x01.toByte(),       // Usage (Consumer Control)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), REPORT_ID_CONSUMER.toByte(), // Report ID (2)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x26.toByte(), 0xFF.toByte(), 0x03.toByte(), // Logical Maximum (0x03FF = 1023)
        0x19.toByte(), 0x00.toByte(),       //   Usage Minimum (0x0000)
        0x2A.toByte(), 0xFF.toByte(), 0x03.toByte(), // Usage Maximum (0x03FF)
        0x75.toByte(), 0x10.toByte(),       //   Report Size (16 bits)
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x81.toByte(), 0x00.toByte(),       //   Input (Data, Array, Absolute)
        0xC0.toByte()                       // End Collection
    )

    /**
     * Report ID 3: 2-byte Standard HID Gamepad Input Report (Hat Switch D-Pad + 8 Buttons).
     */
    private val GAMEPAD_COLLECTION: ByteArray = byteArrayOf(
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x05.toByte(),       // Usage (Game Pad)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), REPORT_ID_GAMEPAD.toByte(), // Report ID (3)

        // 4-bit Hat Switch (0..7 directional, 8 = null/center)
        0x05.toByte(), 0x01.toByte(),       //   Usage Page (Generic Desktop)
        0x09.toByte(), 0x39.toByte(),       //   Usage (Hat Switch)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x07.toByte(),       //   Logical Maximum (7)
        0x35.toByte(), 0x00.toByte(),       //   Physical Minimum (0)
        0x46.toByte(), 0x3B.toByte(), 0x01.toByte(), // Physical Maximum (315 deg)
        0x65.toByte(), 0x14.toByte(),       //   Unit (Eng Rot: Angular Pos)
        0x75.toByte(), 0x04.toByte(),       //   Report Size (4 bits)
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x81.toByte(), 0x42.toByte(),       //   Input (Data, Variable, Absolute, Null State)

        // 4-bit padding
        0x75.toByte(), 0x04.toByte(),       //   Report Size (4 bits)
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x81.toByte(), 0x01.toByte(),       //   Input (Constant)

        // 8 Gamepad buttons (A, B, X, Y, L1, R1, Select, Start)
        0x05.toByte(), 0x09.toByte(),       //   Usage Page (Button)
        0x19.toByte(), 0x01.toByte(),       //   Usage Minimum (Button 1)
        0x29.toByte(), 0x08.toByte(),       //   Usage Maximum (Button 8)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1 bit)
        0x95.toByte(), 0x08.toByte(),       //   Report Count (8)
        0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)

        0xC0.toByte()                       // End Collection
    )

    val FULL_ENGINE_DESCRIPTOR: ByteArray =
        KEYBOARD_COLLECTION + CONSUMER_CONTROL_COLLECTION + GAMEPAD_COLLECTION

    val COMPOSITE_DESCRIPTOR: ByteArray =
        KEYBOARD_COLLECTION + CONSUMER_CONTROL_COLLECTION

    val KEYBOARD_ONLY_DESCRIPTOR: ByteArray = KEYBOARD_COLLECTION.copyOf()

    fun descriptorFor(mode: HidDescriptorMode): ByteArray {
        return when (mode) {
            HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD -> FULL_ENGINE_DESCRIPTOR.copyOf()
            HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER -> COMPOSITE_DESCRIPTOR.copyOf()
            HidDescriptorMode.KEYBOARD_ONLY_SAFE -> KEYBOARD_ONLY_DESCRIPTOR.copyOf()
        }
    }

    fun descriptorLabelForReportId(reportId: Int): String = when (reportId) {
        REPORT_ID_KEYBOARD -> "Report ID 1 — USB HID Keyboard (Page 0x07, 8 bytes)"
        REPORT_ID_CONSUMER -> "Report ID 2 — USB HID Consumer Control (Page 0x0C, 2 bytes)"
        REPORT_ID_GAMEPAD -> "Report ID 3 — USB HID Gamepad (Hat + 8 Buttons, 2 bytes)"
        else -> "Unknown Report ID $reportId"
    }

    /**
     * Advertise as SUBCLASS1_KEYBOARD so LG webOS 22 recognizes the phone
     * as a compatible Bluetooth input peripheral during discovery and pairing.
     */
    fun sdpSubclass(): Byte = BluetoothHidDevice.SUBCLASS1_KEYBOARD
}
