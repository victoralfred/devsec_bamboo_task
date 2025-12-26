package com.devsec.bamboo.report.parser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.devsec.bamboo.report.model.DevSecFinding;
import com.devsec.bamboo.report.model.DevSecReport;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Parser for DevSec CLI report output.
 * Supports JSON and SARIF 2.1.0 formats.
 */
@Component
public class DevSecReportParser {

    private static final DateTimeFormatter RFC3339_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(java.time.ZoneId.of("UTC"));

    public DevSecReportParser() {
        // Constructor kept for dependency injection compatibility
    }

    /**
     * Parses a report file based on the specified format.
     * Optimized to handle large files efficiently.
     */
    public DevSecReport parseFromFile(Path reportPath, String format) throws IOException {
        // For very large files, consider streaming, but for typical reports this is acceptable
        // Files.readString is efficient for files up to a few MB
        String content = Files.readString(reportPath);

        if (format == null || format.isEmpty()) {
            format = detectFormat(content);
        }

        switch (format.toLowerCase()) {
            case "sarif":
                return parseSarif(content);
            case "json":
                return parseJson(content);
            case "markdown":
            case "text":
                // Markdown and text formats are not machine-parsable
                // Return null to indicate no parseable report
                return null;
            default:
                // Try to auto-detect JSON or SARIF
                return parseJson(content);
        }
    }

    /**
     * Parses DevSec JSON format output.
     *
     * Supports two formats:
     * 1. Structured report format:
     * {
     *   "timestamp": "2024-12-24T10:00:00Z",
     *   "findings": [...],
     *   "summary": {...}
     * }
     *
     * 2. Direct array format (from scan commands):
     * [
     *   { "id": "...", "title": "...", ... },
     *   ...
     * ]
     */
    public DevSecReport parseJson(String content) {
        DevSecReport.Builder reportBuilder = DevSecReport.builder();
        Set<String> scanners = new HashSet<>();

        try {
            JsonElement rootElement = JsonParser.parseString(content);

            // Check if it's an array (direct scan output) or object (structured report)
            if (rootElement.isJsonArray()) {
                // Direct array format - list of findings
                JsonArray findingsArray = rootElement.getAsJsonArray();
                reportBuilder.scanTime(new Date());

                for (JsonElement element : findingsArray) {
                    JsonObject findingObj = element.getAsJsonObject();
                    DevSecFinding finding = parseJsonFinding(findingObj);
                    reportBuilder.addFinding(finding);
                    if (finding.getScanner() != null) {
                        scanners.add(finding.getScanner());
                    }
                }
            } else if (rootElement.isJsonObject()) {
                // Structured report format
                JsonObject root = rootElement.getAsJsonObject();

                // Parse timestamp
                if (root.has("timestamp")) {
                    try {
                        String timestampStr = root.get("timestamp").getAsString();
                        Instant instant = Instant.from(RFC3339_FORMATTER.parse(timestampStr));
                        reportBuilder.scanTime(Date.from(instant));
                    } catch (DateTimeParseException e) {
                        reportBuilder.scanTime(new Date());
                    }
                } else {
                    reportBuilder.scanTime(new Date());
                }

                // Parse findings
                if (root.has("findings")) {
                    JsonArray findingsArray = root.getAsJsonArray("findings");
                    for (JsonElement element : findingsArray) {
                        JsonObject findingObj = element.getAsJsonObject();
                        DevSecFinding finding = parseJsonFinding(findingObj);
                        reportBuilder.addFinding(finding);
                        if (finding.getScanner() != null) {
                            scanners.add(finding.getScanner());
                        }
                    }
                }
            }

            reportBuilder.scannersRun(scanners);

        } catch (Exception e) {
            // Return empty report on parse error
            return DevSecReport.builder().scanTime(new Date()).build();
        }

        return reportBuilder.build();
    }

