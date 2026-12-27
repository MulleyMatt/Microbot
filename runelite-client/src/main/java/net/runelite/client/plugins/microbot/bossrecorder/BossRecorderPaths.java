package net.runelite.client.plugins.microbot.bossrecorder;

import javax.swing.filechooser.FileSystemView;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Pure filesystem path and filename helpers for boss fight MP4 recordings.
 */
public final class BossRecorderPaths
{
    public static final String DEFAULT_FOLDER_NAME = "OSRS Boss Recordings";
    public static final String LOCAL_TEMP_FOLDER_NAME = "microbot-boss-recorder";
    public static final String TEMP_EXTENSION = ".recording.mp4";
    public static final String FINAL_EXTENSION = ".mp4";
    public static final String TELEMETRY_TEMP_EXTENSION = ".recording.telemetry.jsonl";
    public static final String TELEMETRY_FINAL_EXTENSION = ".telemetry.jsonl";

    private static final List<Path> GOOGLE_DRIVE_CANDIDATES = Arrays.asList(
        Paths.get("G:\\My Drive"),
        Paths.get("H:\\My Drive"),
        Paths.get("I:\\My Drive")
    );

    private static final DateTimeFormatter FILE_TIMESTAMP_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ROOT);
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");
    private static final Pattern ILLEGAL_CHARS_PATTERN = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private BossRecorderPaths()
    {
    }

    /**
     * Resolves the local Windows Temp folder used while FFmpeg is actively encoding
     * so cloud-sync apps never touch half-written recordings.
     */
    public static Path resolveLocalTempDir()
    {
        return Paths.get(System.getProperty("java.io.tmpdir", "."), LOCAL_TEMP_FOLDER_NAME);
    }

    /**
     * Resolves Google Drive (G:\, H:\, or I:\My Drive) when mounted, otherwise falls back
     * to the real user Desktop folder (including OneDrive-redirected Desktop on Windows),
     * and appends {@value #DEFAULT_FOLDER_NAME}.
     */
    public static Path resolveDefaultOutputDir()
    {
        return resolveDefaultOutputDir(GOOGLE_DRIVE_CANDIDATES, BossRecorderPaths::findDesktopDirectory);
    }

    static Path resolveDefaultOutputDir(List<Path> googleDriveCandidates, Supplier<Path> desktopFallback)
    {
        if (googleDriveCandidates != null)
        {
            for (Path candidate : googleDriveCandidates)
            {
                try
                {
                    if (candidate != null && Files.isDirectory(candidate))
                    {
                        return candidate.resolve(DEFAULT_FOLDER_NAME);
                    }
                }
                catch (Exception ignored)
                {
                    // Skip inaccessible drive roots cleanly.
                }
            }
        }
        return desktopFallback.get().resolve(DEFAULT_FOLDER_NAME);
    }

    static Path findDesktopDirectory()
    {
        try
        {
            File homeDir = FileSystemView.getFileSystemView().getHomeDirectory();
            if (homeDir != null && homeDir.isDirectory())
            {
                return homeDir.toPath();
            }
        }
        catch (Exception ignored)
        {
            // Fall back to environment variables / user.home below.
        }

        String oneDrive = System.getenv("OneDrive");
        if (oneDrive != null && !oneDrive.trim().isEmpty())
        {
            Path oneDriveDesktop = Paths.get(oneDrive.trim(), "Desktop");
            if (Files.isDirectory(oneDriveDesktop))
            {
                return oneDriveDesktop;
            }
        }

        String userHome = System.getProperty("user.home", ".");
        return Paths.get(userHome, "Desktop");
    }

    public static Path resolveBaseDirectory(String configuredDir)
    {
        if (configuredDir != null)
        {
            String trimmed = configuredDir.trim();
            if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\""))
            {
                trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
            }
            if (!trimmed.isEmpty())
            {
                return Paths.get(trimmed);
            }
        }
        return resolveDefaultOutputDir();
    }

    public static String sanitizeFolderName(String raw)
    {
        if (raw == null)
        {
            return "Boss";
        }
        String cleaned = HTML_TAG_PATTERN.matcher(raw).replaceAll("");
        cleaned = cleaned.replace('\u00A0', ' ');
        cleaned = cleaned.replace("'", "");
        cleaned = cleaned.replace("\u2019", "");
        cleaned = ILLEGAL_CHARS_PATTERN.matcher(cleaned).replaceAll(" ");
        cleaned = WHITESPACE_PATTERN.matcher(cleaned).replaceAll(" ").trim();
        while (cleaned.endsWith(".") || cleaned.endsWith(" "))
        {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        return cleaned.isEmpty() ? "Boss" : cleaned;
    }

    public static String sanitizeFileToken(String raw)
    {
        return sanitizeFolderName(raw).replace(' ', '_');
    }

    public static Path buildTargetDirectory(Path baseDir, String encounterName, boolean organizeBySubfolder)
    {
        if (organizeBySubfolder)
        {
            return baseDir.resolve(sanitizeFolderName(encounterName));
        }
        return baseDir;
    }

    public static Path buildTempFile(Path targetDir, LocalDateTime startTime, String encounterName)
    {
        String stamp = FILE_TIMESTAMP_FORMAT.format(startTime);
        String token = sanitizeFileToken(encounterName);
        String baseName = "." + stamp + "_" + token;
        Path candidate = targetDir.resolve(baseName + TEMP_EXTENSION);
        int suffix = 2;
        while (Files.exists(candidate))
        {
            candidate = targetDir.resolve(baseName + "_" + suffix + TEMP_EXTENSION);
            suffix++;
        }
        return candidate;
    }

    public static Path buildFinalFile(Path targetDir, LocalDateTime startTime, String encounterName, String outcome)
    {
        String stamp = FILE_TIMESTAMP_FORMAT.format(startTime);
        String token = sanitizeFileToken(encounterName);
        String outcomeToken = sanitizeFileToken(outcome == null ? "end" : outcome.toLowerCase(Locale.ROOT));
        String baseName = stamp + "_" + token + "_" + outcomeToken;
        Path candidate = targetDir.resolve(baseName + FINAL_EXTENSION);
        int suffix = 2;
        while (Files.exists(candidate))
        {
            candidate = targetDir.resolve(baseName + "_" + suffix + FINAL_EXTENSION);
            suffix++;
        }
        return candidate;
    }

    public static Path buildTelemetryTempFile(Path videoTempFile)
    {
        return replaceVideoExtension(videoTempFile, TEMP_EXTENSION, TELEMETRY_TEMP_EXTENSION);
    }

    public static Path buildTelemetryFinalFile(Path videoFinalFile)
    {
        return replaceVideoExtension(videoFinalFile, FINAL_EXTENSION, TELEMETRY_FINAL_EXTENSION);
    }

    private static Path replaceVideoExtension(Path videoFile, String oldExt, String newExt)
    {
        if (videoFile == null || videoFile.getFileName() == null)
        {
            return null;
        }
        String fileName = videoFile.getFileName().toString();
        String newName = fileName.endsWith(oldExt)
            ? fileName.substring(0, fileName.length() - oldExt.length()) + newExt
            : fileName + newExt;
        Path parent = videoFile.getParent();
        return parent != null ? parent.resolve(newName) : Paths.get(newName);
    }
}
