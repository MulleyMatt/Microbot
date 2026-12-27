package net.runelite.client.plugins.microbot.bossrecorder;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BossRecorderPathsAndLocatorTest
{
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void testSanitizeFolderAndFileToken()
    {
        assertEquals("Kril Tsutsaroth", BossRecorderPaths.sanitizeFolderName("<col=ff0000>K'ril Tsutsaroth</col>"));
        assertEquals("Calvarion", BossRecorderPaths.sanitizeFolderName("Calvar\u2019ion"));
        assertEquals("Doom phase 1 2", BossRecorderPaths.sanitizeFolderName("Doom: phase 1/2\\..."));
        assertEquals("Boss", BossRecorderPaths.sanitizeFolderName(""));
        assertEquals("Boss", BossRecorderPaths.sanitizeFolderName(null));
        assertEquals("Boss", BossRecorderPaths.sanitizeFolderName("  ...  "));
        assertEquals("Boss", BossRecorderPaths.sanitizeFolderName("<>"));

        assertEquals("Kril_Tsutsaroth", BossRecorderPaths.sanitizeFileToken("K'ril Tsutsaroth"));
        assertEquals("Phantom_Muspah", BossRecorderPaths.sanitizeFileToken("Phantom\u00A0Muspah."));
    }

    @Test
    public void testTempFinalNamingCollisionsAndSubfolders() throws IOException
    {
        Path base = tempFolder.newFolder("recordings").toPath();
        LocalDateTime start = LocalDateTime.of(2026, 4, 15, 18, 30, 45);

        Path withSubfolder = BossRecorderPaths.buildTargetDirectory(base, "K'ril Tsutsaroth", true);
        assertEquals(base.resolve("Kril Tsutsaroth"), withSubfolder);
        Files.createDirectories(withSubfolder);

        Path withoutSubfolder = BossRecorderPaths.buildTargetDirectory(base, "K'ril Tsutsaroth", false);
        assertEquals(base, withoutSubfolder);

        Path temp1 = BossRecorderPaths.buildTempFile(withSubfolder, start, "K'ril Tsutsaroth");
        assertEquals(".2026-04-15_18-30-45_Kril_Tsutsaroth.recording.mp4", temp1.getFileName().toString());
        Files.write(temp1, new byte[]{1});

        Path temp2 = BossRecorderPaths.buildTempFile(withSubfolder, start, "K'ril Tsutsaroth");
        assertEquals(".2026-04-15_18-30-45_Kril_Tsutsaroth_2.recording.mp4", temp2.getFileName().toString());

        Path final1 = BossRecorderPaths.buildFinalFile(withSubfolder, start, "K'ril Tsutsaroth", "KILL");
        assertEquals("2026-04-15_18-30-45_Kril_Tsutsaroth_kill.mp4", final1.getFileName().toString());
        Files.write(final1, new byte[]{1});

        Path final2 = BossRecorderPaths.buildFinalFile(withSubfolder, start, "K'ril Tsutsaroth", "KILL");
        assertEquals("2026-04-15_18-30-45_Kril_Tsutsaroth_kill_2.mp4", final2.getFileName().toString());
    }

    @Test
    public void testResolveDefaultAndBaseDirectory()
    {
        Path defaultDir = BossRecorderPaths.resolveDefaultOutputDir();
        assertEquals(BossRecorderPaths.DEFAULT_FOLDER_NAME, defaultDir.getFileName().toString());
        assertEquals("OSRS Boss Recordings", defaultDir.getFileName().toString());

        assertEquals(defaultDir, BossRecorderPaths.resolveBaseDirectory(""));
        assertEquals(defaultDir, BossRecorderPaths.resolveBaseDirectory("   "));
        assertEquals(defaultDir, BossRecorderPaths.resolveBaseDirectory(null));

        Path custom = tempFolder.getRoot().toPath().resolve("custom-out");
        assertEquals(custom, BossRecorderPaths.resolveBaseDirectory(" \"" + custom.toString() + "\" "));
    }

    @Test
    public void testFfmpegLocatorExplicitOverrideAndPathScanning() throws IOException
    {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String exeName = windows ? "ffmpeg.exe" : "ffmpeg";

        File explicitDir = tempFolder.newFolder("explicit");
        File explicitExe = new File(explicitDir, exeName);
        Files.write(explicitExe.toPath(), "fake".getBytes(StandardCharsets.UTF_8));
        explicitExe.setExecutable(true);

        File pathDir = tempFolder.newFolder("path-bin");
        File pathExe = new File(pathDir, exeName);
        Files.write(pathExe.toPath(), "fake".getBytes(StandardCharsets.UTF_8));
        pathExe.setExecutable(true);

        Map<String, String> env = new HashMap<>();
        env.put("PATH", pathDir.getAbsolutePath());
        env.put("LOCALAPPDATA", "");

        FfmpegLocator locator = new FfmpegLocator(
            windows,
            env::get,
            Collections::emptyList,
            Collections.emptyList());

        // Explicit override wins over PATH (even when quoted)
        Optional<Path> foundExplicit = locator.locate("\"" + explicitExe.getAbsolutePath() + "\"");
        assertTrue(foundExplicit.isPresent());
        assertEquals(explicitExe.toPath().toAbsolutePath().normalize(), foundExplicit.get());

        // Blank explicit path falls back to PATH scan
        Optional<Path> foundPath = locator.locate("");
        assertTrue(foundPath.isPresent());
        assertEquals(pathExe.toPath().toAbsolutePath().normalize(), foundPath.get());

        // Invalid explicit path falls back to PATH scan
        Optional<Path> fallbackPath = locator.locate(tempFolder.getRoot().toPath().resolve("missing.exe").toString());
        assertTrue(fallbackPath.isPresent());
        assertEquals(pathExe.toPath().toAbsolutePath().normalize(), fallbackPath.get());

        // Empty PATH and no candidates returns empty
        Map<String, String> emptyEnv = new HashMap<>();
        emptyEnv.put("PATH", "");
        emptyEnv.put("LOCALAPPDATA", "");
        FfmpegLocator emptyLocator = new FfmpegLocator(
            windows,
            emptyEnv::get,
            Collections::emptyList,
            Collections.emptyList());
        assertFalse(emptyLocator.locate("").isPresent());
    }

    @Test
    public void testRegQueryParsingAndVersionAwareSorting()
    {
        String spaceOutput = "HKEY_CURRENT_USER\\Environment\r\n"
            + "    Path    REG_EXPAND_SZ    C:\\tools\\ffmpeg\\bin;%USERPROFILE%\\bin\r\n";
        assertEquals("C:\\tools\\ffmpeg\\bin;%USERPROFILE%\\bin",
            FfmpegLocator.parseRegQueryOutput(spaceOutput, "Path"));

        String tabOutput = "HKEY_LOCAL_MACHINE\\SYSTEM\r\n"
            + "\tPath\tREG_SZ\tC:\\ffmpeg\\bin\r\n";
        assertEquals("C:\\ffmpeg\\bin", FfmpegLocator.parseRegQueryOutput(tabOutput, "Path"));

        assertTrue(FfmpegLocator.compareVersionAwareDescending("ffmpeg-10.0-full", "ffmpeg-9.1-full") < 0);
        assertTrue(FfmpegLocator.compareVersionAwareDescending("ffmpeg-9.1-full", "ffmpeg-10.0-full") > 0);
    }

    @Test
    public void testDefaultOutputPrefersMountedGoogleDriveAndFallsBackToDesktop() throws IOException
    {
        Path mockMyDrive = tempFolder.newFolder("My Drive").toPath();
        Path mockDesktop = tempFolder.newFolder("Desktop").toPath();

        Path preferred = BossRecorderPaths.resolveDefaultOutputDir(
            Collections.singletonList(mockMyDrive),
            () -> mockDesktop);
        assertEquals(mockMyDrive.resolve("OSRS Boss Recordings"), preferred);

        Path missingDrive = tempFolder.getRoot().toPath().resolve("nonexistent-drive");
        Path fallback = BossRecorderPaths.resolveDefaultOutputDir(
            Collections.singletonList(missingDrive),
            () -> mockDesktop);
        assertEquals(mockDesktop.resolve("OSRS Boss Recordings"), fallback);

        assertEquals(BossRecorderPaths.LOCAL_TEMP_FOLDER_NAME,
            BossRecorderPaths.resolveLocalTempDir().getFileName().toString());
    }

    @Test
    public void testTelemetrySidecarPathHelpers()
    {
        Path tempDir = tempFolder.getRoot().toPath().resolve("temp");
        Path videoTemp = tempDir.resolve(".2026-12-27_14-00-00_Maggot_King.recording.mp4");
        assertEquals(
            tempDir.resolve(".2026-12-27_14-00-00_Maggot_King.recording.telemetry.jsonl"),
            BossRecorderPaths.buildTelemetryTempFile(videoTemp));

        Path targetDir = tempFolder.getRoot().toPath().resolve("final");
        Path videoFinal = targetDir.resolve("2026-12-27_14-00-00_Maggot_King_death.mp4");
        assertEquals(
            targetDir.resolve("2026-12-27_14-00-00_Maggot_King_death.telemetry.jsonl"),
            BossRecorderPaths.buildTelemetryFinalFile(videoFinal));

        assertEquals(null, BossRecorderPaths.buildTelemetryTempFile(null));
        assertEquals(null, BossRecorderPaths.buildTelemetryFinalFile(null));
    }
}