    /**
     * Parses SARIF 2.1.0 format output.
     *
     * SARIF structure:
     * {
     *   "$schema": "...",
     *   "version": "2.1.0",
     *   "runs": [
     *     {
     *       "tool": { "driver": { "name": "gitleaks" } },
     *       "results": [
     *         {
     *           "ruleId": "generic-api-key",
     *           "level": "error",
     *           "message": { "text": "Secret detected" },
     *           "locations": [
     *             {
     *               "physicalLocation": {
     *                 "artifactLocation": { "uri": "config.json" },
     *                 "region": { "startLine": 10, "endLine": 10 }
     *               }
     *             }
     *           ]
     *         }
     *       ]
     *     }
     *   ]
     * }
     */
    public DevSecReport parseSarif(String content) {
        DevSecReport.Builder reportBuilder = DevSecReport.builder();
        Set<String> scanners = new HashSet<>();
        int findingCounter = 0;

        try {
            JsonObject root = JsonParser.parseString(content).getAsJsonObject();

            if (root.has("runs")) {
                JsonArray runs = root.getAsJsonArray("runs");
                for (JsonElement runElement : runs) {
                    JsonObject run = runElement.getAsJsonObject();

                    // Get scanner name from tool
                    String scannerName = "unknown";
                    if (run.has("tool")) {
                        JsonObject tool = run.getAsJsonObject("tool");
                        if (tool.has("driver")) {
                            JsonObject driver = tool.getAsJsonObject("driver");
                            if (driver.has("name")) {
                                scannerName = driver.get("name").getAsString();
                                scanners.add(scannerName);
                            }
                        }
                    }

                    // Parse results
                    if (run.has("results")) {
                        JsonArray results = run.getAsJsonArray("results");
                        for (JsonElement resultElement : results) {
                            JsonObject result = resultElement.getAsJsonObject();
                            DevSecFinding finding = parseSarifResult(result, scannerName, ++findingCounter);
                            reportBuilder.addFinding(finding);
                        }
                    }
                }
            }

            reportBuilder.scannersRun(scanners);
            reportBuilder.scanTime(new Date());

        } catch (Exception e) {
            return DevSecReport.builder().scanTime(new Date()).build();
        }

        return reportBuilder.build();
    }

    private DevSecFinding parseJsonFinding(JsonObject obj) {
        DevSecFinding.Builder builder = DevSecFinding.builder();

        if (obj.has("id")) {
            builder.id(obj.get("id").getAsString());
        }
        if (obj.has("title")) {
            builder.title(obj.get("title").getAsString());
        }
        if (obj.has("description")) {
            builder.description(obj.get("description").getAsString());
        }
        if (obj.has("rule")) {
            builder.ruleId(obj.get("rule").getAsString());
        }
        if (obj.has("scanner")) {
            builder.scanner(obj.get("scanner").getAsString());
        }
        if (obj.has("severity")) {
            builder.severity(normalizeSeverity(obj.get("severity").getAsString()));
        }

        // Parse location
        if (obj.has("location")) {
            JsonObject location = obj.getAsJsonObject("location");
            if (location.has("file")) {
                builder.filePath(location.get("file").getAsString());
            }
            if (location.has("start_line")) {
                builder.startLine(location.get("start_line").getAsInt());
            }
            if (location.has("end_line")) {
                builder.endLine(location.get("end_line").getAsInt());
            }
            if (location.has("column")) {
                builder.column(location.get("column").getAsInt());
            }
        }

        return builder.build();
    }

    private DevSecFinding parseSarifResult(JsonObject result, String scannerName, int counter) {
        DevSecFinding.Builder builder = DevSecFinding.builder();

        builder.id("sarif-" + counter);
        builder.scanner(scannerName);

        if (result.has("ruleId")) {
            builder.ruleId(result.get("ruleId").getAsString());
        }

        if (result.has("level")) {
            String level = result.get("level").getAsString();
            builder.severity(sarifLevelToSeverity(level));
        }

        if (result.has("message")) {
            JsonObject message = result.getAsJsonObject("message");
            if (message.has("text")) {
                String text = message.get("text").getAsString();
                builder.title(text);
                builder.description(text);
            }
        }

        // Parse locations
        if (result.has("locations")) {
            JsonArray locations = result.getAsJsonArray("locations");
            if (locations.size() > 0) {
                JsonObject location = locations.get(0).getAsJsonObject();
                if (location.has("physicalLocation")) {
                    JsonObject physLoc = location.getAsJsonObject("physicalLocation");

                    if (physLoc.has("artifactLocation")) {
                        JsonObject artifact = physLoc.getAsJsonObject("artifactLocation");
                        if (artifact.has("uri")) {
                            builder.filePath(artifact.get("uri").getAsString());
                        }
                    }

                    if (physLoc.has("region")) {
                        JsonObject region = physLoc.getAsJsonObject("region");
                        if (region.has("startLine")) {
                            builder.startLine(region.get("startLine").getAsInt());
                        }
                        if (region.has("endLine")) {
                            builder.endLine(region.get("endLine").getAsInt());
                        }
                        if (region.has("startColumn")) {
                            builder.column(region.get("startColumn").getAsInt());
                        }
                    }
                }
            }
        }

        return builder.build();
    }

    private String normalizeSeverity(String severity) {
        if (severity == null) return "info";
        switch (severity.toLowerCase()) {
            case "critical":
            case "crit":
                return "critical";
            case "high":
            case "error":
                return "high";
            case "medium":
            case "warning":
            case "warn":
                return "medium";
            case "low":
            case "note":
                return "low";
            default:
                return "info";
        }
    }

    private String sarifLevelToSeverity(String level) {
        if (level == null) return "info";
        switch (level.toLowerCase()) {
            case "error":
                return "high";
            case "warning":
                return "medium";
            case "note":
                return "low";
            default:
                return "info";
        }
    }

    private String detectFormat(String content) {
        if (content.contains("\"$schema\"") && content.contains("sarif")) {
            return "sarif";
        }
        return "json";
    }
}
