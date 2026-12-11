/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.battery

import java.time.LocalDate
import java.time.format.DateTimeParseException
import org.lineageos.device.settings.utils.FileUtils

class BatteryHealthInfo(
    val health: Int,
    val cycles: Int,
    val fullMah: Int,
    val designMah: Int,
    val manufactured: LocalDate?,
    val firstUsed: LocalDate?,
    val serial: String?,
    val silicon: Boolean,
)

object BatteryHealth {
    private const val DIR = "/sys/class/oplus_chg/battery/"

    val supported: Boolean
        get() = FileUtils.isFileReadable(DIR + "battery_soh")

    fun read(): BatteryHealthInfo {
        val full = number("battery_fcc")
        val design = number("design_capacity")
        val gauge = number("battery_soh")
        val health = when {
            gauge in 1..100 -> gauge
            full > 0 && design > 0 -> (100 * full / design).coerceIn(0, 100)
            else -> -1
        }
        return BatteryHealthInfo(
            health = health,
            cycles = number("battery_cc"),
            fullMah = full,
            designMah = design,
            manufactured = date("battery_manu_date"),
            firstUsed = date("battery_first_usage_date"),
            serial = text("battery_sn"),
            silicon = text("battery_type")?.startsWith("silicon") == true,
        )
    }

    private fun text(node: String): String? =
        FileUtils.readLineTrimmed(DIR + node)?.takeIf { it.isNotEmpty() }

    private fun number(node: String): Int = text(node)?.toIntOrNull() ?: -1

    private fun date(node: String): LocalDate? = try {
        text(node)?.let(LocalDate::parse)?.takeIf { it.year >= 2000 }
    } catch (_: DateTimeParseException) {
        null
    }
}
