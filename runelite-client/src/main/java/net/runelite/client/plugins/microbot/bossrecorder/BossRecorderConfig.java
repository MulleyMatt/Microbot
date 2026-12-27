package net.runelite.client.plugins.microbot.bossrecorder;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;

@ConfigGroup(BossRecorderConfig.GROUP)
public interface BossRecorderConfig extends Config
{
    String GROUP = "bossrecorder";

    @ConfigSection(
        name = "Output & FFmpeg",
        description = "Where MP4 recordings are saved and which FFmpeg binary is used",
        position = 0
    )
    String outputSection = "outputSection";

    @ConfigSection(
        name = "Capture & Buffer",
        description = "Frame rate, resolution, quality, pre-roll buffer, and tail timing",
        position = 1
    )
    String captureSection = "captureSection";

    @ConfigSection(
        name = "Boss Detection & Filters",
        description = "Split mode, skilling boss opt-in, and custom include/exclude lists",
        position = 2
    )
    String detectionSection = "detectionSection";

    @ConfigSection(
        name = "Privacy & Visuals",
        description = "Frame-level redaction, cursor drawing, badge, and notifications",
        position = 3
    )
    String privacyVisualSection = "privacyVisualSection";

    // --- Output & FFmpeg ---

    @ConfigItem(
        keyName = "outputDirectory",
        name = "Output directory",
        description = "Base folder for MP4 files. Leave empty to use Google Drive (G:\\My Drive\\OSRS Boss Recordings) when mounted, or Desktop\\OSRS Boss Recordings.",
        section = outputSection,
        position = 0
    )
    default String outputDirectory()
    {
        return "";
    }

    @ConfigItem(
        keyName = "organizeByBossSubfolder",
        name = "Subfolder per boss",
        description = "Save each encounter inside its own subfolder under the output directory.",
        section = outputSection,
        position = 1
    )
    default boolean organizeByBossSubfolder()
    {
        return true;
    }

    @ConfigItem(
        keyName = "ffmpegPath",
        name = "FFmpeg path",
        description = "Full path to ffmpeg.exe. Leave empty to auto-detect from PATH, Registry, or WinGet.",
        section = outputSection,
        position = 2
    )
    default String ffmpegPath()
    {
        return "";
    }

    // --- Capture & Buffer ---

    @Range(min = 5, max = 30)
    @ConfigItem(
        keyName = "targetFps",
        name = "Target FPS",
        description = "Frames per second encoded into the MP4 file.",
        section = captureSection,
        position = 0
    )
    default int targetFps()
    {
        return 15;
    }

    @Range(min = 640, max = 2560)
    @ConfigItem(
        keyName = "maxVideoWidth",
        name = "Max video width",
        description = "Downscale wider frames proportionally while keeping even dimensions.",
        section = captureSection,
        position = 1
    )
    default int maxVideoWidth()
    {
        return 1280;
    }

    @Range(min = 16, max = 32)
    @ConfigItem(
        keyName = "crfQuality",
        name = "Quality (CRF)",
        description = "libx264 CRF quality factor (lower values give higher quality and larger files).",
        section = captureSection,
        position = 2
    )
    default int crfQuality()
    {
        return 23;
    }

    @Range(min = 0, max = 10)
    @ConfigItem(
        keyName = "preRollBufferSeconds",
        name = "Pre-roll buffer (s)",
        description = "Rolling buffer kept while inside a boss arena so the opening tick is captured.",
        section = captureSection,
        position = 3
    )
    default int preRollBufferSeconds()
    {
        return 4;
    }

    @Range(min = 1, max = 20)
    @ConfigItem(
        keyName = "postFightTailSeconds",
        name = "Post-fight tail (s)",
        description = "Seconds kept after a kill or death to capture loot, messages, and animations.",
        section = captureSection,
        position = 4
    )
    default int postFightTailSeconds()
    {
        return 5;
    }

