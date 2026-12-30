# For the version after 9.2.0 (on the branch claude/speaker-dac, not in 9.2.0)

- **Hands-free through a USB DAC with bit-perfect:** the beep (and the "done" sound) goes to the DAC as the DJ's voice does
  (`BeepRules`, `Voice.dacTone`); listening starts once it was heard; the paused song keeps its queue and its place
  (`UsbDirect.songFrames`); the volume isn't read while the app has the phone's sounds muted to listen. PC: bit-perfect's
  hold on the output is lent while the voice or the beep sounds (`MpvEngine.lend`).
- **A speaker's pause, skip and back:** the app now writes down each press that reaches it (Sound lately). Phone: silence
  played Android's way as bit-perfect music starts, so Android gives the buttons to this app. Windows: mpv no longer signs
  up for the media buttons itself. **Open:** the owner's speaker (wired, through a DAC) with bit-perfect off: its Pause
  stopped the sound while the app played on, so it seems to silence itself and send nothing. Not proven: ask whether
  another app's seek bar goes on too.
- Not compiled for the phone or the PC yet, and not tried on a real DAC.
