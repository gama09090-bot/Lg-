package com.example.bluetooth

/**
 * Builds 2-byte USB HID Gamepad input reports (Report ID 3).
 *
 * Byte 0 (low nibble): Hat Switch (D-Pad) direction:
 *   0 = Up, 2 = Right, 4 = Down, 6 = Left, 8 = Center / Released (Null State)
 * Byte 1: 8-bit Button bitmask:
 *   Bit 0 (0x01) = Button 1 (A / Confirm)
 *   Bit 1 (0x02) = Button 2 (B / Back)
 *   Bit 2 (0x04) = Button 3 (X)
 *   Bit 3 (0x08) = Button 4 (Y)
 *   Bit 6 (0x40) = Button 7 (Select)
 *   Bit 7 (0x80) = Button 8 (Start / Menu)
 */
object HidGamepadReport {

    const val HAT_UP: Int = 0
    const val HAT_RIGHT: Int = 2
    const val HAT_DOWN: Int = 4
    const val HAT_LEFT: Int = 6
    const val HAT_CENTER: Int = 8

    const val BUTTON_NONE: Int = 0x00
    const val BUTTON_A: Int = 0x01
    const val BUTTON_B: Int = 0x02
    const val BUTTON_X: Int = 0x04
    const val BUTTON_Y: Int = 0x08
    const val BUTTON_START: Int = 0x80

    // Encoded 16-bit packed usage codes used inside RemoteCommand for Gamepad actions:
    // High byte = hat direction (0..8), Low byte = button bitmask (0x00..0xFF)
    fun packUsage(hatDirection: Int = HAT_CENTER, buttonMask: Int = BUTTON_NONE): Int =
        ((hatDirection and 0x0F) shl 8) or (buttonMask and 0xFF)

    fun unpackHat(packedUsage: Int): Int = (packedUsage shr 8) and 0x0F

    fun unpackButtons(packedUsage: Int): Int = packedUsage and 0xFF

    fun buildPressReport(hatDirection: Int = HAT_CENTER, buttonMask: Int = BUTTON_NONE): ByteArray {
        require(hatDirection in 0..8) { "Invalid HID Gamepad hat value: $hatDirection" }
        return byteArrayOf(
            (hatDirection and 0x0F).toByte(),
            (buttonMask and 0xFF).toByte()
        )
    }

    fun buildPressFromPackedUsage(packedUsage: Int): ByteArray =
        buildPressReport(unpackHat(packedUsage), unpackButtons(packedUsage))

    /**
     * Neutral release state: Hat Switch centered (0x08 null state) and all buttons cleared (0x00).
     */
    fun buildReleaseReport(): ByteArray = byteArrayOf(HAT_CENTER.toByte(), BUTTON_NONE.toByte())

    fun formatHex(report: ByteArray): String =
        report.joinToString(" ") { byte -> "%02X".format(byte.toInt() and 0xFF) }
}
