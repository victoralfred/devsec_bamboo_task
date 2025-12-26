package com.devsec.bamboo.binary;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.devsec.bamboo.exception.BinaryNotFoundException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
/**
 * Manages the DevSec binary - resolution, download, and caching.
 * Implements auto-download functionality from GitHub releases.
 */
@Component
public class DevSecBinaryManager {

    private static final Logger log = LoggerFactory.getLogger(DevSecBinaryManager.class);

    private static final String GITHUB_REPO = "victoralfred/devsec";
    private static final String GITHUB_API_URL = "https://api.github.com/repos/" + GITHUB_REPO + "/releases/latest";
    private static final String GITHUB_RELEASES_URL = "https://github.com/" + GITHUB_REPO + "/releases/download";

    private static final int CONNECT_TIMEOUT = 30000;
    private static final int READ_TIMEOUT = 60000;
    private static final int MAX_RETRIES = 3;

    private final PlatformDetector platformDetector;
    private final Path cacheDirectory;
    // Synchronize downloads per version to prevent race conditions
    private final ConcurrentHashMap<String, ReentrantLock> downloadLocks = new ConcurrentHashMap<>();
    /**
     * Default constructor using user's home directory for cache.
     */
    @Autowired
    public DevSecBinaryManager(PlatformDetector platformDetector) {
        this.platformDetector = platformDetector;
        this.cacheDirectory = Paths.get(System.getProperty("user.home"), ".devsec", "bin");
    }

    /**
     * Constructor for testing with custom cache directory.
     */
    public DevSecBinaryManager(PlatformDetector platformDetector, Path cacheDirectory) {
        this.platformDetector = platformDetector;
        this.cacheDirectory = cacheDirectory;
    }
    /**
     * Resolves the DevSec binary path.
     * Resolution order:
     * 1. Custom path if provided
     * 2. System PATH
     * 3. Cache directory
     * 4. Download from GitHub
     *
     * @param customPath optional custom binary path
     * @param version    version to use ("latest" or specific version like "v0.1.1")
     * @return path to the executable binary
     * @throws BinaryNotFoundException if binary cannot be found or downloaded
     */
    public Path resolveBinary(String customPath, String version) throws BinaryNotFoundException {
        // 1. Check custom path
        if (customPath != null && !customPath.trim().isEmpty()) {
            Path path = Paths.get(customPath);
            if (Files.isExecutable(path)) {
                log.info("Using custom binary path: {}", path);
                return path;
            }
            throw new BinaryNotFoundException(
                    "Binary not found at custom path: " + customPath,
                    "DevSec binary not found at the specified path: " + customPath);
        }

        // 2. Check system PATH
        Path systemBinary = findInSystemPath();
        if (systemBinary != null) {
            log.info("Found DevSec in system PATH: {}", systemBinary);
            return systemBinary;
        }

        // 3. Resolve version and check cache
        String targetVersion = resolveVersion(version);
        Path cachedBinary = getCachedBinaryPath(targetVersion);

        if (Files.isExecutable(cachedBinary)) {
            log.info("Using cached binary: {}", cachedBinary);
            return cachedBinary;
        }

        // 4. Download binary with synchronization to prevent race conditions
        log.info("Downloading DevSec {} ...", targetVersion);
        ReentrantLock lock = downloadLocks.computeIfAbsent(targetVersion, k -> new ReentrantLock());
        lock.lock();
        try {
            // Double-check after acquiring lock (another thread might have downloaded it)
            if (Files.isExecutable(cachedBinary)) {
                log.info("Binary was downloaded by another thread, using: {}", cachedBinary);
                return cachedBinary;
            }
            return downloadBinary(targetVersion);
        } finally {
            lock.unlock();
            // Clean up lock after download completes (keep map size bounded)
            downloadLocks.remove(targetVersion, lock);
        }
    }

    /**
     * Finds the DevSec binary in the system PATH.
     */
    private Path findInSystemPath() {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null || pathEnv.isEmpty()) {
            return null;
        }

        String binaryName = platformDetector.getBinaryName();
        String pathSeparator = File.pathSeparator;

        for (String dir : pathEnv.split(pathSeparator)) {
            Path binary = Paths.get(dir, binaryName);
            if (Files.isExecutable(binary)) {
                return binary;
            }
        }

