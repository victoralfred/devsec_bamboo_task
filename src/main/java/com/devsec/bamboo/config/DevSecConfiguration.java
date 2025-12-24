package com.devsec.bamboo.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration model representing user selections from the Bamboo task UI.
 * This class holds all configuration options for the DevSec security pipeline.
 */
public class DevSecConfiguration {

    // Scanner selections
    private boolean gitleaksEnabled;
    private boolean semgrepEnabled;
    private boolean trivyEnabled;
    private boolean osvEnabled;

    // Policy configuration
    private boolean policyEnabled;
    private String failOnSeverity;

    // Compliance configuration
    private boolean complianceEnabled;
    private List<String> complianceFrameworks;

    // Report configuration
    private boolean reportEnabled;
    private String reportFormat;
    private String reportOutput;

    // Execution settings
    private String pipelineTimeout;
    private boolean failFast;

    // Binary settings
    private String devsecVersion;
    private String binaryPath;

    private DevSecConfiguration(Builder builder) {
        this.gitleaksEnabled = builder.gitleaksEnabled;
        this.semgrepEnabled = builder.semgrepEnabled;
        this.trivyEnabled = builder.trivyEnabled;
        this.osvEnabled = builder.osvEnabled;
        this.policyEnabled = builder.policyEnabled;
        this.failOnSeverity = builder.failOnSeverity;
        this.complianceEnabled = builder.complianceEnabled;
        this.complianceFrameworks = builder.complianceFrameworks;
        this.reportEnabled = builder.reportEnabled;
        this.reportFormat = builder.reportFormat;
        this.reportOutput = builder.reportOutput;
        this.pipelineTimeout = builder.pipelineTimeout;
        this.failFast = builder.failFast;
        this.devsecVersion = builder.devsecVersion;
        this.binaryPath = builder.binaryPath;
    }

    public static Builder builder() {
        return new Builder();
    }

    // Getters
    public boolean isGitleaksEnabled() {
        return gitleaksEnabled;
    }

    public boolean isSemgrepEnabled() {
        return semgrepEnabled;
    }

    public boolean isTrivyEnabled() {
        return trivyEnabled;
    }

    public boolean isOsvEnabled() {
        return osvEnabled;
    }

    public boolean isPolicyEnabled() {
        return policyEnabled;
    }

    public String getFailOnSeverity() {
        return failOnSeverity;
    }

    public boolean isComplianceEnabled() {
        return complianceEnabled;
    }

    public List<String> getComplianceFrameworks() {
        return complianceFrameworks;
    }

    public boolean isReportEnabled() {
        return reportEnabled;
    }

    public String getReportFormat() {
        return reportFormat;
    }

    public String getReportOutput() {
        return reportOutput;
    }

    public String getPipelineTimeout() {
        return pipelineTimeout;
    }

    public boolean isFailFast() {
        return failFast;
    }

    public String getDevsecVersion() {
        return devsecVersion;
    }

    public String getBinaryPath() {
        return binaryPath;
    }

    public boolean hasAnyScannerEnabled() {
        return gitleaksEnabled || semgrepEnabled || trivyEnabled || osvEnabled;
    }

    public static class Builder {
        private boolean gitleaksEnabled = true;
        private boolean semgrepEnabled = true;
        private boolean trivyEnabled = true;
        private boolean osvEnabled = false;
        private boolean policyEnabled = true;
        private String failOnSeverity = "high";
        private boolean complianceEnabled = false;
        private List<String> complianceFrameworks = new ArrayList<>();
        private boolean reportEnabled = true;
        private String reportFormat = "markdown";
        private String reportOutput = "security-report.md";
        private String pipelineTimeout = "30m";
        private boolean failFast = true;
        private String devsecVersion = "latest";
        private String binaryPath = "";

        public Builder gitleaksEnabled(boolean enabled) {
            this.gitleaksEnabled = enabled;
            return this;
        }

        public Builder semgrepEnabled(boolean enabled) {
            this.semgrepEnabled = enabled;
            return this;
        }

        public Builder trivyEnabled(boolean enabled) {
            this.trivyEnabled = enabled;
            return this;
        }

        public Builder osvEnabled(boolean enabled) {
            this.osvEnabled = enabled;
            return this;
        }

        public Builder policyEnabled(boolean enabled) {
            this.policyEnabled = enabled;
            return this;
        }

        public Builder failOnSeverity(String severity) {
            this.failOnSeverity = severity;
            return this;
        }

        public Builder complianceEnabled(boolean enabled) {
            this.complianceEnabled = enabled;
            return this;
        }

        public Builder complianceFrameworks(List<String> frameworks) {
            this.complianceFrameworks = frameworks != null ? frameworks : new ArrayList<>();
            return this;
        }

        public Builder reportEnabled(boolean enabled) {
            this.reportEnabled = enabled;
            return this;
        }

        public Builder reportFormat(String format) {
            this.reportFormat = format;
            return this;
        }

        public Builder reportOutput(String output) {
            this.reportOutput = output;
            return this;
        }

        public Builder pipelineTimeout(String timeout) {
            this.pipelineTimeout = timeout;
            return this;
        }

        public Builder failFast(boolean failFast) {
            this.failFast = failFast;
            return this;
        }

        public Builder devsecVersion(String version) {
            this.devsecVersion = version;
            return this;
        }

        public Builder binaryPath(String path) {
            this.binaryPath = path;
            return this;
        }

        public DevSecConfiguration build() {
            return new DevSecConfiguration(this);
        }
    }
}
