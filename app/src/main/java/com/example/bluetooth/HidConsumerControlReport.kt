package com.example.bluetooth

/**
 * Builds 2-byte 16-bit little-endian Consumer Control input reports (Report ID 2).
 * Usage Page 0x0C (Consumer Devices), valid range 0x0000..0x03FF.
 */
object HidConsumerControlReport {

    // USB HID Usage Tables 1.4 — Consumer Page (0x0C) standard usages
    const val USAGE_NONE: Int = 0x0000
    const val USAGE_POWER: Int = 0x0030
    const val USAGE_MENU: Int = 0x0040
    const val USAGE_SELECTION: Int = 0x0080
    const val USAGE_MEDIA_SELECT_TV: Int = 0x0089
    const val USAGE_CHANNEL_INCREMENT: Int = 0x009C
    const val USAGE_CHANNEL_DECREMENT: Int = 0x009D
    const val USAGE_PLAY: Int = 0x00B0
    const val USAGE_PAUSE: Int = 0x00B1
    const val USAGE_SCAN_NEXT_TRACK: Int = 0x00B5
    const val USAGE_SCAN_PREVIOUS_TRACK: Int = 0x00B6
    const val USAGE_STOP: Int = 0x00B7
    const val USAGE_PLAY_PAUSE: Int = 0x00CD
    const val USAGE_MUTE: Int = 0x00E2
    const val USAGE_VOLUME_INCREMENT: Int = 0x00E9
    const val USAGE_VOLUME_DECREMENT: Int = 0x00EA
    const val USAGE_AL_CONFIGURATION: Int = 0x0183
    const val USAGE_AL_SELECT_TASK_APP: Int = 0x01A2
    const val USAGE_AC_HOME: Int = 0x0223
    const val USAGE_AC_BACK: Int = 0x0224

    fun buildPressReport(usageCode: Int): ByteArray {
        require(usageCode in 0x0000..0x03FF) {
            "Consumer Control usage code out of descriptor range (0x0000..0x03FF): 0x${usageCode.toString(16)}"
        }
        val lowByte = (usageCode and 0xFF).toByte()
        val highByte = ((usageCode shr 8) and 0xFF).toByte()
        return byteArrayOf(lowByte, highByte)
    }

    fun buildReleaseReport(): ByteArray = ByteArray(HidReportDescriptor.CONSUMER_REPORT_SIZE_BYTES) { 0x00 }

    fun formatHex(report: ByteArray): String =
        report.joinToString(" ") { byte -> "%02X".format(byte.toInt() and 0xFF) }
}
