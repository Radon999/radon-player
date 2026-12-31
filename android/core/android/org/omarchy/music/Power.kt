package org.omarchy.music

import android.content.Context

/** The phone's power: plugged in or not, and Android's own battery saver. */
object Power {
    fun pluggedIn(): Boolean =
        (Music.ctx.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager).isCharging
    fun systemSaver(): Boolean =
        (Music.ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode
}
