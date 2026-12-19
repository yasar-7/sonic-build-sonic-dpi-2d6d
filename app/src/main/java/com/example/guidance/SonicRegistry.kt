package com.example.guidance

import com.example.ui.SonicDestination

/**
 * Single source of truth for Global Settings Search, Feature Directory,
 * Button Name Reminder, Smart Feature Finder, and Contextual Help.
 *
 * Strictly synchronized with the actual implemented screens, controls,
 * and button labels inside Sonic DPI. Runs 100% offline.
 */
data class SettingHelpSpec(
    val whatItDoes: String,
    val whyNeeded: String,
    val whenEnabled: String,
    val whenDisabled: String,
    val requiredPermission: String,
    val risks: String,
    val howToRestore: String
)

data class RegisteredSetting(
    val id: String,
    val name: String,
    val parentCategory: String,
    val section: String,
    val destination: SonicDestination,
    val exactControlName: String,
    val keywords: List<String>,
    val shortSummary: String,
    val status: String = "Implemented",
    val actionHint: String = "",
    val help: SettingHelpSpec
)

data class FeatureDirectoryItem(
    val id: String,
    val name: String,
    val parentSection: String,
    val location: String,
    val destination: SonicDestination,
    val buttonNames: List<String>,
    val options: List<String>,
    val requiredPermissions: List<String>,
    val explanation: String,
    val steps: List<String>,
    val relatedSettings: List<String>,
    val status: String,
    val keywords: List<String>
)

data class ButtonReminderEntry(
    val buttonLabel: String,
    val moduleName: String,
    val navigationPath: String,
    val destination: SonicDestination,
    val actionDescription: String
)

data class SmartFinderAnswer(
    val feature: FeatureDirectoryItem,
    val score: Int,
    val navPath: String,
    val exactButton: String
)

object SonicRegistry {

