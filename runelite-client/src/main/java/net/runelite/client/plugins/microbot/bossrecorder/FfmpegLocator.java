package net.runelite.client.plugins.microbot.bossrecorder;

import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Discovers the local ffmpeg binary off the client thread.
 * Checks explicit config override, process PATH, live Windows Registry PATH,
 * WinGet Gyan.FFmpeg packages, and standard install locations.
 */
@Slf4j
public final class FfmpegLocator
{
    private static final long REG_QUERY_TIMEOUT_SECONDS = 2L;
    private static final long REG_READER_JOIN_MILLIS = 500L;

    private final boolean windows;
    private final Function<String, String> envGetter;
    private final Supplier<List<String>> registryPathSupplier;
    private final List<Path> fixedCandidatePaths;
    private final boolean allowSystemEnvFallback;

    public FfmpegLocator()
    {
        this(
            isWindowsOs(),
            System::getenv,
            FfmpegLocator::queryWindowsRegistryPaths,
            defaultFixedCandidates(isWindowsOs(), System.getenv()),
            true
        );
    }

    FfmpegLocator(
        boolean windows,
        Function<String, String> envGetter,
        Supplier<List<String>> registryPathSupplier,
        List<Path> fixedCandidatePaths)
    {
        this(windows, envGetter, registryPathSupplier, fixedCandidatePaths, false);
    }

    private FfmpegLocator(
        boolean windows,
        Function<String, String> envGetter,
        Supplier<List<String>> registryPathSupplier,
        List<Path> fixedCandidatePaths,
        boolean allowSystemEnvFallback)
    {
        this.windows = windows;
        this.envGetter = envGetter;
        this.registryPathSupplier = registryPathSupplier;
        this.fixedCandidatePaths = fixedCandidatePaths;
        this.allowSystemEnvFallback = allowSystemEnvFallback;
    }

    public static Optional<Path> locateDefault(String configuredPath)
    {
        return new FfmpegLocator().locate(configuredPath);
    }

    public Optional<Path> locate(String configuredPath)
    {
        String exeName = windows ? "ffmpeg.exe" : "ffmpeg";

        // 1. Explicit config override
        if (configuredPath != null)
        {
            String trimmed = stripQuotes(configuredPath.trim());
            if (!trimmed.isEmpty())
            {
                Path explicit = Paths.get(trimmed);
                if (isUsableExecutable(explicit))
                {
                    return Optional.of(explicit.toAbsolutePath().normalize());
                }
                log.warn("Configured ffmpeg path is not a usable executable: {}", trimmed);
            }
        }

        // 2. Process PATH
        String pathEnv = getEnvIgnoreCase("PATH");
        Optional<Path> fromPath = findInPathString(pathEnv, exeName);
        if (fromPath.isPresent())
        {
            return fromPath;
        }

        // 3. Live Windows Registry PATH (handles WinGet installs added after app launch)
        if (windows)
        {
            List<String> regPaths = registryPathSupplier.get();
            if (regPaths != null)
            {
                for (String regPath : regPaths)
                {
                    Optional<Path> fromReg = findInPathString(regPath, exeName);
                    if (fromReg.isPresent())
                    {
                        return fromReg;
                    }
                }
            }

            // 4. WinGet Gyan.FFmpeg package directories (newest version first)
            String localAppData = envGetter.apply("LOCALAPPDATA");
            if (localAppData != null && !localAppData.trim().isEmpty())
            {
                Optional<Path> fromWinget = findWingetFfmpeg(Paths.get(localAppData.trim()), exeName);
                if (fromWinget.isPresent())
                {
                    return fromWinget;
                }
            }
        }

        // 5. Well-known fallback paths
        if (fixedCandidatePaths != null)
        {
            for (Path candidate : fixedCandidatePaths)
            {
                if (candidate != null && isUsableExecutable(candidate))
                {
                    return Optional.of(candidate.toAbsolutePath().normalize());
                }
            }
        }

        return Optional.empty();
    }

