package org.omarchy.music

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine

/** The PC's microphone to listen with: its default one, but with Ignore Bluetooth devices on, never an ignored device's
 *  ([MicRules.pcPick]). */
object PcMic {
    fun line(format: AudioFormat): TargetDataLine {
        val other = runCatching {
            if (!IgnoreBt.on || IgnoreBt.ignored().isEmpty()) return@runCatching null
            val info = DataLine.Info(TargetDataLine::class.java, format)
            val all = AudioSystem.getMixerInfo().filter { m -> runCatching { AudioSystem.getMixer(m).isLineSupported(info) }.getOrDefault(false) }
            val out = BtRoute.routed?.label ?: Outputs.system(Music.ctx).label
            val name = MicRules.pcPick(all.map { it.name }, true, IgnoreBt.ignored(), IgnoreBt.seen(), out) ?: return@runCatching null
            SoundLog.note("listening through $name: the PC's default microphone may be the device you ignore")
            AudioSystem.getMixer(all.first { it.name == name }).getLine(info) as TargetDataLine
        }.getOrNull()
        return other ?: AudioSystem.getTargetDataLine(format)
    }
}
