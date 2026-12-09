package io.github.rushiranpise.spenmod.settings

/**
 * Every action the hook can execute.
 *
 * STOCK means "leave this gesture to Samsung": Air Command for a single press, and the configured
 * S Pen shortcut for hold + double-tap.
 */
enum class SpenAction(
    val id: String,
    val label: String,
    val description: String,
    val needsPackage: Boolean = false,
    val needsUrl: Boolean = false,
) {
    STOCK(
        "stock",
        "Stock behavior",
        "Leave the gesture exactly as Samsung shipped it.",
    ),
    NONE(
        "none",
        "Do nothing",
        "Consume the gesture and suppress the stock action.",
    ),
    DYNAMIC(
        "dynamic",
        "Dynamic",
        "Decide at press time: an app rule, else Camera shutter in Camera, play/pause while " +
            "media is playing, else a fallback action.",
    ),
    AIR_COMMAND(
        "air_command",
        "Open Air Command",
        "Open the Air Command panel, even if the gesture normally does something else.",
    ),
    CAMERA_SHUTTER(
        "camera_shutter",
        "Camera shutter",
        "Send the camera shutter key. Works while Samsung Camera is in the foreground.",
    ),
    OPEN_CAMERA(
        "open_camera",
        "Open Camera",
        "Launch Samsung Camera.",
    ),
    CAMERA_VIDEO(
        "camera_video",
        "Record video",
        "Open Samsung Camera in video mode.",
    ),
    NEW_NOTE(
        "new_note",
        "New note",
        "Start a new note in Samsung Notes.",
    ),
    PLAY_PAUSE(
        "play_pause",
        "Play / pause",
        "Send the media play/pause key to the active media session.",
    ),
    NEXT_TRACK(
        "next_track",
        "Next track",
        "Send the media next key.",
    ),
    PREVIOUS_TRACK(
        "previous_track",
        "Previous track",
        "Send the media previous key.",
    ),
    MEDIA_STOP(
        "media_stop",
        "Stop media",
        "Send the media stop key.",
    ),
    MEDIA_REWIND(
        "media_rewind",
        "Rewind",
        "Send the media rewind key.",
    ),
    MEDIA_FAST_FORWARD(
        "media_fast_forward",
        "Fast-forward",
        "Send the media fast-forward key.",
    ),
    VOLUME_UP(
        "volume_up",
        "Volume up",
        "Send a volume-up key.",
    ),
    VOLUME_DOWN(
        "volume_down",
        "Volume down",
        "Send a volume-down key.",
    ),
    VOLUME_MUTE(
        "volume_mute",
        "Mute",
        "Send the volume-mute key.",
    ),
    BLUETOOTH_TOGGLE(
        "bluetooth_toggle",
        "Bluetooth on/off",
        "Toggle Bluetooth.",
    ),
    AUTO_ROTATE_TOGGLE(
        "auto_rotate_toggle",
        "Auto-rotate on/off",
        "Toggle auto-rotate.",
    ),
    AUTO_BRIGHTNESS_TOGGLE(
        "auto_brightness_toggle",
        "Auto-brightness on/off",
        "Toggle adaptive brightness.",
    ),
    BRIGHTNESS_UP(
        "brightness_up",
        "Brightness up",
        "Increase screen brightness by about 10%.",
    ),
    BRIGHTNESS_DOWN(
        "brightness_down",
        "Brightness down",
        "Decrease screen brightness by about 10%.",
    ),
    BACK(
        "back",
        "Back",
        "Send a Back key.",
    ),
    HOME(
        "home",
        "Home",
        "Send a Home key.",
    ),
    RECENTS(
        "recents",
        "Recents",
        "Open the recent-apps overview.",
    ),
    NOTIFICATIONS(
        "notifications",
        "Notification shade",
        "Expand the notification shade.",
    ),
    QUICK_SETTINGS(
        "quick_settings",
        "Quick settings",
        "Expand the quick-settings panel.",
    ),
    PAGE_UP(
        "page_up",
        "Page up",
        "Send Page Up for slides, readers, or scrolling.",
    ),
    PAGE_DOWN(
        "page_down",
        "Page down",
        "Send Page Down for slides, readers, or scrolling.",
    ),
    VOICE_ASSISTANT(
        "voice_assistant",
        "Voice assistant",
        "Open the default voice assistant.",
    ),
    SCREEN_OFF(
        "screen_off",
        "Turn screen off",
        "Put the display to sleep immediately.",
    ),
    TORCH(
        "torch",
        "Flashlight",
        "Toggle the rear flashlight. The module app needs the Camera permission.",
    ),
    SCREENSHOT(
        "screenshot",
        "Screenshot",
        "Capture the display and save it to Pictures/Screenshots. Best effort.",
    ),
    SMART_SELECT(
        "smart_select",
        "Smart select / AI Select",
        "Open Samsung's selection overlay.",
    ),
    SCREEN_WRITE(
        "screen_write",
        "Screen write",
        "Annotate a screenshot with Samsung's screen writer.",
    ),
    TRANSLATE(
        "translate",
        "Translate",
        "Open Samsung's S Pen translate overlay.",
    ),
    MAGNIFY(
        "magnify",
        "Magnify",
        "Open Samsung's screen magnifier.",
    ),
    SCREEN_RECORD(
        "screen_record",
        "Screen recorder",
        "Start Samsung's screen recorder. It may show its own dialog.",
    ),
    LAUNCH_APP(
        "launch_app",
        "Launch app",
        "Launch an installed app.",
        needsPackage = true,
    ),
    OPEN_URL(
        "open_url",
        "Open link",
        "Open a URL or deep link.",
        needsUrl = true,
    ),
    OPEN_SETTINGS(
        "open_settings",
        "Open Settings",
        "Open the Android Settings app.",
    ),
    WIFI_PANEL(
        "wifi_panel",
        "Wi-Fi panel",
        "Open the Wi-Fi quick-settings panel.",
    ),
    BLUETOOTH_PANEL(
        "bluetooth_panel",
        "Bluetooth panel",
        "Open the Bluetooth quick-settings panel.",
    ),
    VOLUME_PANEL(
        "volume_panel",
        "Volume panel",
        "Open the volume panel.",
    ),
    MEDIA_OUTPUT_PANEL(
        "media_output_panel",
        "Media output",
        "Open the media-output and cast panel.",
    ),
    OPEN_AIRCOMMAND_SETTINGS(
        "open_aircommand_settings",
        "Air Command settings",
        "Open Samsung's S Pen / Air Command double-tap settings.",
    ),
    OPEN_APP_INFO(
        "open_app_info",
        "AirCommand app info",
        "Open the AirCommand app-info page. Useful for force-stopping it after a module update.",
    ),
    OPEN_MODULE(
        "open_module",
        "Open S Pen Mod",
        "Open this module's configuration screen.",
    ),
    ;

    companion object {
        fun fromId(id: String?): SpenAction =
            entries.firstOrNull { it.id == id } ?: STOCK
    }
}
