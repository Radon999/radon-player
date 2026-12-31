package org.omarchy.music

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Build

/** Sound quality, as the desktop has it: bit-perfect to a USB DAC (Android 14 and up: the DAC to
 *  the app, each song at its own rate and depth, with nothing in between). */
object AudioQuality {
    // ---- bit-perfect ----

    /** The USB DAC plugged in, if there is one. */
    private fun usbDac(am: AudioManager): AudioDeviceInfo? = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
        it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
    }

    private val media get() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    /** The song about to play is rate Hz (bits deep): ask Android for the DAC bit-perfect at that format. What
     *  happened, in words (for Settings and the EQ). Off: let Android mix again. */
    fun applyBitPerfect(ctx: Context, on: Boolean, rate: Int, bits: Int): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (!on) { UsbDirect.closeAll(); UsbDirect.tryAgainLater() }
        if (on && UsbDirect.active) return UsbDirect.note
        if (on && UsbDirect.device() != null && !UsbDirect.androidHasBitPerfect() && UsbNative.loaded)
            return if (UsbDirect.wanted()) UsbDirect.note.ifEmpty { "Bit-perfect: straight to ${UsbDirect.device()?.productName ?: "the DAC"}, around Android" }
                else UsbDirect.note.ifEmpty { "Bit-perfect: allow Radon Player to use the DAC" }
        if (Build.VERSION.SDK_INT < 34) return if (on) "Bit-perfect needs Android 14 or later, or a USB DAC" else ""
        val dac = usbDac(am)
        if (!on) { if (dac != null) runCatching { am.clearPreferredMixerAttributes(media, dac) }; return "" }
        dac ?: return "Bit-perfect is for a USB DAC: plug one in (Bluetooth and the phone's speaker always mix)"
        val all = runCatching { am.getSupportedMixerAttributes(dac) }.getOrDefault(emptyList())
            .filter { it.mixerBehavior == android.media.AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
        // Android lists bit-perfect modes only where the phone's own audio system supports them (Pixels do; Samsung's
        // and many others' don't, for any DAC): none listed is the phone's limit, not the DAC's.
        if (all.isEmpty()) return "This phone doesn't offer bit-perfect playback to USB DACs (Android mixes the sound first), so ${dac.productName} gets the phone's mix, not the file untouched"
        val atRate = all.filter { it.format.sampleRate == rate || rate <= 0 }
        // The player hands over floats (lossless for 16- and 24-bit), so float first, then the deepest PCM.
        val pick = atRate.firstOrNull { it.format.encoding == AudioFormat.ENCODING_PCM_FLOAT }
            ?: atRate.maxByOrNull { encBits(it.format.encoding) }
        if (pick == null) {
            val rates = all.map { it.format.sampleRate }.distinct().sorted().joinToString { EqRules.khz(it) + " kHz" }
            runCatching { am.clearPreferredMixerAttributes(media, dac) }
            return "Not bit-perfect for this song: ${dac.productName} takes $rates, the song is ${EqRules.khz(rate.toInt())} kHz"
        }
        val ok = runCatching { am.setPreferredMixerAttributes(media, dac, pick) }.getOrDefault(false)
        return if (ok) "Bit-perfect: ${if (bits > 0) "$bits-bit/" else ""}${EqRules.khz(rate.toInt())} kHz straight to ${dac.productName}"
            else "${dac.productName} turned bit-perfect down for this song"
    }

    private fun encBits(e: Int) = when (e) {
        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
        AudioFormat.ENCODING_PCM_16BIT -> 16
        else -> 0
    }
}
