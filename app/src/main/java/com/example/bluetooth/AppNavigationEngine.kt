package com.example.bluetooth

import com.example.model.AppNavigationTarget
import com.example.model.CommandTransmissionRecord
import com.example.model.RemoteCommand
import com.example.model.VerificationStatus
import kotlinx.coroutines.delay

/**
 * Executes genuine Bluetooth HID Application Navigation sequences for LG webOS 22.
 *
 * Workflow (strictly standards-based, zero fabricated shortcuts):
 * 1. Transmit supported HOME command (Consumer AC Home 0x0223) to open LG webOS Home.
 * 2. Wait for the Home launcher ribbon to focus.
 * 3. Navigate application tiles using standard Keyboard RIGHT/LEFT arrow reports.
 * 4. Transmit OK / ENTER (Keyboard Return 0x28) to launch the focused application tile.
 *
 * Note: Because standard Bluetooth HID has no direct app-launch API, tile positions
 * reflect your LG 32LQ640BPTA home screen order and are user-adjustable.
 */
class AppNavigationEngine(
    private val commandManager: RemoteCommandManager,
    private val homeOpenDelayMs: Long = 950L,
    private val tileStepDelayMs: Long = 260L
) {

    data class NavigationRunResult(
        val succeeded: Boolean,
        val summary: String,
        val records: List<CommandTransmissionRecord>
    )

    suspend fun launchAppByTileSteps(
        appLabel: String,
        stepsRightFromHome: Int,
        sendEnterToLaunch: Boolean = true,
        onStepProgress: (String) -> Unit
    ): NavigationRunResult {
        val records = mutableListOf<CommandTransmissionRecord>()

        onStepProgress("Step 1: Sending HOME (0x0223) to open webOS launcher…")
        val homeRecord = commandManager.sendTap(RemoteCommand.HOME)
        records += homeRecord
        if (homeRecord.status == VerificationStatus.UNSUPPORTED_OR_FAILED) {
            return NavigationRunResult(
                succeeded = false,
                summary = "Aborted: HOME command failed (${homeRecord.detail}). Ensure TV is connected and Consumer Control is active.",
                records = records
            )
        }

        delay(homeOpenDelayMs)

        val steps = stepsRightFromHome.coerceIn(0, 15)
        for (i in 1..steps) {
            onStepProgress("Step 2: Navigating tile $i of $steps (RIGHT arrow)…")
            val stepRecord = commandManager.sendTap(RemoteCommand.RIGHT)
            records += stepRecord
            if (stepRecord.status == VerificationStatus.UNSUPPORTED_OR_FAILED) {
                return NavigationRunResult(
                    succeeded = false,
                    summary = "Navigation interrupted at tile step $i/$steps: ${stepRecord.detail}",
                    records = records
                )
            }
            delay(tileStepDelayMs)
        }

        if (sendEnterToLaunch) {
            onStepProgress("Step 3: Sending OK / ENTER to open $appLabel…")
            val okRecord = commandManager.sendTap(RemoteCommand.OK_ENTER)
            records += okRecord
            if (okRecord.status == VerificationStatus.UNSUPPORTED_OR_FAILED) {
                return NavigationRunResult(
                    succeeded = false,
                    summary = "Selection failed on OK/ENTER: ${okRecord.detail}",
                    records = records
                )
            }
        }

        return NavigationRunResult(
            succeeded = true,
            summary = "Transmitted HOME → ${steps}x RIGHT${if (sendEnterToLaunch) " → OK" else ""} for $appLabel. Adjust tile offset if your webOS Home order differs.",
            records = records
        )
    }

    companion object {
        val DEFAULT_WEBOS_APP_TARGETS = listOf(
            AppNavigationTarget(id = "youtube", label = "YouTube", defaultStepsRightFromHome = 1),
            AppNavigationTarget(id = "netflix", label = "Netflix", defaultStepsRightFromHome = 2),
            AppNavigationTarget(id = "prime_video", label = "Prime Video", defaultStepsRightFromHome = 3),
            AppNavigationTarget(id = "hotstar", label = "Disney+ Hotstar", defaultStepsRightFromHome = 4),
            AppNavigationTarget(id = "live_tv", label = "Live TV Tile", defaultStepsRightFromHome = 0)
        )
    }
}
