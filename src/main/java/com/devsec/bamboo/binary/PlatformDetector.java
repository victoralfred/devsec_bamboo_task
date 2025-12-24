package com.devsec.bamboo.binary;

import org.springframework.stereotype.Component;

/**
 * Detects the current operating system and architecture.
 * Used to determine which DevSec binary to download.
 */
@Component
public class PlatformDetector {

    public enum OS {
        LINUX("linux"),
        DARWIN("darwin"),
        WINDOWS("windows");

        private final String value;

        OS(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    public enum Arch {
        AMD64("amd64"),
        ARM64("arm64");

        private final String value;

        Arch(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    // Cache platform detection results (immutable after initialization)
    private final OS cachedOS;
    private final Arch cachedArch;
    private final String cachedBinaryName;
    private final String cachedArchiveExtension;

    public PlatformDetector() {
        // Initialize cached values once
        this.cachedOS = detectOSInternal();
        this.cachedArch = detectArchInternal();
        this.cachedBinaryName = cachedOS == OS.WINDOWS ? "devsec.exe" : "devsec";
        this.cachedArchiveExtension = cachedOS == OS.WINDOWS ? ".zip" : ".tar.gz";
    }

    /**
     * Detects the current operating system.
     *
     * @return the detected OS
     * @throws UnsupportedOperationException if the OS is not supported
     */
    public OS detectOS() {
        return cachedOS;
    }

    /**
     * Detects the current CPU architecture.
     *
     * @return the detected architecture
     * @throws UnsupportedOperationException if the architecture is not supported
     */
    public Arch detectArch() {
        return cachedArch;
    }

    /**
     * Internal method to detect OS (called once during initialization).
     */
    private OS detectOSInternal() {
        String osName = System.getProperty("os.name").toLowerCase();

        if (osName.contains("linux")) {
            return OS.LINUX;
        } else if (osName.contains("mac") || osName.contains("darwin")) {
            return OS.DARWIN;
        } else if (osName.contains("windows")) {
            return OS.WINDOWS;
        }

        throw new UnsupportedOperationException("Unsupported operating system: " + osName);
    }

    /**
     * Internal method to detect architecture (called once during initialization).
     */
    private Arch detectArchInternal() {
        String arch = System.getProperty("os.arch").toLowerCase();

        if (arch.contains("amd64") || arch.contains("x86_64") || arch.equals("x64")) {
            return Arch.AMD64;
        } else if (arch.contains("aarch64") || arch.contains("arm64")) {
            return Arch.ARM64;
        }

        throw new UnsupportedOperationException("Unsupported architecture: " + arch);
    }

    /**
     * Returns the binary name for the current platform.
     *
     * @return "devsec.exe" for Windows, "devsec" for other platforms
     */
    public String getBinaryName() {
        return cachedBinaryName;
    }

    /**
     * Returns the archive extension for the current platform.
     *
     * @return ".zip" for Windows, ".tar.gz" for other platforms
     */
    public String getArchiveExtension() {
        return cachedArchiveExtension;
    }

    /**
     * Builds the archive filename for a given version.
     *
     * @param version the DevSec version (e.g., "0.1.1" without 'v' prefix)
     * @return the archive filename (e.g., "devsec_0.1.1_linux_amd64.tar.gz")
     */
    public String getArchiveFilename(String version) {
        return String.format("devsec_%s_%s_%s%s",
                version,
                cachedOS.getValue(),
                cachedArch.getValue(),
                cachedArchiveExtension);
    }
}