    private Optional<Path> findInPathString(String rawPath, String exeName)
    {
        if (rawPath == null || rawPath.isEmpty())
        {
            return Optional.empty();
        }
        String sep = windows ? ";" : File.pathSeparator;
        String[] parts = rawPath.split(sep);
        for (String part : parts)
        {
            String dir = stripQuotes(part.trim());
            if (dir.isEmpty())
            {
                continue;
            }
            dir = expandWindowsEnvVars(dir);
            try
            {
                Path candidate = Paths.get(dir, exeName);
                if (isUsableExecutable(candidate))
                {
                    return Optional.of(candidate.toAbsolutePath().normalize());
                }
            }
            catch (Exception ignored)
            {
                // Ignore malformed PATH entries.
            }
        }
        return Optional.empty();
    }

    private Optional<Path> findWingetFfmpeg(Path localAppData, String exeName)
    {
        Path packagesDir = localAppData.resolve("Microsoft").resolve("WinGet").resolve("Packages");
        if (!Files.isDirectory(packagesDir))
        {
            return Optional.empty();
        }

        List<Path> packageMatches = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(packagesDir, "Gyan.FFmpeg*"))
        {
            for (Path entry : stream)
            {
                if (Files.isDirectory(entry))
                {
                    packageMatches.add(entry);
                }
            }
        }
        catch (Exception ignored)
        {
            return Optional.empty();
        }

