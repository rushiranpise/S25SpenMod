# Changelog

## 1.0.13

Expanded action catalog.

- Added **S Pen tools**: Smart select / AI Select, Screen write, Translate, Magnify, and
  screen recorder. They start Samsung's own activities and services from AirCommand's UID,
  which already holds the required Samsung signature permissions.
- Added **media keys**: stop, rewind, fast-forward, plus page up / page down and the voice
  assistant.
- Added **system toggles**: Bluetooth on/off, auto-rotate, auto-brightness, and brightness
  up/down.
- Added **panels**: Wi-Fi, Bluetooth settings, volume, and media output.
- Added **camera and notes** shortcuts: record video and a new Samsung Notes note.
- VersionCode 14, versionName 1.0.13.

## 1.0.12

Status diagnostics.

- Renamed the **Setup** card to **Status**.
- The warning now names Samsung's exact setting: **Settings → Advanced features → S Pen →
  Air command**. When that toggle is off, the framework never starts AirCommand and no hook
  can run.
- Split the single-press and hold + double-tap warnings so each names its own toggle.
- VersionCode 13, versionName 1.0.12.

## 1.0.11

- Replaced the camera launcher icon with a diagonal amber-tipped pen.

## 1.0.10

- Removed the "Button, remapped." hero block and subtitle.

## 1.0.9

- Moved **Camera app** and **Fallback** above the app-rule list in the Dynamic card.
- Rule rows now show only the app icon, package label, and **Remove**.

## 1.0.8

- Moved the Status card to the top, directly under the header.

## 1.0.7

Multi-press gestures and full per-app rules.

- Added double press, triple press, and quad press with a 700 ms detection window.
- Per-app rules now cover all five gestures: single press, double press, triple press, quad
  press, and hold + double-tap.
- The rule editor shows every gesture plus **Global action**; the picker includes **Use global
  action**.
- While any multi-press action is configured, single press waits 700 ms so the module can
  count the presses.

## 1.0.6

- Removed the AirCommand info button.

## 1.0.5

- Per-gesture app rules with separate single-press and hold + double-tap actions.
