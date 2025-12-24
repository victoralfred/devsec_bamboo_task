package com.devsec.bamboo.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * Generates DevSec pipeline YAML configuration from user selections.
 * This class builds valid devsec.yml content that the DevSec CLI can parse.
 */
@Component
public class PipelineConfigGenerator {

    private static final String PIPELINE_NAME = "bamboo-security-pipeline";
    private static final String PIPELINE_VERSION = "1.0.0";

    /**
     * Generates a complete DevSec pipeline YAML configuration.
     *
     * @param config the user configuration from the Bamboo task
     * @return YAML string representing the pipeline configuration
     */
    public String generate(DevSecConfiguration config) {
        Map<String, Object> pipeline = new LinkedHashMap<>();

        // Pipeline metadata
        pipeline.put("name", PIPELINE_NAME);
        pipeline.put("version", PIPELINE_VERSION);

        // Execution settings
        if (config.getPipelineTimeout() != null && !config.getPipelineTimeout().isEmpty()) {
            pipeline.put("timeout", config.getPipelineTimeout());
        }
        pipeline.put("fail_fast", config.isFailFast());

        // Build stages
        List<Map<String, Object>> stages = buildStages(config);
        pipeline.put("stages", stages);

        return serializeToYaml(pipeline);
    }

    /**
     * Builds the list of pipeline stages based on user configuration.
     */
    private List<Map<String, Object>> buildStages(DevSecConfiguration config) {
        List<Map<String, Object>> stages = new ArrayList<>();
        List<String> scanStageNames = new ArrayList<>();

        // Add scanner stages
        if (config.isGitleaksEnabled()) {
            stages.add(StageBuilder.secrets().build());
            scanStageNames.add("secrets");
        }

        if (config.isSemgrepEnabled()) {
            stages.add(StageBuilder.sast().build());
            scanStageNames.add("sast");
        }

        if (config.isTrivyEnabled()) {
            stages.add(StageBuilder.vulnerabilities().build());
            scanStageNames.add("vulnerabilities");
        }

        if (config.isOsvEnabled()) {
            stages.add(StageBuilder.dependencies().build());
            scanStageNames.add("dependencies");
        }

        // Add policy stage (depends on all scan stages)
        String lastStageName = null;
        if (config.isPolicyEnabled() && !scanStageNames.isEmpty()) {
            String severity = config.getFailOnSeverity();
            if (severity == null || severity.isEmpty()) {
                severity = "high";
            }
            stages.add(StageBuilder.policy(severity)
                    .dependsOn(scanStageNames)
                    .build());
            lastStageName = "policy-check";
        }

        // Add compliance stage (depends on policy or scan stages)
        if (config.isComplianceEnabled() && config.getComplianceFrameworks() != null
                && !config.getComplianceFrameworks().isEmpty()) {
            String frameworks = config.getComplianceFrameworks().stream()
                    .filter(f -> f != null && !f.isEmpty())
                    .collect(Collectors.joining(","));

            if (!frameworks.isEmpty()) {
                StageBuilder complianceBuilder = StageBuilder.compliance(frameworks);
                if (lastStageName != null) {
                    complianceBuilder.dependsOn(lastStageName);
                } else if (!scanStageNames.isEmpty()) {
                    complianceBuilder.dependsOn(scanStageNames);
                }
                stages.add(complianceBuilder.build());
                lastStageName = "compliance";
            }
        }

        // Add report stage (depends on compliance, policy, or scan stages)
        if (config.isReportEnabled()) {
            String format = config.getReportFormat();
            if (format == null || format.isEmpty()) {
                format = "markdown";
            }

            String output = config.getReportOutput();
            if (output == null || output.isEmpty()) {
                output = "security-report." + getFileExtension(format);
            }

            StageBuilder reportBuilder = StageBuilder.report(format, output);
            if (lastStageName != null) {
                reportBuilder.dependsOn(lastStageName);
            } else if (!scanStageNames.isEmpty()) {
                reportBuilder.dependsOn(scanStageNames);
            }
            stages.add(reportBuilder.build());
        }

        return stages;
    }

    /**
     * Returns the appropriate file extension for the given report format.
     */
    private String getFileExtension(String format) {
        switch (format.toLowerCase()) {
            case "json":
                return "json";
            case "sarif":
                return "sarif";
            case "markdown":
            case "md":
                return "md";
            case "text":
            default:
                return "txt";
        }
    }

    /**
     * Serializes the pipeline map to YAML format.
     */
    private String serializeToYaml(Map<String, Object> data) {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setPrettyFlow(true);
        options.setIndent(2);
        options.setIndicatorIndent(0);

        Yaml yaml = new Yaml(options);
        return yaml.dump(data);
    }

    /**
     * Validates the configuration and returns any validation errors.
     *
     * @param config the configuration to validate
     * @return list of validation error messages, empty if valid
     */
    public List<String> validate(DevSecConfiguration config) {
        List<String> errors = new ArrayList<>();

        if (!config.hasAnyScannerEnabled()) {
            errors.add("At least one scanner must be enabled");
        }

        if (config.getPipelineTimeout() != null && !config.getPipelineTimeout().isEmpty()) {
            if (!isValidTimeout(config.getPipelineTimeout())) {
                errors.add("Invalid timeout format. Use format like 30m, 1h, 10m30s");
            }
        }

        if (config.isReportEnabled()) {
            String format = config.getReportFormat();
            if (format != null && !format.isEmpty()) {
                if (!isValidReportFormat(format)) {
                    errors.add("Invalid report format. Use json, sarif, markdown, or text");
                }
            }
        }

        if (config.isPolicyEnabled()) {
            String severity = config.getFailOnSeverity();
            if (severity != null && !severity.isEmpty()) {
                if (!isValidSeverity(severity)) {
                    errors.add("Invalid severity. Use critical, high, medium, or low");
                }
            }
        }

        return errors;
    }

    private boolean isValidTimeout(String timeout) {
        return timeout.matches("\\d+[smh]|\\d+m\\d+s|\\d+h\\d+m");
    }

    private boolean isValidReportFormat(String format) {
        return format.matches("(?i)json|sarif|markdown|md|text");
    }

    private boolean isValidSeverity(String severity) {
        return severity.matches("(?i)critical|high|medium|low");
    }
}