    @Range(min = 5, max = 60)
    @ConfigItem(
        keyName = "outOfCombatTimeoutSeconds",
        name = "Out-of-combat timeout (s)",
        description = "Stop recording if no boss combat happens for this many seconds.",
        section = captureSection,
        position = 5
    )
    default int outOfCombatTimeoutSeconds()
    {
        return 15;
    }

    @Range(min = 0, max = 30)
    @ConfigItem(
        keyName = "minRecordingSeconds",
        name = "Minimum clip length (s)",
        description = "Discard aborted non-kill/non-death clips shorter than this duration.",
        section = captureSection,
        position = 6
    )
    default int minRecordingSeconds()
    {
        return 4;
    }

    // --- Boss Detection & Filters ---

    @ConfigItem(
        keyName = "recordMode",
        name = "Split mode",
        description = "How recordings split across back-to-back kills, raids, and wave encounters.",
        section = detectionSection,
        position = 0
    )
    default RecordingSplitMode recordMode()
    {
        return RecordingSplitMode.PER_KILL_AND_CONTINUOUS_RAIDS;
    }

    @ConfigItem(
        keyName = "includeSkillingBosses",
        name = "Include skilling bosses",
        description = "Auto-record Wintertodt, Tempoross, and Zalcano.",
        section = detectionSection,
        position = 1
    )
    default boolean includeSkillingBosses()
    {
        return false;
    }

    @ConfigItem(
        keyName = "customIncludeNpcs",
        name = "Custom include NPCs",
        description = "Comma-separated NPC or boss names to also auto-record (for example: Tormented Demon).",
        section = detectionSection,
        position = 2
    )
    default String customIncludeNpcs()
    {
        return "";
    }

    @ConfigItem(
        keyName = "customExcludeNpcs",
        name = "Custom exclude NPCs",
        description = "Comma-separated boss or encounter names to never auto-record. Overrides built-in and include lists.",
        section = detectionSection,
        position = 3
    )
    default String customExcludeNpcs()
    {
        return "";
    }

    // --- Privacy & Visuals ---

    @ConfigItem(
        keyName = "hideRsnAndPrivateChat",
        name = "Hide RSN & private chat",
        description = "Mask chat input RSN, split private chat, and PM/RSN chat lines on recorded frames only.",
        section = privacyVisualSection,
        position = 0
    )
    default boolean hideRsnAndPrivateChat()
    {
        return true;
    }

    @ConfigItem(
        keyName = "drawMouseCursor",
        name = "Draw mouse cursor",
        description = "Draw a subtle cursor dot and left/right click ripple onto recorded frames.",
        section = privacyVisualSection,
        position = 1
    )
    default boolean drawMouseCursor()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showStatusBadge",
        name = "Show REC status badge",
        description = "Display a small REC/ARMED badge in the top-left corner while active.",
        section = privacyVisualSection,
        position = 2
    )
    default boolean showStatusBadge()
    {
        return false;
    }

    @ConfigItem(
        keyName = "manualToggleHotkey",
        name = "Manual record hotkey",
        description = "Optional hotkey to manually start or stop recording.",
        section = privacyVisualSection,
        position = 3
    )
    default Keybind manualToggleHotkey()
    {
        return Keybind.NOT_SET;
    }

    @ConfigItem(
        keyName = "chatNotifications",
        name = "Chat notifications",
        description = "Print short status lines in game chat when a recording starts, saves, or fails.",
        section = privacyVisualSection,
        position = 4
    )
    default boolean chatNotifications()
    {
        return true;
    }

    @ConfigItem(
        keyName = "writeTelemetrySidecar",
        name = "Write telemetry sidecar",
        description = "Save a zero-PII .telemetry.jsonl file next to each MP4 with exact tick HP, prayers, gear IDs, projectiles, spotanims, and sound IDs for video analysis.",
        section = privacyVisualSection,
        position = 5
    )
    default boolean writeTelemetrySidecar()
    {
        return true;
    }
}