        return null;
    }

    /**
     * Resolves "latest" to the actual latest version tag.
     */
    private String resolveVersion(String version) throws BinaryNotFoundException {
        if (version == null || version.isEmpty() || version.equalsIgnoreCase("latest")) {
            return getLatestVersion();
        }
        // Ensure version starts with 'v'
        return version.startsWith("v") ? version : "v" + version;
    }

    /**
     * Gets the latest release version from GitHub API.
     */
    private String getLatestVersion() throws BinaryNotFoundException {
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                URL url = new URL(GITHUB_API_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT);
                conn.setReadTimeout(READ_TIMEOUT);
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
                conn.setRequestProperty("User-Agent", "DevSec-Bamboo-Plugin");

                int responseCode = conn.getResponseCode();
                if (responseCode != 200) {
                    throw new IOException("GitHub API returned status: " + responseCode);
                }

                try (InputStream inputStream = conn.getInputStream();
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(inputStream, java.nio.charset.StandardCharsets.UTF_8))) {
                    // Use StringBuilder with initial capacity for better performance
                    StringBuilder response = new StringBuilder(512);
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }

                    JsonObject json = JsonParser.parseString(response.toString()).getAsJsonObject();
                    String tagName = json.get("tag_name").getAsString();
                    log.info("Latest DevSec version: {}", tagName);
                    return tagName;
                }
            } catch (IOException e) {
                log.warn("Attempt {} to get latest version failed: {}", attempt, e.getMessage());
                if (attempt == MAX_RETRIES) {
                    throw new BinaryNotFoundException(
                            "Failed to get latest version from GitHub: " + e.getMessage(),
                            "Could not determine the latest DevSec version. Check your network connection.",
                            e);
                }
            }
        }
        throw new BinaryNotFoundException("Failed to get latest version after retries");
    }

    /**
     * Gets the path where the binary would be cached for a given version.
     */
    private Path getCachedBinaryPath(String version) {
        return cacheDirectory.resolve(version).resolve(platformDetector.getBinaryName());
    }

    /**
     * Downloads the DevSec binary for the specified version.
     */
    private Path downloadBinary(String version) throws BinaryNotFoundException {
        // Remove 'v' prefix for archive filename
        String versionNumber = version.startsWith("v") ? version.substring(1) : version;
        String archiveFilename = platformDetector.getArchiveFilename(versionNumber);
        String downloadUrl = String.format("%s/%s/%s", GITHUB_RELEASES_URL, version, archiveFilename);

        Path versionDir = cacheDirectory.resolve(version);
        Path archivePath = versionDir.resolve(archiveFilename);
        Path binaryPath = versionDir.resolve(platformDetector.getBinaryName());

        try {
            Files.createDirectories(versionDir);

            // Download archive
            log.info("Downloading from: {}", downloadUrl);
            downloadFile(downloadUrl, archivePath);

            // Extract binary
            log.info("Extracting binary...");
            extractBinary(archivePath, versionDir);

            // Set executable permission (Unix)
            if (platformDetector.detectOS() != PlatformDetector.OS.WINDOWS) {
                setExecutablePermission(binaryPath);
            }

            // Clean up archive
            Files.deleteIfExists(archivePath);

            if (!Files.isExecutable(binaryPath)) {
                throw new BinaryNotFoundException("Downloaded binary is not executable: " + binaryPath);
            }

            log.info("DevSec {} installed at: {}", version, binaryPath);
            return binaryPath;

        } catch (IOException e) {
            throw new BinaryNotFoundException(
                    "Failed to download DevSec binary: " + e.getMessage(),
                    "Could not download DevSec. Check your network connection and try again.",
                    e);
        }
    }

    /**
     * Downloads a file from a URL to the target path.
     */
    private void downloadFile(String urlString, Path target) throws IOException {
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                URL url = new URL(urlString);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT);
                conn.setReadTimeout(READ_TIMEOUT);
                conn.setRequestProperty("User-Agent", "DevSec-Bamboo-Plugin");
                conn.setInstanceFollowRedirects(true);

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_MOVED_TEMP
                        || responseCode == HttpURLConnection.HTTP_MOVED_PERM
                        || responseCode == 307 || responseCode == 308) {
                    String newUrl = conn.getHeaderField("Location");
                    conn = (HttpURLConnection) new URL(newUrl).openConnection();
                    conn.setConnectTimeout(CONNECT_TIMEOUT);
                    conn.setReadTimeout(READ_TIMEOUT);
                    responseCode = conn.getResponseCode();
                }

                if (responseCode != 200) {
                    throw new IOException("Download failed with status: " + responseCode);
                }

                try (InputStream in = conn.getInputStream();
                     OutputStream out = Files.newOutputStream(target)) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                }
                return;

            } catch (IOException e) {
                log.warn("Download attempt {} failed: {}", attempt, e.getMessage());
                if (attempt == MAX_RETRIES) {
                    throw e;
                }
            }
        }
    }

    /**
     * Extracts the binary from the archive.
     */
    private void extractBinary(Path archivePath, Path targetDir) throws IOException {
        String archiveName = archivePath.getFileName().toString();

        if (archiveName.endsWith(".tar.gz")) {
            extractTarGz(archivePath, targetDir);
        } else if (archiveName.endsWith(".zip")) {
            extractZip(archivePath, targetDir);
        } else {
            throw new IOException("Unknown archive format: " + archiveName);
        }
    }

    /**
     * Extracts a .tar.gz archive.
     */
    private void extractTarGz(Path archivePath, Path targetDir) throws IOException {
        String binaryName = platformDetector.getBinaryName();

        try (InputStream fileIn = Files.newInputStream(archivePath);
             GZIPInputStream gzipIn = new GZIPInputStream(fileIn);
             org.apache.commons.compress.archivers.tar.TarArchiveInputStream tarIn =
                     new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(gzipIn)) {

            org.apache.commons.compress.archivers.tar.TarArchiveEntry entry;
            while ((entry = tarIn.getNextTarEntry()) != null) {
                String entryName = entry.getName();
                // Look for the binary in the archive (might be in a subdirectory)
                if (entryName.endsWith(binaryName) || entryName.equals(binaryName)) {
                    Path outputPath = targetDir.resolve(binaryName);
                    try (OutputStream out = Files.newOutputStream(outputPath)) {
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = tarIn.read(buffer)) != -1) {
                            out.write(buffer, 0, bytesRead);
                        }
                    }
                    return;
                }
            }
        } catch (NoClassDefFoundError e) {
            // Fallback: use simple tar extraction without commons-compress
            extractTarGzSimple(archivePath, targetDir);
        }
    }

    /**
     * Simple tar.gz extraction fallback using ProcessBuilder.
     */
    private void extractTarGzSimple(Path archivePath, Path targetDir) throws IOException {
        ProcessBuilder pb = new ProcessBuilder("tar", "-xzf",
                archivePath.toAbsolutePath().toString(),
                "-C", targetDir.toAbsolutePath().toString());
        Process process = pb.start();
        try {
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IOException("tar extraction failed with exit code: " + exitCode);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("tar extraction interrupted", e);
        }
    }

    /**
     * Extracts a .zip archive.
     */
    private void extractZip(Path archivePath, Path targetDir) throws IOException {
        String binaryName = platformDetector.getBinaryName();

        try (ZipInputStream zipIn = new ZipInputStream(Files.newInputStream(archivePath))) {
            ZipEntry entry;
            while ((entry = zipIn.getNextEntry()) != null) {
                String entryName = entry.getName();
                if (entryName.endsWith(binaryName) || entryName.equals(binaryName)) {
                    Path outputPath = targetDir.resolve(binaryName);
                    try (OutputStream out = Files.newOutputStream(outputPath)) {
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = zipIn.read(buffer)) != -1) {
                            out.write(buffer, 0, bytesRead);
                        }
                    }
                    return;
                }
            }
        }
    }

    /**
     * Sets executable permission on Unix systems.
     */
    private void setExecutablePermission(Path path) throws IOException {
        try {
            Set<PosixFilePermission> perms = new HashSet<>();
            perms.add(PosixFilePermission.OWNER_READ);
            perms.add(PosixFilePermission.OWNER_WRITE);
            perms.add(PosixFilePermission.OWNER_EXECUTE);
            perms.add(PosixFilePermission.GROUP_READ);
            perms.add(PosixFilePermission.GROUP_EXECUTE);
            perms.add(PosixFilePermission.OTHERS_READ);
            perms.add(PosixFilePermission.OTHERS_EXECUTE);
            Files.setPosixFilePermissions(path, perms);
        } catch (UnsupportedOperationException e) {
            // Not a POSIX file system, ignore
            log.debug("Cannot set POSIX permissions on this file system");
        }
    }

    /**
     * Clears the binary cache.
     * Optimized to delete files in reverse order (deepest first) without sorting overhead.
     */
    public void clearCache() throws IOException {
        if (Files.exists(cacheDirectory)) {
            try (Stream<Path> stream = Files.walk(cacheDirectory)) {
                // Collect paths first, then delete in reverse order
                List<Path> paths = stream.toList();
                // Delete in reverse order (files before directories)
                for (int i = paths.size() - 1; i >= 0; i--) {
                    try {
                        Files.delete(paths.get(i));
                    } catch (IOException e) {
                        log.warn("Failed to delete: {}", paths.get(i), e);
                    }
                }
            }
        }
    }
}
