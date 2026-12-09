# S25 S Pen Mod

LSPosed module that remaps the Galaxy S25 Ultra S Pen hover button. The S25 Ultra pen is
EMR-only, so this does not restore Bluetooth Air Actions or a remote shutter; it makes the
button that Samsung still delivers do something useful.

[![Version](https://img.shields.io/badge/version-1.0.13-blue)](https://github.com/rushiranpise/S25SpenMod/releases/latest)
[![Android](https://img.shields.io/badge/Android-13%2B-3DDC84?logo=android&logoColor=white)](https://www.android.com/)
[![LSPosed](https://img.shields.io/badge/LSPosed-API%2082-6C3FC5)](https://github.com/LSPosed/LSPosed)

> [!IMPORTANT]
> This is an experimental, debug-signed APK. It requires LSPosed scoped to **AirCommand only**
> and Samsung's own **Air command** pen-button toggle. Built and tested against the Galaxy S25
> Ultra (SM-S938U1) on One UI 9 / Android 17 with AirCommand 7.9.17. Other One UI builds are
> untested.

## Download

Grab the latest APK from [Releases](https://github.com/rushiranpise/S25SpenMod/releases/latest).

- Package: `io.github.rushiranpise.spenmod`
- Version: `1.0.13` (`versionCode 14`)
- Size: 2,381,270 bytes
- SHA-256: `5B8DDC0F4C30454ACB87F538FE7AAD774758DA7F053408CEC3FC8CC48EC3C771`

## Install

1. Install the APK.
2. Open LSPosed Manager and enable **S25 S Pen Mod**.
3. Enable only the **AirCommand** scope (`com.samsung.android.service.aircommand`).
4. Force-stop Air Command so it reloads with the module, or reboot the phone.
5. Open **S25 S Pen Mod** and grant **Camera** permission if you want the flashlight action.

Samsung must still have its own pen-button path enabled. Turn on **Settings → Advanced features →
S Pen → Air command**; with that off the framework never starts AirCommand and the module cannot
run. For the hold + double-tap gesture Samsung's double-tap shortcut must also be enabled with
any shortcut selected. The module replaces the selected shortcut's action. The status card in the
app shows whether those stock settings look correct.

## Gestures

| Gesture | Default | How it is detected |
| --- | --- | --- |
| Single press | Stock Air Command | AirCommand receives `cause=button_pressed` |
| Double press | Do nothing | Module counts AirCommand button starts |
| Triple press | Do nothing | Module counts AirCommand button starts |
| Quad press | Do nothing | Module counts AirCommand button starts |
| Hold button + double-tap screen | Stock Samsung shortcut | `DoubleTapLaunchService` starts |

Eraser use and pen clicks inside apps never start these services and are left untouched.

Multi-press counting uses the same `cause=button_pressed` starts as a single press. Samsung
refuses to start AirCommand again until **400 ms** have passed since the previous start, so
double/triple/quad presses must be deliberate, roughly half a second apart. While any
multi-press action is configured, the module waits **0.7 s** after the last press before running
the single-press action, so a single press is slightly delayed. Set a multi-press gesture back to
**Do nothing** to remove the delay.

## Dynamic action

Pick **Dynamic** for any gesture to decide the action at press time. The checks run inside
AirCommand, in this order:

1. **App rule** — if the foreground app has a rule, run that rule's action for the gesture that
   fired (single press and hold + double-tap are configured separately).
2. **Camera** — if the foreground app is the configured camera app (Samsung Camera by default),
   send the camera shutter key.
3. **Media** — if a media session is actually playing, send play/pause.
4. **Fallback** — run the fallback action. The default is stock gesture behavior.

Rules are exact package matches and always win over the camera and media checks, so you can
override an app's behavior (for example, make the pen do nothing in a drawing app). Each rule
can override any of the five gestures independently; a gesture left on **Global action** keeps
whatever the main screen says. Add a rule with **Add app rule**, then tap the rule to edit it.
Actions that need extra configuration (launch app, open link) are not offered as rule actions;
use them as the fallback instead.

The foreground check uses AirCommand's `REAL_GET_TASKS` permission. Media playback is read
from active media sessions (`MEDIA_CONTENT_CONTROL`) with `AudioManager.isMusicActive()` as a
fallback. No additional scope or permission is required.

## Actions

- **Core**: stock behavior, do nothing, Dynamic, open Air Command, open S Pen Mod.
- **Camera and notes**: camera shutter, open Camera, record video, new Samsung Notes note.
- **Media and keys**: play/pause, next/previous track, stop, rewind, fast-forward, volume
  up/down/mute, voice assistant, page up/down.
- **Navigation**: Back, Home, Recents, notification shade, quick settings.
- **Screen**: screen off, flashlight, screenshot, brightness up/down, auto-brightness on/off,
  auto-rotate on/off.
- **S Pen tools**: Smart select / AI Select, Screen write, Translate, Magnify, screen recorder.
- **Panels and settings**: Bluetooth on/off, Wi-Fi panel, Bluetooth settings, volume panel,
  media output, open Settings.
- **Shortcuts**: launch an app, open a URL/deep link, AirCommand settings, AirCommand app info.

Camera shutter sends `KEYCODE_CAMERA`; it works while Samsung Camera is in the foreground.
Record video opens the camera's video intent.

The S Pen tool actions start Samsung's own activities and services from AirCommand's UID, which
already holds the required Samsung signature permissions (`ACCESS_FLASH_ANNOTATE_SERVICE`,
`readingglass.START`, `airviewdictionary.START`, `ACCESS_SCREEN_RECORDER_SVC`). Smart select and
Screen write draw their own overlays; the screen recorder may show its own start dialog.

Brightness and auto-rotate write `Settings.System`; AirCommand already holds `WRITE_SETTINGS`.
Bluetooth on/off uses AirCommand's granted `BLUETOOTH_CONNECT` and is best effort on One UI.

The flashlight runs in the module process through the exported provider because AirCommand
does not hold `CAMERA`. Screenshot is best effort: it runs `/system/bin/screencap` under
AirCommand's `READ_FRAME_BUFFER`, then saves through MediaStore with app-storage fallback.

## Build

```powershell
cd module
.\gradlew.bat assembleRelease
```

The release APK is at `module\app\build\outputs\apk\release\app-release.apk`. It is signed with
the local debug certificate so it can be installed directly; use your own release signing
config before distributing it.

## Testing notes

- Change one gesture at a time and test with the screen unlocked. The double-tap path is
  intentionally left to stock while the lock screen is showing.
- For single press, a short press must be released within Samsung's 800 ms window. The module
  consumes it after the framework starts AirCommand.
- Multi-press uses the framework's button starts, which are rate-limited to one every 400 ms.
  Press deliberately and check `SpenMod: button press N` in the log if a count is missed.
- Dynamic decisions are logged in LSPosed under the `SpenMod` tag as `Dynamic: ...`.
- The flashlight needs the module's Camera permission. The screenshot and torch paths are the
  least certain parts on a new One UI build; check LSPosed logs tagged `SpenMod` if either fails.

## License

All rights reserved. The source, documentation, and APK are provided for personal viewing and
evaluation only. Copying, modification, redistribution, mirroring, or republishing any part of
this project is not permitted without written permission. See [LICENSE](LICENSE).