        packageMatches.sort((a, b) -> compareVersionAwareDescending(a.toString(), b.toString()));
        for (Path pkgDir : packageMatches)
        {
            List<Path> subDirs = new ArrayList<>();
            try (DirectoryStream<Path> children = Files.newDirectoryStream(pkgDir))
            {
                for (Path child : children)
                {
                    if (Files.isDirectory(child))
                    {
                        subDirs.add(child);
                    }
                }
            }
            catch (Exception ignored)
            {
                continue;
            }
            subDirs.sort((a, b) -> compareVersionAwareDescending(a.toString(), b.toString()));
            for (Path sub : subDirs)
            {
                Path candidate = sub.resolve("bin").resolve(exeName);
                if (isUsableExecutable(candidate))
                {
                    return Optional.of(candidate.toAbsolutePath().normalize());
                }
            }
            Path direct = pkgDir.resolve("bin").resolve(exeName);
            if (isUsableExecutable(direct))
            {
                return Optional.of(direct.toAbsolutePath().normalize());
            }
        }
        return Optional.empty();
    }

    /**
     * Compares strings descending with embedded numeric segments compared numerically
     * so "10.0" sorts ahead of "9.1".
     */
    static int compareVersionAwareDescending(String a, String b)
    {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length())
        {
            char ca = a.charAt(i);
            char cb = b.charAt(j);
            if (Character.isDigit(ca) && Character.isDigit(cb))
            {
                int startA = i;
                while (i < a.length() && Character.isDigit(a.charAt(i)))
                {
                    i++;
                }
                int startB = j;
                while (j < b.length() && Character.isDigit(b.charAt(j)))
                {
                    j++;
                }
                String numA = stripLeadingZeros(a.substring(startA, i));
                String numB = stripLeadingZeros(b.substring(startB, j));
                if (numA.length() != numB.length())
                {
                    return Integer.compare(numB.length(), numA.length());
                }
                int cmp = numB.compareTo(numA);
                if (cmp != 0)
                {
                    return cmp;
                }
            }
            else
            {
                int cmp = Character.compare(Character.toLowerCase(cb), Character.toLowerCase(ca));
                if (cmp != 0)
                {
                    return cmp;
                }
                i++;
                j++;
            }
        }
        return Integer.compare(b.length() - j, a.length() - i);
    }

    private static String stripLeadingZeros(String digits)
    {
        int idx = 0;
        while (idx < digits.length() - 1 && digits.charAt(idx) == '0')
        {
            idx++;
        }
        return digits.substring(idx);
    }

    private String expandWindowsEnvVars(String input)
    {
        if (!windows || !input.contains("%"))
        {
            return input;
        }
        String result = input;
        int start = result.indexOf('%');
        int safety = 0;
        while (start >= 0 && safety < 10)
        {
            safety++;
            int end = result.indexOf('%', start + 1);
            if (end < 0)
            {
                break;
            }
            String varName = result.substring(start + 1, end);
            String val = getEnvIgnoreCase(varName);
            if (val != null)
            {
                result = result.substring(0, start) + val + result.substring(end + 1);
                start = result.indexOf('%', start + val.length());
            }
            else
            {
                start = result.indexOf('%', end + 1);
            }
        }
        return result;
    }

    private String getEnvIgnoreCase(String name)
    {
        String direct = envGetter.apply(name);
        if (direct != null)
        {
            return direct;
        }
        if (windows && allowSystemEnvFallback)
        {
            String lower = name.toLowerCase(Locale.ROOT);
            for (Map.Entry<String, String> entry : System.getenv().entrySet())
            {
                if (entry.getKey().toLowerCase(Locale.ROOT).equals(lower))
                {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    private boolean isUsableExecutable(Path path)
    {
        try
        {
            return path != null && Files.isRegularFile(path) && Files.isReadable(path)
                && (this.windows || Files.isExecutable(path));
        }
        catch (Exception ignored)
        {
            return false;
        }
    }

    private static String stripQuotes(String value)
    {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\""))
        {
            return value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    private static boolean isWindowsOs()
    {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static List<Path> defaultFixedCandidates(boolean isWindows, Map<String, String> env)
    {
        List<Path> candidates = new ArrayList<>();
        if (isWindows)
        {
            String localAppData = env.get("LOCALAPPDATA");
            if (localAppData != null && !localAppData.trim().isEmpty())
            {
                candidates.add(Paths.get(localAppData.trim(), "Microsoft", "WinGet", "Links", "ffmpeg.exe"));
            }
            candidates.add(Paths.get("C:\\ffmpeg\\bin\\ffmpeg.exe"));
            candidates.add(Paths.get("C:\\ProgramData\\chocolatey\\bin\\ffmpeg.exe"));
            candidates.add(Paths.get("C:\\Program Files\\ffmpeg\\bin\\ffmpeg.exe"));
        }
        else
        {
            candidates.add(Paths.get("/usr/local/bin/ffmpeg"));
            candidates.add(Paths.get("/opt/homebrew/bin/ffmpeg"));
            candidates.add(Paths.get("/usr/bin/ffmpeg"));
        }
        return candidates;
    }

    private static List<String> queryWindowsRegistryPaths()
    {
        List<String> results = new ArrayList<>();
        String[] keys = {
            "HKLM\\SYSTEM\\CurrentControlSet\\Control\\Session Manager\\Environment",
            "HKCU\\Environment"
        };
        for (String key : keys)
        {
            String val = queryRegValue(key, "Path");
            if (val != null && !val.isEmpty())
            {
                results.add(val);
            }
        }
        return results;
    }

    static String parseRegQueryOutput(String output, String valueName)
    {
        if (output == null || output.isEmpty() || valueName == null || valueName.isEmpty())
        {
            return null;
        }
        Pattern pattern = Pattern.compile(
            "^\\s*" + Pattern.quote(valueName) + "\\s+REG_(?:EXPAND_)?SZ\\s+(.*)$",
            Pattern.CASE_INSENSITIVE);
        for (String line : output.split("\\r?\\n"))
        {
            Matcher matcher = pattern.matcher(line);
            if (matcher.matches())
            {
                return matcher.group(1).trim();
            }
        }
        return null;
    }

    private static String queryRegValue(String key, String valueName)
    {
        Process process = null;
        try
        {
            process = new ProcessBuilder("reg", "query", key, "/v", valueName)
                .redirectErrorStream(true)
                .start();
            final Process proc = process;
            StringBuilder output = new StringBuilder();
            Thread readerThread = new Thread(() ->
            {
                try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8)))
                {
                    String line;
                    while ((line = reader.readLine()) != null)
                    {
                        synchronized (output)
                        {
                            if (output.length() < 16384)
                            {
                                output.append(line).append('\n');
                            }
                        }
                    }
                }
                catch (Exception ignored)
                {
                    // Stream closed on exit/timeout.
                }
            }, "boss-recorder-reg-reader");
            readerThread.setDaemon(true);
            readerThread.start();

            boolean finished = process.waitFor(REG_QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished)
            {
                process.destroyForcibly();
                readerThread.join(REG_READER_JOIN_MILLIS);
                return null;
            }
            readerThread.join(REG_READER_JOIN_MILLIS);
            if (process.exitValue() != 0)
            {
                return null;
            }
            synchronized (output)
            {
                return parseRegQueryOutput(output.toString(), valueName);
            }
        }
        catch (Exception ignored)
        {
            if (process != null)
            {
                process.destroyForcibly();
            }
        }
        return null;
    }
}
