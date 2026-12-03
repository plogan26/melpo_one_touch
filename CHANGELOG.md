# Changelog

Each version below is the APK that was installed, and the commit it was built from.
(Open a commit on GitHub to see the code exactly as it was for that version.)

| Version | Commit | Changes |
|---|---|---|
| 2.2 | (see git log) | Scenes reach every light: each light's command is broadcast for at least 0.5 s (was 0.15 s), and a broadcaster's send time now starts when it is actually on the air (on a cold start the first lights barely got sent). |
| 2.1 | 4f51a28 | **Melpo One Touch**: one-tap scenes with home-screen icons. Removed flicker, fade, routines, collections and group controls. |
| — | (this commit) | **Split off as Melpo One Touch**: separate app id `com.melponetouch` and name, so it installs next to Melpo Control. Versions below are the shared history. |
| 2.0 | cbc7cfe | Renamed to **Melpo Control**. Fixed choppy fades (old broadcasts kept repeating). Smoother fade-on/off curve. New **Routines** tab. |
| 1.9 | 042d635 | Named light **collections** (e.g. Basement), usable on every tab. |
| 1.8 | 4625841 | **Fade** tab (on/off and colour-to-colour). Saved custom colours. Remove-all buttons. |
| 1.7 | 50db3f8 | Flicker flashes pick from a **list of colours**. |
| 1.6 | bd2a1df | Control all lights or a chosen subset together. |
| 1.5 | ae7f209 | **Colour wheel**. Removed warm/cool white presets (the lights ignore them). |
| 1.4 | 53df9d8 | White channels use 0–127. Listener shows decoded command bytes. |
| 1.3 | 953fc31 | "On" keeps the light's current colour; "Keep current colour" option. |
| 1.2 | b748c15 | Diagnostics line, broadcast errors shown, longer send-time range. |
| 1.1 | cb8658d | **First version that controls the lights**: send connectable advertisements so the payload lands where the lights expect it. |
| 1.0 | 7d573fd | First build (Arc Flicker): protocol, transmitter, flicker effect. Did not work with the lights. |