    // --- 1. Registered Real Application Settings (Powers Global Settings Search & Contextual Help) ---
    val registeredSettings: List<RegisteredSetting> = listOf(
        RegisteredSetting(
            id = "shizuku_auth",
            name = "Shizuku Authorization",
            parentCategory = "Permission Centre",
            section = "Display Engine",
            destination = SonicDestination.SETTINGS,
            exactControlName = "Shizuku Authorization",
            keywords = listOf("shizuku", "connect shizuku", "authorization", "adb", "wireless debugging", "no root", "shell", "wm density"),
            shortSummary = "Primary no-root engine for running system-wide wm density and wm size commands.",
            status = "Requires Shizuku/ADB",
            help = SettingHelpSpec(
                whatItDoes = "Checks whether Shizuku is installed, running, and authorized for Sonic DPI.",
                whyNeeded = "Android blocks regular apps from changing system-wide display density without root or Shizuku/ADB.",
                whenEnabled = "Gaming Mode, Normal Mode, Quick Settings tiles, and Floating Edge Controller can apply and verify DPI automatically.",
                whenDisabled = "Sonic still reads real display metrics and generates exact copyable adb shell fallback commands.",
                requiredPermission = "Shizuku app started via Wireless Debugging + user authorization grant.",
                risks = "Extreme DPI values (below 240 or above 640) can make UI elements very large or tiny. Always keep original backup.",
                howToRestore = "Tap Emergency Reset or run 'adb shell wm density reset'."
            )
        ),
        RegisteredSetting(
            id = "shizuku_status",
            name = "Shizuku Connection Status",
            parentCategory = "Home Dashboard",
            section = "Telemetry",
            destination = SonicDestination.HOME,
            exactControlName = "Shizuku Ready / Needs Auth / No Shizuku",
            keywords = listOf("shizuku status", "shizuku connection", "shizuku troubleshooting", "disconnected", "binding"),
            shortSummary = "Live status pill showing whether privileged shell execution is currently ready.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Reports actual Shizuku package presence and Binder authorization state.",
                whyNeeded = "Prevents false claims when applying DPI changes.",
                whenEnabled = "Displays green 'Shizuku Ready' badge.",
                whenDisabled = "Shows amber 'Needs Auth' or red 'No Shizuku' with exact ADB fallback command.",
                requiredPermission = "Targeted <queries> visibility for moe.shizuku.privileged.api.",
                risks = "None — read-only inspection.",
                howToRestore = "Tap Refresh icon on Home Dashboard after starting Shizuku."
            )
        ),
        RegisteredSetting(
            id = "shizuku_troubleshooting",
            name = "Shizuku Troubleshooting & ADB Fallback",
            parentCategory = "DPI Manager",
            section = "Recovery",
            destination = SonicDestination.DPI_MANAGER,
            exactControlName = "ADB Cmd",
            keywords = listOf("shizuku troubleshooting", "adb", "fallback", "manual command", "wireless", "connect shizuku"),
            shortSummary = "Generates verified manual ADB commands when Shizuku is unavailable.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Copies the exact 'adb shell wm density <dpi>' command to clipboard.",
                whyNeeded = "Allows changing or resetting DPI from a PC or Wireless Debugging terminal.",
                whenEnabled = "Always available inside DPI Manager and Home status card.",
                whenDisabled = "Not applicable.",
                requiredPermission = "None.",
                risks = "Verify the density value in Safe DPI Preview Studio before executing.",
                howToRestore = "Run 'adb shell wm density reset' (and 'adb shell wm size reset' if resolution was modified)."
            )
        ),
        RegisteredSetting(
            id = "usage_access",
            name = "Usage Access (Game Detection)",
            parentCategory = "Permission Centre",
            section = "Gaming Automation",
            destination = SonicDestination.GAMING,
            exactControlName = "Game-Exit Restoration",
            keywords = listOf("usage access", "game exit", "detect game", "foreground", "automation", "app usage"),
            shortSummary = "Optional legitimate UsageStatsManager access for low-overhead game-exit detection.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Allows Sonic to check foreground activity transitions without Accessibility abuse.",
                whyNeeded = "Enables optional automatic DPI restoration after leaving a game.",
                whenEnabled = "Queries UsageEvents on demand to detect game exit cleanly.",
                whenDisabled = "Use Screen-off Restoration or Manual Restore instead.",
                requiredPermission = "PACKAGE_USAGE_STATS (granted manually in Android Usage Access settings).",
                risks = "Sensitive permission — strictly limited to checking game foreground state.",
                howToRestore = "Toggle OFF in Gaming Automation or revoke in Android Settings → Usage Access."
            )
        ),
        RegisteredSetting(
            id = "screen_off_restore",
            name = "Screen-off Restoration",
            parentCategory = "Gaming Automation",
            section = "Auto Recovery",
            destination = SonicDestination.GAMING,
            exactControlName = "Screen-Off Restoration",
            keywords = listOf("screen off", "screen-off", "sleep", "auto restore", "restoration", "lock screen", "timer"),
            shortSummary = "Automatically restores Normal DPI after the display turns off (default ON).",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Listens to ACTION_SCREEN_OFF / ACTION_SCREEN_ON broadcasts when Gaming Mode is active.",
                whyNeeded = "Ensures your phone returns to comfortable everyday DPI after locking the screen.",
                whenEnabled = "Starts countdown timer when screen turns off and restores baseline DPI.",
                whenDisabled = "Gaming DPI remains active until manually restored.",
                requiredPermission = "None (dynamic BroadcastReceiver, zero wake locks).",
                risks = "Screen turning off does not always mean the game closed.",
                howToRestore = "Enable 'Cancel if screen turns on' or toggle OFF in Gaming Automation."
            )
        ),
        RegisteredSetting(
            id = "screen_off_delay",
            name = "Restoration Delay",
            parentCategory = "Gaming Automation",
            section = "Screen-Off Restoration",
            destination = SonicDestination.GAMING,
            exactControlName = "Custom seconds (3–300) / Set",
            keywords = listOf("delay", "screen off delay", "seconds", "countdown", "timer", "5s", "10s", "15s", "30s", "custom delay"),
            shortSummary = "Preset (5s, 10s, 15s, 30s) or custom (3–300s) countdown before restoring DPI.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Sets how long Sonic waits after screen-off before executing Normal DPI restore.",
                whyNeeded = "Prevents accidental DPI resets during quick notifications or accidental lock presses.",
                whenEnabled = "Default is 10 seconds.",
                whenDisabled = "Only applies when Screen-Off Restoration is ON.",
                requiredPermission = "None.",
                risks = "Very short delays (3–5s) may trigger while momentarily checking another message.",
                howToRestore = "Tap the 10s preset chip to restore default delay."
            )
        ),
        RegisteredSetting(
            id = "screen_on_cancel",
            name = "Screen-on Cancellation",
            parentCategory = "Gaming Automation",
            section = "Screen-Off Restoration",
            destination = SonicDestination.GAMING,
            exactControlName = "Cancel if screen turns on",
            keywords = listOf("screen on", "cancel", "cancellation", "screen off", "resume", "unlock"),
            shortSummary = "Cancels the pending screen-off restore countdown if you wake the screen in time.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Aborts the active restoration coroutine on ACTION_SCREEN_ON.",
                whyNeeded = "Avoids interrupting your game session after brief screen pauses.",
                whenEnabled = "Countdown resets cleanly when waking the device before timer hits zero.",
                whenDisabled = "Timer finishes restoring even if you turn the screen back on.",
                requiredPermission = "None.",
                risks = "None.",
                howToRestore = "Keep toggle ON for safest gaming experience."
            )
        ),
        RegisteredSetting(
            id = "floating_enable",
            name = "Floating Edge Controller (Enable)",
            parentCategory = "Shortcuts & Overlay",
            section = "Floating Controller",
            destination = SonicDestination.SHORTCUTS,
            exactControlName = "Floating Edge Controller",
            keywords = listOf("floating", "floating button", "overlay", "edge controller", "bubble", "mini panel", "draw over"),
            shortSummary = "Optional lightweight draggable edge handle for Gaming / Normal DPI switching (default OFF).",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Displays one minimal WindowManager handle with expandable Gaming / Normal / Hide buttons.",
                whyNeeded = "Fast in-game switching without leaving the current app.",
                whenEnabled = "Starts a lightweight foreground service and renders the handle with zero blur or polling.",
                whenDisabled = "Immediately removes the overlay view and stops the service to save RAM.",
                requiredPermission = "SYSTEM_ALERT_WINDOW (Display over other apps).",
                risks = "Uses a tiny amount of overlay memory while ON; disabled by default for 4 GB RAM efficiency.",
                howToRestore = "Toggle OFF in Shortcuts & Overlay or tap HIDE on the floating panel."
            )
        ),
        RegisteredSetting(
            id = "floating_transparency",
            name = "Floating Controller Transparency",
            parentCategory = "Shortcuts & Overlay",
            section = "Floating Controller",
            destination = SonicDestination.SHORTCUTS,
            exactControlName = "Transparency slider",
            keywords = listOf("floating", "transparency", "alpha", "opacity", "see through", "overlay"),
            shortSummary = "Adjusts floating handle opacity between 35% and 100%.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Controls the alpha value applied to the floating edge handle.",
                whyNeeded = "Keeps the handle unobtrusive during gaming.",
                whenEnabled = "Applied when Floating Edge Controller starts or updates.",
                whenDisabled = "Saved locally while controller is OFF.",
                requiredPermission = "None.",
                risks = "Setting very low opacity (35%) may make the button harder to spot on dark backgrounds.",
                howToRestore = "Slide back to ~88% default."
            )
        ),
        RegisteredSetting(
            id = "floating_size",
            name = "Floating Controller Size & Position",
            parentCategory = "Shortcuts & Overlay",
            section = "Floating Controller",
            destination = SonicDestination.SHORTCUTS,
            exactControlName = "Handle Size slider / Draggable Position",
            keywords = listOf("floating", "floating position", "floating size", "handle size", "drag", "move bubble"),
            shortSummary = "Resize handle (40–64 dp) and drag anywhere along the screen edge.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Sets handle dimensions and lets you reposition it directly via touch drag.",
                whyNeeded = "Avoids covering game fire/map buttons on Realme 8 5G.",
                whenEnabled = "Drag handle directly to desired edge position; size updates on next enable.",
                whenDisabled = "Saved locally in Room settings.",
                requiredPermission = "SYSTEM_ALERT_WINDOW when active.",
                risks = "Avoid placing directly over system gesture edges.",
                howToRestore = "Reset Handle Size slider to 48 dp."
            )
        ),
        RegisteredSetting(
            id = "floating_hide_gaming",
            name = "Hide Floating Controller During Gaming",
            parentCategory = "Shortcuts & Overlay",
            section = "Floating Controller",
            destination = SonicDestination.SHORTCUTS,
            exactControlName = "Hide handle during gaming",
            keywords = listOf("floating", "hide", "hide during gaming", "overlay", "immersive"),
            shortSummary = "Preference to keep the floating handle hidden while Gaming Mode is active.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Stores your preference to reduce visual clutter while playing.",
                whyNeeded = "Prevents accidental touches during competitive matches.",
                whenEnabled = "Marks controller preference to hide during gaming.",
                whenDisabled = "Remains visible when enabled.",
                requiredPermission = "None.",
                risks = "You will use Notification or Quick Settings tiles to switch back.",
                howToRestore = "Toggle OFF in Shortcuts & Overlay."
            )
        ),
        RegisteredSetting(
            id = "notification_controls",
            name = "Notification Controls",
            parentCategory = "Shortcuts & Overlay",
            section = "Notifications",
            destination = SonicDestination.SHORTCUTS,
            exactControlName = "Notification Controls",
            keywords = listOf("notification", "notifications", "shade", "quick action", "post notifications", "status bar"),
            shortSummary = "Shows live DPI inside a compact notification with Gaming ON, Normal DPI, and Reset buttons.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Displays a low-priority persistent action notification for 1-tap switching.",
                whyNeeded = "Allows switching modes without an overlay window.",
                whenEnabled = "Shows Gaming ON, Normal DPI, and Reset actions.",
                whenDisabled = "Dismisses notification cleanly.",
                requiredPermission = "POST_NOTIFICATIONS on Android 13+ (not required on Android 12 and below).",
                risks = "None.",
                howToRestore = "Toggle OFF to dismiss."
            )
        ),
        RegisteredSetting(
            id = "reboot_recovery",
            name = "Reboot Recovery Check",
            parentCategory = "Settings & Permissions",
            section = "Automatic Recovery",
            destination = SonicDestination.SETTINGS,
            exactControlName = "Reboot Recovery Check",
            keywords = listOf("reboot", "boot", "recovery", "restart", "emergency", "restore original", "boot completed"),
            shortSummary = "Checks on boot if Gaming Mode remained active and attempts safe restoration.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Runs BootRecoveryReceiver once on BOOT_COMPLETED.",
                whyNeeded = "Protects against getting stuck on high/small gaming DPI after a crash or reboot.",
                whenEnabled = "Attempts restoration via Shizuku or posts a recovery notification.",
                whenDisabled = "No boot action taken.",
                requiredPermission = "RECEIVE_BOOT_COMPLETED (install-time).",
                risks = "Shizuku typically needs manual restart after reboot unless ADB root/autostart is configured.",
                howToRestore = "Toggle OFF anytime in Settings."
            )
        ),
        RegisteredSetting(
            id = "install_unknown_apps",
            name = "Install Unknown Apps (APK Update Studio)",
            parentCategory = "Permission Centre",
            section = "Update Studio",
            destination = SonicDestination.UPDATE_STUDIO,
            exactControlName = "Install Unknown Apps",
            keywords = listOf("install", "apk", "update", "unknown apps", "package installer", "signature", "in-place update"),
            shortSummary = "Only needed when installing a verified compatible APK update via Update Studio.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Allows handing off a signature-verified APK to the Android Package Installer.",
                whyNeeded = "Required by Android 8+ for in-place APK updates outside an app store.",
                whenEnabled = "Opens system install confirmation — never installs silently.",
                whenDisabled = "APK verification still works; only installer launch is blocked.",
                requiredPermission = "REQUEST_INSTALL_PACKAGES (user toggle in Android Settings).",
                risks = "Sonic blocks mismatched applicationId or SHA-256 signing certificates automatically.",
                howToRestore = "Revoke anytime in Android Settings → Install unknown apps."
            )
        ),
        RegisteredSetting(
            id = "font_typography_notice",
            name = "Font & Typography Scaling (UI Designer)",
            parentCategory = "Developer Studio",
            section = "UI Designer",
            destination = SonicDestination.DEV_STUDIO,
            exactControlName = "UI Designer (Live)",
            keywords = listOf("font", "typography", "text size", "style", "space grotesk", "inter", "jetbrains mono", "theme", "accent", "color", "corner radius", "glass"),
            shortSummary = "Bundled Space Grotesk / Inter / JetBrains Mono fonts plus live accent, radius, opacity, and button style controls.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Uses locally bundled Google Fonts (no internet) and lets you customize card radius, accent colors, glass opacity, and button style live.",
                whyNeeded = "Lets you tune readability and AMOLED aesthetic without rebuilding the APK.",
                whenEnabled = "Changes apply instantly across the entire app via Room UI tokens.",
                whenDisabled = "Default Sonic Cyan AMOLED theme remains active.",
                requiredPermission = "None.",
                risks = "None — presets can be restored with one tap.",
                howToRestore = "Select 'Sonic Cyan AMOLED' preset inside Developer Studio → UI Designer (Live)."
            )
        ),
        RegisteredSetting(
            id = "clear_cache",
            name = "Clear Cache Only",
            parentCategory = "Data Management & Storage",
            section = "Storage",
            destination = SonicDestination.SETTINGS,
            exactControlName = "Clear Cache Only",
            keywords = listOf("cache", "storage", "clean", "space", "ram", "4gb", "free space", "delete cache"),
            shortSummary = "Deletes temporary app cache files without touching your workspace, backups, or profiles.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Removes files strictly under context.cacheDir.",
                whyNeeded = "Frees storage safely on 4 GB RAM / constrained devices.",
                whenEnabled = "Reports exact bytes freed.",
                whenDisabled = "Manual action only.",
                requiredPermission = "None.",
                risks = "Zero risk to profiles, extensions, backups, or workspace files.",
                howToRestore = "Temporary caches regenerate automatically when needed."
            )
        ),
        RegisteredSetting(
            id = "backup_export_restore",
            name = "Backup and Restore Centre",
            parentCategory = "Data Management & Storage",
            section = "Backups",
            destination = SonicDestination.SETTINGS,
            exactControlName = "Open Backup Centre",
            keywords = listOf("backup", "restore", "export", "import", "json", "snapshot", "profiles backup", "original dpi"),
            shortSummary = "Create local snapshots, export/import JSON backups, and selectively restore categories.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Saves DPI profiles, baseline backup, settings, themes, and extension manifests locally or via SAF.",
                whyNeeded = "Protects your configuration before updates or experiments.",
                whenEnabled = "Never overwrites existing data without explicit confirmation.",
                whenDisabled = "Manual action.",
                requiredPermission = "SAF document picker for external export/import only.",
                risks = "Private signing keys and other apps' private data are never included.",
                howToRestore = "Import any previously exported Sonic JSON backup."
            )
        ),
        RegisteredSetting(
            id = "diagnostics_errors",
            name = "Diagnostics & Error History",
            parentCategory = "Settings & Permissions",
            section = "Support",
            destination = SonicDestination.SETTINGS,
            exactControlName = "Open Diagnostics",
            keywords = listOf("diagnostics", "error", "errors", "log", "logs", "history", "crash", "failure", "debug", "troubleshoot"),
            shortSummary = "Local error log recording DPI command, Shizuku, parsing, extension, and APK verification failures.",
            status = "Implemented",
            help = SettingHelpSpec(
                whatItDoes = "Stores failure descriptions, module names, timestamps, and suggested fixes locally in Room.",
                whyNeeded = "Helps diagnose Shizuku disconnections, malformed manifests, or blocked APK updates.",
                whenEnabled = "Records errors locally only — zero automatic uploads, zero private file contents or keys.",
                whenDisabled = "Clear history anytime with confirmation.",
                requiredPermission = "None (SAF picker only when exporting a report).",
                risks = "None.",
                howToRestore = "Export report before clearing if you want to keep logs."
            )
        )
    )

    // --- 2. Complete Feature Directory (All 22 Implemented Modules) ---
    val featureDirectory: List<FeatureDirectoryItem> = listOf(
        FeatureDirectoryItem(
            id = "mod_home", name = "Home Dashboard", parentSection = "Main", location = "Drawer / Bottom Tab → Home",
            destination = SonicDestination.HOME,
            buttonNames = listOf("GAMING MODE", "NORMAL", "RESET", "Refresh Display Metrics", "Copy ADB command"),
            options = listOf("Live DPI", "Smallest Width", "Resolution", "Original Backup", "Shizuku status pill", "Quick Module Tiles"),
            requiredPermissions = listOf("None"),
            explanation = "AMOLED dashboard displaying real display telemetry, active profile, Shizuku state, and 1-tap mode controls.",
            steps = listOf("Open Home tab.", "Check Shizuku status badge.", "Tap GAMING MODE to apply & launch game, NORMAL to restore, or RESET for emergency recovery."),
            relatedSettings = listOf("Shizuku Connection Status"),
            status = "Implemented",
            keywords = listOf("home", "dashboard", "telemetry", "dpi", "current dpi", "normal", "reset")
        ),
        FeatureDirectoryItem(
            id = "mod_dpi_manager", name = "DPI Manager", parentSection = "Display", location = "Drawer / Bottom Tab → DPI",
            destination = SonicDestination.DPI_MANAGER,
            buttonNames = listOf("Apply", "New Profile", "Edit profile", "Duplicate profile", "Delete profile", "Import Profiles", "Export Profiles", "ADB Cmd", "Emergency Reset", "Recapture Baseline"),
            options = listOf("Unlimited local profiles", "Resolution override checkbox (advanced)", "Assign target game"),
            requiredPermissions = listOf("Shizuku/ADB for system-wide wm density"),
            explanation = "Create, edit, duplicate, assign, import, export, and apply unlimited DPI profiles while keeping an untouched baseline.",
            steps = listOf("Open DPI Manager.", "Tap + to create a profile or select an existing card.", "Tap Apply (or ADB Cmd if Shizuku is disconnected).", "Tap Emergency Reset to revert to baseline."),
            relatedSettings = listOf("Shizuku Authorization", "Shizuku Troubleshooting & ADB Fallback"),
            status = "Implemented (Shizuku/ADB required to write system DPI)",
            keywords = listOf("dpi manager", "profile", "profiles", "create profile", "normal dpi", "restore original dpi", "wm density", "resolution")
        ),
        FeatureDirectoryItem(
            id = "mod_gaming_mode", name = "Gaming Mode", parentSection = "Gaming", location = "Home Dashboard / Gaming Automation",
            destination = SonicDestination.HOME,
            buttonNames = listOf("GAMING MODE", "Apply DPI & Launch Game"),
            options = listOf("Auto-verify density after apply", "Optional game launch"),
            requiredPermissions = listOf("Shizuku/ADB for system-wide density change"),
            explanation = "Applies your selected gaming profile, verifies actual DisplayMetrics, and launches your chosen game.",
            steps = listOf("Select a profile in DPI Manager.", "Select a game in Gaming Automation.", "Tap GAMING MODE on Home or Apply DPI & Launch Game."),
            relatedSettings = listOf("Shizuku Authorization"),
            status = "Implemented (Shizuku/ADB required)",
            keywords = listOf("gaming mode", "gaming dpi", "where is gaming dpi", "launch game", "apply gaming")
        ),
        FeatureDirectoryItem(
            id = "mod_gaming_auto", name = "Gaming Automation", parentSection = "Gaming", location = "Drawer → Gaming Automation",
            destination = SonicDestination.GAMING,
            buttonNames = listOf("Apply DPI & Launch Game", "Manual Restore", "Grant Usage"),
            options = listOf("Target game filter & picker", "Game-Exit Restoration toggle"),
            requiredPermissions = listOf("Usage Access (optional for game-exit detection)"),
            explanation = "Links installed launchable games with DPI profiles and optional low-overhead exit restoration.",
            steps = listOf("Open Drawer → Gaming Automation.", "Filter and tap your game to set as TARGET.", "Optionally grant Usage Access and enable Game-Exit Restoration."),
            relatedSettings = listOf("Usage Access (Game Detection)", "Screen-off Restoration"),
            status = "Implemented",
            keywords = listOf("gaming automation", "game exit", "usage access", "pick game", "target game")
        ),
        FeatureDirectoryItem(
            id = "mod_screen_off", name = "Screen-off Restoration", parentSection = "Gaming Automation", location = "Drawer → Gaming Automation",
            destination = SonicDestination.GAMING,
            buttonNames = listOf("Screen-Off Restoration switch", "5s / 10s / 15s / 30s chips", "Set", "Cancel if screen turns on switch"),
            options = listOf("Default ON", "Default 10s delay", "Custom delay 3–300 seconds"),
            requiredPermissions = listOf("None"),
            explanation = "Event-driven BroadcastReceiver countdown that restores normal DPI after the display turns off.",
            steps = listOf("Open Drawer → Gaming Automation.", "Toggle Screen-Off Restoration ON.", "Tap 5s/10s/15s/30s or enter custom seconds and tap Set."),
            relatedSettings = listOf("Screen-off Restoration", "Restoration Delay", "Screen-on Cancellation"),
            status = "Implemented",
            keywords = listOf("screen off", "restoration delay", "how do i change the restoration delay", "countdown", "sleep restore")
        ),
        FeatureDirectoryItem(
            id = "mod_shortcuts", name = "Shortcut Management", parentSection = "Shortcuts", location = "Drawer → Shortcuts & Overlay",
            destination = SonicDestination.SHORTCUTS,
            buttonNames = listOf("Gaming Mode", "Normal Mode", "Pin Emergency Reset Shortcut", "Pin"),
            options = listOf("Pinned home screen shortcuts for Gaming, Normal, Reset, and custom profiles"),
            requiredPermissions = listOf("None (launcher dependent)"),
            explanation = "Pins 1-tap Gaming, Normal, Emergency Reset, and profile shortcuts directly onto your Android home screen.",
            steps = listOf("Open Drawer → Shortcuts & Overlay.", "Scroll to Home Screen Shortcuts.", "Tap Gaming Mode, Normal Mode, Emergency Reset, or Pin beside any profile."),
            relatedSettings = listOf("Notification Controls"),
            status = "Implemented",
            keywords = listOf("shortcut", "home shortcut", "pin", "widget", "quick toggle")
        ),
        FeatureDirectoryItem(
            id = "mod_notifications", name = "Notification Controls", parentSection = "Shortcuts", location = "Drawer → Shortcuts & Overlay",
            destination = SonicDestination.SHORTCUTS,
            buttonNames = listOf("Notification Controls switch", "Gaming ON", "Normal DPI", "Reset"),
            options = listOf("Low-priority persistent action notification showing current DPI"),
            requiredPermissions = listOf("POST_NOTIFICATIONS on Android 13+"),
            explanation = "Provides live DPI display and 1-tap Gaming/Normal/Reset actions directly in the notification shade.",
            steps = listOf("Open Drawer → Shortcuts & Overlay.", "Toggle Notification Controls ON.", "Grant Notification permission if prompted on Android 13+."),
            relatedSettings = listOf("Notification Controls"),
            status = "Implemented",
            keywords = listOf("notification", "notifications", "status bar", "shade controls")
        ),
        FeatureDirectoryItem(
            id = "mod_qs_tiles", name = "Quick Settings Tiles", parentSection = "Shortcuts", location = "Android Quick Settings Shade",
            destination = SonicDestination.SHORTCUTS,
            buttonNames = listOf("Gaming DPI Tile", "Normal DPI Tile"),
            options = listOf("Native TileService showing Shizuku readiness & current DPI"),
            requiredPermissions = listOf("None (Shizuku/ADB for applying DPI)"),
            explanation = "Two native Android Quick Settings tiles registered in the manifest for instant pulldown toggling.",
            steps = listOf("Pull down Android Quick Settings shade twice.", "Tap Edit (pencil icon).", "Drag 'Gaming DPI' and 'Normal DPI' into your active tiles."),
            relatedSettings = listOf("Shizuku Authorization"),
            status = "Implemented",
            keywords = listOf("quick settings", "tile", "tiles", "qs tile", "pulldown")
        ),
        FeatureDirectoryItem(
            id = "mod_floating", name = "Floating Edge Controller", parentSection = "Shortcuts", location = "Drawer → Shortcuts & Overlay",
            destination = SonicDestination.SHORTCUTS,
            buttonNames = listOf("Floating Edge Controller switch", "GAMING", "NORMAL", "HIDE"),
            options = listOf("Default OFF", "Transparency 35–100%", "Handle size 40–64 dp", "Draggable edge position", "Hide during gaming toggle"),
            requiredPermissions = listOf("SYSTEM_ALERT_WINDOW (Display over other apps)"),
            explanation = "Ultra-lightweight draggable WindowManager handle with zero blur, zero continuous animations, and zero polling.",
            steps = listOf("Open Drawer → Shortcuts & Overlay.", "Toggle Floating Edge Controller ON.", "Grant 'Display over other apps' if prompted.", "Drag the circular DPI handle anywhere or tap it to expand GAMING / NORMAL / HIDE."),
            relatedSettings = listOf("Floating Edge Controller (Enable)", "Floating Controller Transparency", "Floating Controller Size & Position"),
            status = "Implemented",
            keywords = listOf("floating", "floating button", "where is the floating button", "overlay", "bubble", "edge")
        ),
        FeatureDirectoryItem(
            id = "mod_safe_preview", name = "Safe DPI Preview", parentSection = "DPI Manager", location = "DPI Manager → Top Card",
            destination = SonicDestination.DPI_MANAGER,
            buttonNames = listOf("Apply <N> DPI", "ADB Cmd"),
            options = listOf("Live density slider 280–640 DPI", "Real-time text, icon & layout scaling ratio preview"),
            requiredPermissions = listOf("None to preview"),
            explanation = "Visualizes how text, icons, and smallest width (sw) scale BEFORE changing any system setting.",
            steps = listOf("Open DPI Manager.", "Drag the Safe DPI Preview Studio slider.", "Inspect scaled sample UI and sw value.", "Tap Apply only when satisfied."),
            relatedSettings = listOf("Shizuku Troubleshooting & ADB Fallback"),
            status = "Implemented",
            keywords = listOf("preview", "safe preview", "scale", "test dpi", "layout scaling")
        ),
        FeatureDirectoryItem(
            id = "mod_recovery", name = "Automatic Recovery", parentSection = "DPI Manager / Settings", location = "Home / DPI Manager / Settings",
            destination = SonicDestination.DPI_MANAGER,
            buttonNames = listOf("RESET", "Emergency Reset", "Recapture Baseline"),
            options = listOf("Original baseline capture", "Last-known-good density", "Reboot Recovery Check toggle"),
            requiredPermissions = listOf("RECEIVE_BOOT_COMPLETED (for optional reboot check)"),
            explanation = "Protects your original device density and provides 1-tap Emergency Reset and optional reboot check.",
            steps = listOf("Tap RESET on Home or Emergency Reset inside DPI Manager.", "If Shizuku is offline, copy the fallback ADB reset command."),
            relatedSettings = listOf("Reboot Recovery Check"),
            status = "Implemented",
            keywords = listOf("recovery", "emergency reset", "restore normal dpi", "where can i restore normal dpi", "backup original")
        ),
        FeatureDirectoryItem(
            id = "mod_file_reader", name = "File Reader", parentSection = "Files", location = "Drawer / Bottom Tab → Files",
            destination = SonicDestination.FILE_READER,
            buttonNames = listOf("Open Device File", "Import", "New File", "New Folder", "Rename", "Delete", "Favorite", "Analyze with Offline AI", "Share File", "Edit", "Save", "Extract All Safely"),
            options = listOf("Search, Sort (Name/Size/Date/Type), Filter (All/Code/Docs/Media/Archives/Android/Favs), Recents"),
            requiredPermissions = listOf("Storage Access Framework (zero broad storage permissions)"),
            explanation = "Format-specific viewers for code/text, Markdown, CSV/TSV tables, native PDF, zoomed/rotated images, audio/video, ZIP/TAR/GZIP archives, OOXML/ODF docs, APK/AAB/DEX, and hex/ASCII dumps.",
            steps = listOf("Open Files tab.", "Tap any workspace file or tap Open Device File to browse phone storage via SAF.", "Use format-specific controls (Edit, Preview, Zoom, Page Prev/Next, Extract)."),
            relatedSettings = listOf("Clear Cache Only"),
            status = "Implemented (7Z & legacy DOC/XLS/PPT use honest best-effort/external notes)",
            keywords = listOf("file reader", "open file", "pdf", "zip", "csv", "so", "open a .so file", "apk viewer", "image", "video", "audio")
        ),
        FeatureDirectoryItem(
            id = "mod_extensions", name = "Reader Extensions", parentSection = "Files", location = "Drawer → Reader Extensions",
            destination = SonicDestination.EXTENSIONS,
            buttonNames = listOf("Import Extension Manifest (.json / .sonicext)", "Install", "Enable/Disable switch", "Remove extension", "Confirm Install"),
            options = listOf("5 built-in declarative packs (GLSL, Extended Config, Pipe Table, RST/ADOC, Firmware/Binary)"),
            requiredPermissions = listOf("None (SAF picker for external manifest)"),
            explanation = "Safe declarative plugin system adding new file extensions using built-in engines with zero APK rebuild and zero dynamic code execution.",
            steps = listOf("Open Drawer → Reader Extensions.", "Tap Install on a built-in pack OR import a .sonicext/.json manifest.", "Confirm installation in the validation dialog.", "New formats open immediately inside File Reader."),
            relatedSettings = listOf("Diagnostics & Error History"),
            status = "Implemented (declarative only; native engines require APK update)",
            keywords = listOf("extension", "extensions", "plugin", "reader extension", "how do i install reader extensions", "sonicext")
        ),
        FeatureDirectoryItem(
            id = "mod_project_explorer", name = "Project Explorer", parentSection = "Developer", location = "Drawer → Project Explorer",
            destination = SonicDestination.PROJECT_EXPLORER,
            buttonNames = listOf("Pick Folder"),
            options = listOf("Editable workspace tree", "SAF external project linking", "Modification history log"),
            requiredPermissions = listOf("SAF OpenDocumentTree for external folders"),
            explanation = "Inspects your actual editable local workspace and linked external Android source projects (clearly separated from read-only compiled APK resources).",
            steps = listOf("Open Drawer → Project Explorer.", "Tap Pick Folder to link an external source folder via SAF, or tap any workspace file to edit it in Developer Studio."),
            relatedSettings = listOf("Backup and Restore Centre"),
            status = "Implemented",
            keywords = listOf("project explorer", "folder tree", "workspace", "source folder", "android project")
        ),
        FeatureDirectoryItem(
            id = "mod_dev_studio", name = "Developer Studio", parentSection = "Developer", location = "Drawer / Bottom Tab → Studio",
            destination = SonicDestination.DEV_STUDIO,
            buttonNames = listOf("Source Editor", "Undo", "Redo", "Format / Check", "Save", "All (Find & Replace)"),
            options = listOf("Multi-file tabs", "JSON pretty-format & validation", "Kotlin brace check", "Edit history recording"),
            requiredPermissions = listOf("None"),
            explanation = "In-app source editor for Kotlin, Java, XML, JSON, Gradle, INI, Markdown, CSV, and text files inside your editable workspace.",
            steps = listOf("Open Studio tab → Source Editor.", "Pick a file tab or open from Project Explorer.", "Edit, run Format / Check, and tap Save (history recorded automatically)."),
            relatedSettings = listOf("Font & Typography Scaling (UI Designer)"),
            status = "Implemented (native code edits require PC/CI APK rebuild)",
            keywords = listOf("developer studio", "source editor", "modify a source file", "how do i modify a source file", "edit code", "kotlin", "json")
        ),
        FeatureDirectoryItem(
            id = "mod_ui_designer", name = "UI Designer", parentSection = "Developer Studio", location = "Studio Tab → UI Designer (Live)",
            destination = SonicDestination.DEV_STUDIO,
            buttonNames = listOf("UI Designer (Live)", "Apply Live Across App"),
            options = listOf("Primary accent color", "Card corner radius (4–28 dp)", "Liquid Glass opacity", "Button style (GRADIENT/SOLID/OUTLINED)", "4 built-in presets"),
            requiredPermissions = listOf("None"),
            explanation = "Data-driven live UI customization applying theme changes instantaneously across the app with NO APK rebuild.",
            steps = listOf("Open Studio tab → UI Designer (Live).", "Adjust color, corner radius, glass opacity, or button style.", "Tap Apply Live Across App."),
            relatedSettings = listOf("Font & Typography Scaling (UI Designer)"),
            status = "Implemented",
            keywords = listOf("ui designer", "theme", "color", "accent", "font", "corner radius", "glass", "customize")
        ),
        FeatureDirectoryItem(
            id = "mod_update_studio", name = "APK Build and Update Studio", parentSection = "System", location = "Drawer → Update Studio",
            destination = SonicDestination.UPDATE_STUDIO,
            buttonNames = listOf("Backup & Check", "Verify APK", "Launch System Installer (In-Place)"),
            options = listOf("Installed app identity & SHA-256 fingerprint", "Local build environment check (RAM/Storage/javac/gradle)", "Validation history"),
            requiredPermissions = listOf("REQUEST_INSTALL_PACKAGES (only when launching verified installer)"),
            explanation = "Verifies candidate APK updates for matching applicationId and signing SHA-256, backs up your workspace ZIP, and hands off safely to Android Package Installer.",
            steps = listOf("Open Drawer → Update Studio.", "Tap Backup & Check to validate workspace & create ZIP backup.", "Build signed APK in Android Studio / CI, then tap Verify APK.", "If COMPATIBLE, tap Launch System Installer (In-Place)."),
            relatedSettings = listOf("Install Unknown Apps (APK Update Studio)"),
            status = "Verification implemented; full Gradle compile requires PC/CI",
            keywords = listOf("update studio", "apk", "build apk", "where can i build an apk", "verify apk", "signature", "in-place")
        ),
        FeatureDirectoryItem(
            id = "mod_offline_ai", name = "SONIC AI File Intelligence", parentSection = "AI", location = "Drawer / Bottom Tab → AI",
            destination = SonicDestination.OFFLINE_AI,
            buttonNames = listOf("Import File", "Export", "Chat / Readable / Models tabs", "Beginner View / Technical View", "Preview Diff", "Save New Copy", "Reject"),
            options = listOf("Magic-byte detection", "ELF .so 32/64-bit header inspector", "Natural language value finder & modifier", "Before/After Diff", "TXT/MD/JSON/CSV/HTML report export", "Honest Local Model Manager"),
            requiredPermissions = listOf("None (SAF picker to import files)"),
            explanation = "100% offline deterministic file understanding, ELF binary parsing, human-readable conversion, safe value modification with diffs, and honest model status.",
            steps = listOf("Open AI tab and tap Import File (or tap Sparkle icon in File Reader).", "Review Beginner or Technical View.", "Ask 'What does this file do?' or 'Change 100 to 200'.", "Select matches, tap Preview Diff, and Save New Copy."),
            relatedSettings = listOf("Diagnostics & Error History"),
            status = "Deterministic parser active; neural GGUF requires native llama.cpp runtime",
            keywords = listOf("ai", "offline ai", "file intelligence", "so file", "elf", "binary", "convert readable", "change value", "diff")
        ),
        FeatureDirectoryItem(
            id = "mod_shizuku", name = "Shizuku Integration", parentSection = "System", location = "Settings → Permission Centre",
            destination = SonicDestination.SETTINGS,
            buttonNames = listOf("Shizuku Authorization"),
            options = listOf("Package & Binder check", "Launches Shizuku app if installed", "ADB shell command fallback"),
            requiredPermissions = listOf("Shizuku app + Wireless Debugging authorization"),
            explanation = "Non-root privileged shell integration executing wm density / wm size commands safely with post-command verification.",
            steps = listOf("Install Shizuku and enable Wireless Debugging in Android Developer Options.", "Start Shizuku service and authorize Sonic DPI.", "Return to Sonic DPI → Settings → Shizuku Authorization to refresh status."),
            relatedSettings = listOf("Shizuku Authorization", "Shizuku Connection Status", "Shizuku Troubleshooting & ADB Fallback"),
            status = "Implemented (requires Shizuku app active)",
            keywords = listOf("shizuku", "connect shizuku", "how do i connect shizuku", "adb", "wireless debugging")
        ),
        FeatureDirectoryItem(
            id = "mod_permissions", name = "Permission Centre", parentSection = "Settings", location = "Drawer → Settings & Permissions",
            destination = SonicDestination.SETTINGS,
            buttonNames = listOf("Permission Health Check", "Shizuku Authorization", "Usage Access", "Display Over Other Apps", "Notifications (Android 13+)", "Install Unknown Apps"),
            options = listOf("Live ON_RESUME recheck", "Transparent 'Not Requested' list"),
            requiredPermissions = listOf("Optional per-feature only"),
            explanation = "Central transparency dashboard explaining every optional permission before opening Android Settings.",
            steps = listOf("Open Drawer → Settings & Permissions.", "Inspect Permission Health Check status pills.", "Tap any needed permission row to open the exact Android Settings screen."),
            relatedSettings = listOf("Shizuku Authorization", "Usage Access (Game Detection)", "Floating Edge Controller (Enable)", "Notification Controls", "Install Unknown Apps (APK Update Studio)"),
            status = "Implemented",
            keywords = listOf("permission", "permissions", "health check", "grant", "settings")
        ),
        FeatureDirectoryItem(
            id = "mod_backup", name = "Backup and Restore", parentSection = "Settings", location = "Settings → Data Management & Storage",
            destination = SonicDestination.SETTINGS,
            buttonNames = listOf("Open Backup Centre", "Export Backup", "Restore", "Clear Cache Only"),
            options = listOf("Named local snapshots", "Selective category restore (Profiles, Baseline, Settings, Themes, Extensions)", "SAF JSON export/import", "Delete snapshot with confirmation"),
            requiredPermissions = listOf("None (SAF only for external export/import)"),
            explanation = "Backs up supported Sonic DPI data locally and externally while protecting workspace files and never claiming private keys are backed up.",
            steps = listOf("Open Settings → Open Backup Centre.", "Tap Create Local Snapshot or Export JSON.", "To restore, select categories and confirm."),
            relatedSettings = listOf("Backup and Restore Centre", "Clear Cache Only"),
            status = "Implemented",
            keywords = listOf("backup", "restore", "export backup", "import backup", "snapshot", "clear cache")
        ),
        FeatureDirectoryItem(
            id = "mod_app_settings", name = "Application Settings", parentSection = "Settings", location = "Drawer → Settings & Permissions",
            destination = SonicDestination.SETTINGS,
            buttonNames = listOf("Global Settings Search", "Feature Directory & Smart Finder", "First-Time Setup Guide", "Diagnostics & Error History", "Reboot Recovery Check"),
            options = listOf("Live search with keyword highlight", "Contextual Help icons", "Setup progress", "Error log export"),
            requiredPermissions = listOf("None"),
            explanation = "Unified offline settings hub containing search, feature directory, smart guidance, contextual help, setup guide, diagnostics, and backups.",
            steps = listOf("Open Drawer → Settings & Permissions.", "Use the search bar at top to find any setting or jump directly to any module."),
            relatedSettings = listOf("Global Settings Search", "Diagnostics & Error History"),
            status = "Implemented",
            keywords = listOf("settings", "search", "help", "guide", "about", "setup")
        )
    )

    // --- 3. Actual Button & Feature Name Reminder Index ---
    val buttonReminders: List<ButtonReminderEntry> = listOf(
        ButtonReminderEntry("GAMING MODE", "Home Dashboard", "Home → Hero Card → GAMING MODE", SonicDestination.HOME, "Applies active gaming DPI, verifies, and launches selected game."),
        ButtonReminderEntry("NORMAL", "Home Dashboard", "Home → Hero Card → NORMAL", SonicDestination.HOME, "Restores original baseline DPI (and resolution if modified)."),
        ButtonReminderEntry("RESET", "Home Dashboard", "Home → Selected Profile Card → RESET", SonicDestination.HOME, "Cancels timers and triggers emergency restore to original DPI."),
        ButtonReminderEntry("Apply <N> DPI", "Safe DPI Preview Studio", "DPI Manager → Safe DPI Preview Studio → Apply", SonicDestination.DPI_MANAGER, "Applies the slider preview density after verifying Shizuku status."),
        ButtonReminderEntry("ADB Cmd", "DPI Manager", "DPI Manager → Safe DPI Preview Studio → ADB Cmd", SonicDestination.DPI_MANAGER, "Copies the manual adb shell wm density command."),
        ButtonReminderEntry("Emergency Reset", "DPI Manager", "DPI Manager → Automatic Recovery & Baseline → Emergency Reset", SonicDestination.DPI_MANAGER, "Restores original device baseline density safely."),
        ButtonReminderEntry("Recapture Baseline", "DPI Manager", "DPI Manager → Automatic Recovery & Baseline → Recapture Baseline", SonicDestination.DPI_MANAGER, "Updates saved original backup to current live DisplayMetrics."),
        ButtonReminderEntry("Apply DPI & Launch Game", "Gaming Automation", "Drawer → Gaming Automation → Apply DPI & Launch Game", SonicDestination.GAMING, "Applies assigned DPI profile and opens target game."),
        ButtonReminderEntry("Manual Restore", "Gaming Automation", "Drawer → Gaming Automation → Game-Exit Restoration → Manual Restore", SonicDestination.GAMING, "Manually restores Normal DPI anytime."),
        ButtonReminderEntry("Pin Emergency Reset Shortcut", "Shortcuts & Overlay", "Drawer → Shortcuts & Overlay → Home Screen Shortcuts", SonicDestination.SHORTCUTS, "Pins a 1-tap reset icon to your launcher."),
        ButtonReminderEntry("Open Device File", "File Reader", "Files → Top Bar → Open Device File", SonicDestination.FILE_READER, "Opens any file from phone storage via Storage Access Framework."),
        ButtonReminderEntry("Analyze with Offline AI", "File Reader / Viewer", "Files → Sparkle icon on any file row", SonicDestination.OFFLINE_AI, "Detects magic bytes, inspects ELF headers, and opens Offline AI."),
        ButtonReminderEntry("Preview Diff", "Sonic Offline AI", "AI → Modification Proposal → Preview Diff", SonicDestination.OFFLINE_AI, "Shows highlighted Before-and-After comparison before saving."),
        ButtonReminderEntry("Save New Copy", "Sonic Offline AI", "AI → Before & After Comparison → Save New Copy", SonicDestination.OFFLINE_AI, "Writes modified copy while preserving original file untouched."),
        ButtonReminderEntry("Apply Live Across App", "UI Designer", "Studio → UI Designer (Live) → Apply Live Across App", SonicDestination.DEV_STUDIO, "Updates app theme tokens instantly without rebuilding APK."),
        ButtonReminderEntry("Confirm Install", "Reader Extensions", "Drawer → Reader Extensions → Import Manifest → Confirm Install", SonicDestination.EXTENSIONS, "Installs validated declarative reader manifest locally."),
        ButtonReminderEntry("Backup & Check", "Update Studio", "Drawer → Update Studio → Backup & Check", SonicDestination.UPDATE_STUDIO, "Validates workspace syntax and creates a backup ZIP."),
        ButtonReminderEntry("Verify APK", "Update Studio", "Drawer → Update Studio → Verify APK", SonicDestination.UPDATE_STUDIO, "Compares applicationId, versionCode, and SHA-256 signature."),
        ButtonReminderEntry("Launch System Installer (In-Place)", "Update Studio", "Drawer → Update Studio → Verified Card → Launch System Installer", SonicDestination.UPDATE_STUDIO, "Opens Android Package Installer for safe in-place upgrade."),
        ButtonReminderEntry("Clear Cache Only", "Settings", "Settings → Data Management & Storage → Clear Cache Only", SonicDestination.SETTINGS, "Clears temporary cache without deleting user workspace files.")
    )

    // --- 4. Search & Smart Feature Finder Matching (100% Offline) ---
    fun searchSettings(query: String): List<RegisteredSetting> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }

        return registeredSettings.mapNotNull { item ->
            val haystack = (
                item.name + " " +
                    item.parentCategory + " " +
                    item.section + " " +
                    item.exactControlName + " " +
                    item.shortSummary + " " +
                    item.keywords.joinToString(" ")
                ).lowercase()

            var score = 0
            if (item.name.lowercase().contains(q)) score += 10
            if (item.keywords.any { it.lowercase() == q }) score += 12
            if (haystack.contains(q)) score += 5
            tokens.forEach { tok ->
                if (item.name.lowercase().contains(tok)) score += 4
                else if (item.keywords.any { it.lowercase().contains(tok) }) score += 3
                else if (haystack.contains(tok)) score += 1
            }
            if (score > 0) item to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    fun smartFindFeatures(query: String): List<SmartFinderAnswer> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return featureDirectory.map {
            SmartFinderAnswer(it, 1, it.location, it.buttonNames.firstOrNull() ?: it.name)
        }
        val cleaned = q
            .replace(Regex("\\b(where|is|the|how|do|i|can|find|to|a|an|my|app|in|for|open|change|set)\\b"), " ")
            .trim()
        val tokens = cleaned.split(Regex("\\s+")).filter { it.length >= 2 }
            .ifEmpty { q.split(Regex("\\s+")).filter { it.isNotBlank() } }

        return featureDirectory.mapNotNull { f ->
            val hay = (
                f.name + " " + f.parentSection + " " + f.location + " " +
                    f.buttonNames.joinToString(" ") + " " +
                    f.explanation + " " + f.keywords.joinToString(" ")
                ).lowercase()
            var score = 0
            if (f.name.lowercase().contains(q)) score += 12
            if (f.keywords.any { q.contains(it.lowercase()) || it.lowercase().contains(q) }) score += 10
            tokens.forEach { tok ->
                if (f.name.lowercase().contains(tok)) score += 5
                else if (f.keywords.any { it.lowercase().contains(tok) }) score += 4
                else if (f.buttonNames.any { it.lowercase().contains(tok) }) score += 4
                else if (hay.contains(tok)) score += 2
            }
            if (score > 0) {
                SmartFinderAnswer(
                    feature = f,
                    score = score,
                    navPath = f.location,
                    exactButton = f.buttonNames.firstOrNull() ?: f.name
                )
            } else null
        }.sortedByDescending { it.score }
    }

    val setupGuideSteps: List<Triple<String, String, SonicDestination>> = listOf(
        Triple("setup_shizuku", "1. Shizuku Authorization — Connect no-root shell engine (or review ADB fallback).", SonicDestination.SETTINGS),
        Triple("setup_baseline", "2. Verify Original DPI Backup — Check captured device baseline density & resolution.", SonicDestination.DPI_MANAGER),
        Triple("setup_gaming_profile", "3. Choose or Create Gaming DPI Profile — Preview safely before applying.", SonicDestination.DPI_MANAGER),
        Triple("setup_normal_recovery", "4. Test Normal DPI Recovery — Know where Emergency Reset and ADB Cmd live.", SonicDestination.HOME),
        Triple("setup_game_detect", "5. Optional Game Detection — Select target game & optional Usage Access.", SonicDestination.GAMING),
        Triple("setup_screen_off", "6. Optional Screen-Off Restoration — Confirm delay (default ON, 10 seconds).", SonicDestination.GAMING),
        Triple("setup_shortcuts", "7. Optional Shortcuts & Overlay — Pin tiles/shortcuts; keep Floating Controller OFF unless needed.", SonicDestination.SHORTCUTS),
        Triple("setup_file_reader", "8. File Reader Access — Open workspace samples or device files via SAF.", SonicDestination.FILE_READER),
        Triple("setup_workspace", "9. Project Workspace Selection — Optionally link an external Android project folder.", SonicDestination.PROJECT_EXPLORER)
    )
}
