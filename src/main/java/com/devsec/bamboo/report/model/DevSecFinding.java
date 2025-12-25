package com.devsec.bamboo.report.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Represents a single security finding from a DevSec scan.
 */
public class DevSecFinding implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String description;
    private String ruleId;
    private String scanner;
    private String severity;
    private String filePath;
    private int startLine;
    private int endLine;
    private int column;

    public DevSecFinding() {
    }

    private DevSecFinding(Builder builder) {
        this.id = builder.id;
        this.title = builder.title;
        this.description = builder.description;
        this.ruleId = builder.ruleId;
        this.scanner = builder.scanner;
        this.severity = builder.severity;
        this.filePath = builder.filePath;
        this.startLine = builder.startLine;
        this.endLine = builder.endLine;
        this.column = builder.column;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public String getScanner() {
        return scanner;
    }

    public void setScanner(String scanner) {
        this.scanner = scanner;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public int getStartLine() {
        return startLine;
    }

    public void setStartLine(int startLine) {
        this.startLine = startLine;
    }

    public int getEndLine() {
        return endLine;
    }

    public void setEndLine(int endLine) {
        this.endLine = endLine;
    }

    public int getColumn() {
        return column;
    }

    public void setColumn(int column) {
        this.column = column;
    }

    /**
     * Returns the location as a formatted string (file:line or file:startLine-endLine).
     */
    public String getLocation() {
        if (filePath == null || filePath.isEmpty()) {
            return "";
        }
        if (startLine <= 0) {
            return filePath;
        }
        if (endLine > 0 && endLine != startLine) {
            return filePath + ":" + startLine + "-" + endLine;
        }
        return filePath + ":" + startLine;
    }

    /**
     * Returns the severity level for sorting (lower = more severe).
     */
    public int getSeverityLevel() {
        if (severity == null) return 5;
        switch (severity.toLowerCase()) {
            case "critical": return 0;
            case "high": return 1;
            case "medium": return 2;
            case "low": return 3;
            case "info": return 4;
            default: return 5;
        }
    }

    /**
     * Generates a content hash for deduplication.
     * Based on: title, description, filePath, startLine, severity
     */
    public String getContentHash() {
        return String.valueOf(Objects.hash(
            title != null ? title.toLowerCase() : "",
            description != null ? description.toLowerCase() : "",
            filePath != null ? filePath.toLowerCase() : "",
            startLine,
            severity != null ? severity.toLowerCase() : ""
        ));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DevSecFinding that = (DevSecFinding) o;
        return Objects.equals(getContentHash(), that.getContentHash());
    }

    @Override
    public int hashCode() {
        return getContentHash().hashCode();
    }

    @Override
    public String toString() {
        return "DevSecFinding{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", severity='" + severity + '\'' +
                ", scanner='" + scanner + '\'' +
                ", location='" + getLocation() + '\'' +
                '}';
    }

    public static class Builder {
        private String id;
        private String title;
        private String description;
        private String ruleId;
        private String scanner;
        private String severity;
        private String filePath;
        private int startLine;
        private int endLine;
        private int column;

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder title(String title) {
            this.title = title;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder ruleId(String ruleId) {
            this.ruleId = ruleId;
            return this;
        }

        public Builder scanner(String scanner) {
            this.scanner = scanner;
            return this;
        }

        public Builder severity(String severity) {
            this.severity = severity;
            return this;
        }

        public Builder filePath(String filePath) {
            this.filePath = filePath;
            return this;
        }

        public Builder startLine(int startLine) {
            this.startLine = startLine;
            return this;
        }

        public Builder endLine(int endLine) {
            this.endLine = endLine;
            return this;
        }

        public Builder column(int column) {
            this.column = column;
            return this;
        }

        public DevSecFinding build() {
            return new DevSecFinding(this);
        }
    }
}
