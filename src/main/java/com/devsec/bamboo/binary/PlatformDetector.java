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

    /**
     * Detects the current operating system.
     *
     * @return the detected OS
     * @throws UnsupportedOperationException if the OS is not supported
     */
    public OS detectOS() {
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
     * Detects the current CPU architecture.
     *
     * @return the detected architecture
     * @throws UnsupportedOperationException if the architecture is not supported
     */
    public Arch detectArch() {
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
        return detectOS() == OS.WINDOWS ? "devsec.exe" : "devsec";
    }

    /**
     * Returns the archive extension for the current platform.
     *
     * @return ".zip" for Windows, ".tar.gz" for other platforms
     */
    public String getArchiveExtension() {
        return detectOS() == OS.WINDOWS ? ".zip" : ".tar.gz";
    }

    /**
     * Builds the archive filename for a given version.
     *
     * @param version the DevSec version (e.g., "0.1.1" without 'v' prefix)
     * @return the archive filename (e.g., "devsec_0.1.1_linux_amd64.tar.gz")
     */
    public String getArchiveFilename(String version) {
        OS os = detectOS();
        Arch arch = detectArch();
        String ext = getArchiveExtension();

        return String.format("devsec_%s_%s_%s%s",
                version,
                os.getValue(),
                arch.getValue(),
                ext);
    }
}
