# Melpo One Touch

One-tap scenes for BRMesh Bluetooth lights (such as the Melpo lights).

Set up scenes once: each light is left alone, turned off, or set to a colour and brightness.
Then put each scene on your home screen as its own icon. Tapping the icon sets the lights and
closes again, with no app to open. This app started as a cut-down copy of
[Melpo Control](https://github.com/plogan26/melpo-control) 2.0, keeping only its light protocol,
transmitter, key listener and colour picker.

## Using it

1. **Setup tab:** tap **Start listening**, then toggle a light from the BRMesh app on another device.
   Tap **Use this key** and **Add these lights**. Name the lights (use **Identify** to tell them apart).
2. **Scenes tab → + New scene:** name it, set each light to Leave / On / Off, pick colours and brightness.
   **Test** tries it; **Save scene** keeps it.
3. **Add to home screen** on a scene puts its icon on the home screen. The icon shows the scene's colours.
   Long-pressing the Melpo One Touch app icon also lists the first four scenes.

## How a scene is sent

The lights are controlled with Bluetooth broadcasts (see `protocol/Fastcon.kt`, ported from
[dennispg/esphome-fastcon](https://github.com/dennispg/esphome-fastcon), MIT License). The lights never
confirm, so each scene is sent twice. If every light gets the same state, it is one broadcast to BRMesh's
"All" group, so they all change at once; otherwise one command per light.

## Building

```
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest     # also renders screenshots to app/build/screenshots/
```
