package com.example.bluetooth

/**
 * Builds 8-byte USB HID Keyboard input reports (Report ID 1).
 * Format: [modifier, reserved(0x00), key1, key2, key3, key4, key5, key6]
 */
object HidKeyboardReport {

    // Modifier bitmask flags
    const val MOD_NONE: Int = 0x00
    const val MOD_LEFT_CTRL: Int = 0x01
    const val MOD_LEFT_SHIFT: Int = 0x02
    const val MOD_LEFT_ALT: Int = 0x04
    const val MOD_LEFT_GUI: Int = 0x08
    const val MOD_RIGHT_CTRL: Int = 0x10
    const val MOD_RIGHT_SHIFT: Int = 0x20
    const val MOD_RIGHT_ALT: Int = 0x40
    const val MOD_RIGHT_GUI: Int = 0x80

    // Standard USB HID Usage Page 0x07 (Keyboard/Keypad) keycodes
    const val KEY_NONE: Int = 0x00
    const val KEY_ENTER: Int = 0x28
    const val KEY_ESCAPE: Int = 0x29
    const val KEY_BACKSPACE: Int = 0x2A
    const val KEY_TAB: Int = 0x2B
    const val KEY_SPACE: Int = 0x2C
    const val KEY_RIGHT_ARROW: Int = 0x4F
    const val KEY_LEFT_ARROW: Int = 0x50
    const val KEY_DOWN_ARROW: Int = 0x51
    const val KEY_UP_ARROW: Int = 0x52
    const val KEY_APPLICATION_MENU: Int = 0x65
    const val KEY_MUTE: Int = 0x7F
    const val KEY_VOLUME_UP: Int = 0x80
    const val KEY_VOLUME_DOWN: Int = 0x81

    data class KeyStroke(
        val usageCode: Int,
        val modifierMask: Int = MOD_NONE
    )

    fun buildPressReport(keyCode: Int, modifierMask: Int = MOD_NONE): ByteArray {
        require(keyCode in 0x00..0xE7) { "Invalid USB HID Keyboard usage code: 0x${keyCode.toString(16)}" }
        return byteArrayOf(
            (modifierMask and 0xFF).toByte(),
            0x00,
            (keyCode and 0xFF).toByte(),
            0x00,
            0x00,
            0x00,
            0x00,
            0x00
        )
    }

    fun buildReleaseReport(): ByteArray = ByteArray(HidReportDescriptor.KEYBOARD_REPORT_SIZE_BYTES) { 0x00 }

    /**
     * Translates a standard US-layout ASCII character into a USB HID Keyboard keystroke.
     * Returns null for unsupported non-ASCII characters so no bogus bytes are ever transmitted.
     */
    fun charToKeyStroke(char: Char): KeyStroke? {
        return when (char) {
            in 'a'..'z' -> KeyStroke(0x04 + (char - 'a'), MOD_NONE)
            in 'A'..'Z' -> KeyStroke(0x04 + (char - 'A'), MOD_LEFT_SHIFT)
            '1' -> KeyStroke(0x1E, MOD_NONE)
            '2' -> KeyStroke(0x1F, MOD_NONE)
            '3' -> KeyStroke(0x20, MOD_NONE)
            '4' -> KeyStroke(0x21, MOD_NONE)
            '5' -> KeyStroke(0x22, MOD_NONE)
            '6' -> KeyStroke(0x23, MOD_NONE)
            '7' -> KeyStroke(0x24, MOD_NONE)
            '8' -> KeyStroke(0x25, MOD_NONE)
            '9' -> KeyStroke(0x26, MOD_NONE)
            '0' -> KeyStroke(0x27, MOD_NONE)
            '!' -> KeyStroke(0x1E, MOD_LEFT_SHIFT)
            '@' -> KeyStroke(0x1F, MOD_LEFT_SHIFT)
            '#' -> KeyStroke(0x20, MOD_LEFT_SHIFT)
            '$' -> KeyStroke(0x21, MOD_LEFT_SHIFT)
            '%' -> KeyStroke(0x22, MOD_LEFT_SHIFT)
            '^' -> KeyStroke(0x23, MOD_LEFT_SHIFT)
            '&' -> KeyStroke(0x24, MOD_LEFT_SHIFT)
            '*' -> KeyStroke(0x25, MOD_LEFT_SHIFT)
            '(' -> KeyStroke(0x26, MOD_LEFT_SHIFT)
            ')' -> KeyStroke(0x27, MOD_LEFT_SHIFT)
            '\n' -> KeyStroke(KEY_ENTER, MOD_NONE)
            '\t' -> KeyStroke(KEY_TAB, MOD_NONE)
            ' ' -> KeyStroke(KEY_SPACE, MOD_NONE)
            '-' -> KeyStroke(0x2D, MOD_NONE)
            '_' -> KeyStroke(0x2D, MOD_LEFT_SHIFT)
            '=' -> KeyStroke(0x2E, MOD_NONE)
            '+' -> KeyStroke(0x2E, MOD_LEFT_SHIFT)
            '[' -> KeyStroke(0x2F, MOD_NONE)
            '{' -> KeyStroke(0x2F, MOD_LEFT_SHIFT)
            ']' -> KeyStroke(0x30, MOD_NONE)
            '}' -> KeyStroke(0x30, MOD_LEFT_SHIFT)
            '\\' -> KeyStroke(0x31, MOD_NONE)
            '|' -> KeyStroke(0x31, MOD_LEFT_SHIFT)
            ';' -> KeyStroke(0x33, MOD_NONE)
            ':' -> KeyStroke(0x33, MOD_LEFT_SHIFT)
            '\'' -> KeyStroke(0x34, MOD_NONE)
            '"' -> KeyStroke(0x34, MOD_LEFT_SHIFT)
            '`' -> KeyStroke(0x35, MOD_NONE)
            '~' -> KeyStroke(0x35, MOD_LEFT_SHIFT)
            ',' -> KeyStroke(0x36, MOD_NONE)
            '<' -> KeyStroke(0x36, MOD_LEFT_SHIFT)
            '.' -> KeyStroke(0x37, MOD_NONE)
            '>' -> KeyStroke(0x37, MOD_LEFT_SHIFT)
            '/' -> KeyStroke(0x38, MOD_NONE)
            '?' -> KeyStroke(0x38, MOD_LEFT_SHIFT)
            else -> null
        }
    }

    fun formatHex(report: ByteArray): String =
        report.joinToString(" ") { byte -> "%02X".format(byte.toInt() and 0xFF) }
}
