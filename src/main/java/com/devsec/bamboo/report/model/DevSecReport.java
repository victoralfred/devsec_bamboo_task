package com.devsec.bamboo.report.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

/**
 * Represents a complete DevSec security scan report.
 */
public class DevSecReport implements Serializable {

    private static final long serialVersionUID = 1L;

    private String version;
    private Date scanTime;
    private List<DevSecFinding> findings;
    private SeveritySummary summary;
    private Set<String> scannersRun;

    public DevSecReport() {
        this.findings = new CopyOnWriteArrayList<>();
        this.scannersRun = Collections.synchronizedSet(new HashSet<>());
        this.scanTime = new Date();
    }

    private DevSecReport(Builder builder) {
        this.version = builder.version;
        this.scanTime = builder.scanTime != null ? builder.scanTime : new Date();
        this.findings = builder.findings != null ? new CopyOnWriteArrayList<>(builder.findings) : new CopyOnWriteArrayList<>();
        this.scannersRun = builder.scannersRun != null ? Collections.synchronizedSet(new HashSet<>(builder.scannersRun)) : Collections.synchronizedSet(new HashSet<>());
        this.summary = SeveritySummary.fromFindings(this.findings);
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public Date getScanTime() {
        return scanTime;
    }

    public void setScanTime(Date scanTime) {
        this.scanTime = scanTime;
    }

    public List<DevSecFinding> getFindings() {
        return Collections.unmodifiableList(findings);
    }

    public void setFindings(List<DevSecFinding> findings) {
        this.findings = findings != null ? new CopyOnWriteArrayList<>(findings) : new CopyOnWriteArrayList<>();
        this.summary = SeveritySummary.fromFindings(this.findings);
        updateScannersFromFindings();
    }

    public SeveritySummary getSummary() {
        if (summary == null) {
            summary = SeveritySummary.fromFindings(findings);
        }
        return summary;
    }

    public Set<String> getScannersRun() {
        return Collections.unmodifiableSet(scannersRun);
    }

    public List<String> getScannersRunList() {
        return new ArrayList<>(scannersRun);
    }

    public void setScannersRun(Set<String> scannersRun) {
        this.scannersRun = scannersRun != null ? Collections.synchronizedSet(new HashSet<>(scannersRun)) : Collections.synchronizedSet(new HashSet<>());
    }

    /**
     * Returns findings filtered by severity.
     */
    public List<DevSecFinding> getFindingsBySeverity(String severity) {
        if (severity == null || severity.isEmpty()) {
            return getFindings();
        }
        return findings.stream()
                .filter(f -> severity.equalsIgnoreCase(f.getSeverity()))
                .collect(Collectors.toList());
    }

    /**
     * Returns findings filtered by scanner.
     */
    public List<DevSecFinding> getFindingsByScanner(String scanner) {
        if (scanner == null || scanner.isEmpty()) {
            return getFindings();
        }
        return findings.stream()
                .filter(f -> scanner.equalsIgnoreCase(f.getScanner()))
                .collect(Collectors.toList());
    }

    /**
     * Returns findings sorted by severity (critical first).
     */
    public List<DevSecFinding> getFindingsSortedBySeverity() {
        return findings.stream()
                .sorted(Comparator.comparingInt(DevSecFinding::getSeverityLevel)
                        .thenComparing(f -> f.getFilePath() != null ? f.getFilePath() : ""))
                .collect(Collectors.toList());
    }

    /**
     * Returns unique findings (deduplicated by content hash).
     * Uses LinkedHashMap to preserve insertion order.
     */
    public List<DevSecFinding> getUniqueFindings() {
        return new ArrayList<>(findings.stream()
                .collect(Collectors.toMap(
                    DevSecFinding::getContentHash,
                    f -> f,
                    (existing, replacement) -> existing,
                    LinkedHashMap::new))
                .values());
    }

    /**
     * Returns unique findings sorted by severity (critical first).
     */
    public List<DevSecFinding> getUniqueFindingsSortedBySeverity() {
        return getUniqueFindings().stream()
                .sorted(Comparator.comparingInt(DevSecFinding::getSeverityLevel)
                        .thenComparing(f -> f.getFilePath() != null ? f.getFilePath() : ""))
                .collect(Collectors.toList());
    }

    /**
     * Returns the count of unique findings.
     */
    public int getUniqueFindingsCount() {
        return getUniqueFindings().size();
    }

    /**
     * Returns a severity summary based on unique findings (deduplicated).
     */
    public SeveritySummary getUniqueSummary() {
        return SeveritySummary.fromFindings(getUniqueFindings());
    }

    /**
     * Returns true if there are any findings.
     */
    public boolean hasFindings() {
        return findings != null && !findings.isEmpty();
    }

    /**
     * Adds a finding to the report.
     * Thread-safe: uses thread-safe collections.
     */
    public void addFinding(DevSecFinding finding) {
        if (finding != null) {
            findings.add(finding);
            // Recalculate summary (CopyOnWriteArrayList makes this safe)
            summary = SeveritySummary.fromFindings(new ArrayList<>(findings));
            if (finding.getScanner() != null) {
                scannersRun.add(finding.getScanner());
            }
        }
    }

    private void updateScannersFromFindings() {
        scannersRun.clear();
        // Create a snapshot to avoid concurrent modification
        List<DevSecFinding> findingsSnapshot = new ArrayList<>(findings);
        for (DevSecFinding finding : findingsSnapshot) {
            if (finding.getScanner() != null) {
                scannersRun.add(finding.getScanner());
            }
        }
    }

    @Override
    public String toString() {
        return "DevSecReport{" +
                "version='" + version + '\'' +
                ", scanTime=" + scanTime +
                ", findingsCount=" + (findings != null ? findings.size() : 0) +
                ", summary=" + summary +
                ", scanners=" + scannersRun +
                '}';
    }

    public static class Builder {
        private String version;
        private Date scanTime;
        private List<DevSecFinding> findings = new ArrayList<>();
        private Set<String> scannersRun = new HashSet<>();

        public Builder version(String version) {
            this.version = version;
            return this;
        }

        public Builder scanTime(Date scanTime) {
            this.scanTime = scanTime;
            return this;
        }

        public Builder findings(List<DevSecFinding> findings) {
            this.findings = findings;
            return this;
        }

        public Builder addFinding(DevSecFinding finding) {
            this.findings.add(finding);
            return this;
        }

        public Builder scannersRun(Set<String> scannersRun) {
            this.scannersRun = scannersRun;
            return this;
        }

        public Builder addScanner(String scanner) {
            this.scannersRun.add(scanner);
            return this;
        }

        public DevSecReport build() {
            return new DevSecReport(this);
        }
    }
}
