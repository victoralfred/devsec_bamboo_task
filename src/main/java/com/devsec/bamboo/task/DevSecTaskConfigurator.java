package com.devsec.bamboo.task;

import com.atlassian.bamboo.collections.ActionParametersMap;
import com.atlassian.bamboo.task.AbstractTaskConfigurator;
import com.atlassian.bamboo.task.TaskDefinition;
import com.atlassian.bamboo.utils.error.ErrorCollection;
import com.atlassian.plugin.spring.scanner.annotation.imports.ComponentImport;
import com.atlassian.sal.api.message.I18nResolver;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import jakarta.inject.Inject;
import org.springframework.stereotype.Component;
import java.util.*;

/**
 * Configurator for the DevSec security scan task.
 * Handles UI form population, validation, and configuration storage.
 */
@Component
public class DevSecTaskConfigurator extends AbstractTaskConfigurator {

    // Configuration keys
    public static final String CFG_GITLEAKS_ENABLED = "gitleaksEnabled";
    public static final String CFG_SEMGREP_ENABLED = "semgrepEnabled";
    public static final String CFG_TRIVY_ENABLED = "trivyEnabled";
    public static final String CFG_OSV_ENABLED = "osvEnabled";
    public static final String CFG_POLICY_ENABLED = "policyEnabled";
    public static final String CFG_FAIL_ON_SEVERITY = "failOnSeverity";
    public static final String CFG_COMPLIANCE_ENABLED = "complianceEnabled";
    public static final String CFG_COMPLIANCE_FRAMEWORKS = "complianceFrameworks";
    public static final String CFG_REPORT_ENABLED = "reportEnabled";
    public static final String CFG_REPORT_FORMAT = "reportFormat";
    public static final String CFG_REPORT_OUTPUT = "reportOutput";
    public static final String CFG_TIMEOUT = "pipelineTimeout";
    public static final String CFG_FAIL_FAST = "failFast";
    public static final String CFG_DEVSEC_VERSION = "devsecVersion";
    public static final String CFG_BINARY_PATH = "binaryPath";

    private final I18nResolver i18nResolver;

    @Inject
    public DevSecTaskConfigurator(@ComponentImport I18nResolver i18nResolver) {
        this.i18nResolver = i18nResolver;
    }

    @Override
    public void populateContextForCreate(@NotNull Map<String, Object> context) {
        super.populateContextForCreate(context);

        // Set default values for new task
        context.put(CFG_GITLEAKS_ENABLED, true);
        context.put(CFG_SEMGREP_ENABLED, true);
        context.put(CFG_TRIVY_ENABLED, true);
        context.put(CFG_OSV_ENABLED, false);
        context.put(CFG_POLICY_ENABLED, true);
        context.put(CFG_FAIL_ON_SEVERITY, "high");
        context.put(CFG_COMPLIANCE_ENABLED, false);
        context.put(CFG_COMPLIANCE_FRAMEWORKS, Collections.emptyList());
        context.put(CFG_REPORT_ENABLED, true);
        context.put(CFG_REPORT_FORMAT, "json");
        context.put(CFG_REPORT_OUTPUT, "security-report.json");
        context.put(CFG_TIMEOUT, "30m");
        context.put(CFG_FAIL_FAST, false);
        context.put(CFG_DEVSEC_VERSION, "latest");
        context.put(CFG_BINARY_PATH, "");

        populateDropdownOptions(context);
    }

    @Override
    public void populateContextForEdit(@NotNull Map<String, Object> context,
                                        @NotNull TaskDefinition taskDefinition) {
        super.populateContextForEdit(context, taskDefinition);
        Map<String, String> config = taskDefinition.getConfiguration();

        // Load saved values
        context.put(CFG_GITLEAKS_ENABLED,
                Boolean.parseBoolean(config.getOrDefault(CFG_GITLEAKS_ENABLED, "true")));
        context.put(CFG_SEMGREP_ENABLED,
                Boolean.parseBoolean(config.getOrDefault(CFG_SEMGREP_ENABLED, "true")));
        context.put(CFG_TRIVY_ENABLED,
                Boolean.parseBoolean(config.getOrDefault(CFG_TRIVY_ENABLED, "true")));
        context.put(CFG_OSV_ENABLED,
                Boolean.parseBoolean(config.getOrDefault(CFG_OSV_ENABLED, "false")));
        context.put(CFG_POLICY_ENABLED,
                Boolean.parseBoolean(config.getOrDefault(CFG_POLICY_ENABLED, "true")));
        context.put(CFG_FAIL_ON_SEVERITY,
                config.getOrDefault(CFG_FAIL_ON_SEVERITY, "high"));
        context.put(CFG_COMPLIANCE_ENABLED,
                Boolean.parseBoolean(config.getOrDefault(CFG_COMPLIANCE_ENABLED, "false")));

        // Parse compliance frameworks from comma-separated string
        String frameworksStr = config.getOrDefault(CFG_COMPLIANCE_FRAMEWORKS, "");
        List<String> frameworks = frameworksStr.isEmpty()
                ? Collections.emptyList()
                : new ArrayList<>(Arrays.asList(frameworksStr.split(",")));
        context.put(CFG_COMPLIANCE_FRAMEWORKS, frameworks);

        context.put(CFG_REPORT_ENABLED,
                Boolean.parseBoolean(config.getOrDefault(CFG_REPORT_ENABLED, "true")));
        context.put(CFG_REPORT_FORMAT,
                config.getOrDefault(CFG_REPORT_FORMAT, "json"));
        context.put(CFG_REPORT_OUTPUT,
                config.getOrDefault(CFG_REPORT_OUTPUT, "security-report.json"));
        context.put(CFG_TIMEOUT,
                config.getOrDefault(CFG_TIMEOUT, "30m"));
        context.put(CFG_FAIL_FAST,
                Boolean.parseBoolean(config.getOrDefault(CFG_FAIL_FAST, "false")));
        context.put(CFG_DEVSEC_VERSION,
                config.getOrDefault(CFG_DEVSEC_VERSION, "latest"));
        context.put(CFG_BINARY_PATH,
                config.getOrDefault(CFG_BINARY_PATH, ""));

        populateDropdownOptions(context);
    }

    @Override
    public void populateContextForView(@NotNull Map<String, Object> context,
                                        @NotNull TaskDefinition taskDefinition) {
        super.populateContextForView(context, taskDefinition);
        populateContextForEdit(context, taskDefinition);
    }

    @NotNull
    @Override
    public Map<String, String> generateTaskConfigMap(@NotNull ActionParametersMap params,
                                                      @Nullable TaskDefinition previousTaskDefinition) {
        Map<String, String> config = super.generateTaskConfigMap(params, previousTaskDefinition);

        // Save scanner selections
        config.put(CFG_GITLEAKS_ENABLED,
                String.valueOf(params.getBoolean(CFG_GITLEAKS_ENABLED)));
        config.put(CFG_SEMGREP_ENABLED,
                String.valueOf(params.getBoolean(CFG_SEMGREP_ENABLED)));
        config.put(CFG_TRIVY_ENABLED,
                String.valueOf(params.getBoolean(CFG_TRIVY_ENABLED)));
        config.put(CFG_OSV_ENABLED,
                String.valueOf(params.getBoolean(CFG_OSV_ENABLED)));

        // Save policy config
        config.put(CFG_POLICY_ENABLED,
                String.valueOf(params.getBoolean(CFG_POLICY_ENABLED)));
        config.put(CFG_FAIL_ON_SEVERITY,
                params.getString(CFG_FAIL_ON_SEVERITY));

        // Save compliance config
        config.put(CFG_COMPLIANCE_ENABLED,
                String.valueOf(params.getBoolean(CFG_COMPLIANCE_ENABLED)));
        String[] frameworks = params.getStringArray(CFG_COMPLIANCE_FRAMEWORKS);
        config.put(CFG_COMPLIANCE_FRAMEWORKS,
                frameworks != null ? String.join(",", frameworks) : "");

        // Save report config
        config.put(CFG_REPORT_ENABLED,
                String.valueOf(params.getBoolean(CFG_REPORT_ENABLED)));
        config.put(CFG_REPORT_FORMAT,
                params.getString(CFG_REPORT_FORMAT));
        config.put(CFG_REPORT_OUTPUT,
                params.getString(CFG_REPORT_OUTPUT));

        // Save execution settings
        config.put(CFG_TIMEOUT,
                params.getString(CFG_TIMEOUT));
        config.put(CFG_FAIL_FAST,
                String.valueOf(params.getBoolean(CFG_FAIL_FAST)));
        config.put(CFG_DEVSEC_VERSION,
                params.getString(CFG_DEVSEC_VERSION));
        config.put(CFG_BINARY_PATH,
                params.getString(CFG_BINARY_PATH));

        return config;
    }

    @Override
    public void validate(@NotNull ActionParametersMap params,
                         @NotNull ErrorCollection errorCollection) {
        super.validate(params, errorCollection);

        // Validate at least one scanner is selected
        boolean hasScanner = params.getBoolean(CFG_GITLEAKS_ENABLED)
                || params.getBoolean(CFG_SEMGREP_ENABLED)
                || params.getBoolean(CFG_TRIVY_ENABLED)
                || params.getBoolean(CFG_OSV_ENABLED);

        if (!hasScanner) {
            errorCollection.addError(CFG_GITLEAKS_ENABLED,
                    i18nResolver.getText("devsec.error.no.scanner"));
        }

        // Validate timeout format
        String timeout = params.getString(CFG_TIMEOUT);
        if (timeout != null && !timeout.isEmpty()) {
            if (!timeout.matches("\\d+[smh]|\\d+m\\d+s|\\d+h\\d+m")) {
                errorCollection.addError(CFG_TIMEOUT,
                        i18nResolver.getText("devsec.error.invalid.timeout"));
            }
        }

        // Validate report output if report enabled
        if (params.getBoolean(CFG_REPORT_ENABLED)) {
            String output = params.getString(CFG_REPORT_OUTPUT);
            if (output == null || output.trim().isEmpty()) {
                errorCollection.addError(CFG_REPORT_OUTPUT,
                        i18nResolver.getText("devsec.error.report.output.required"));
            }
        }

        // Validate severity
        String severity = params.getString(CFG_FAIL_ON_SEVERITY);
        if (severity != null && !severity.isEmpty()) {
            if (!severity.matches("(?i)critical|high|medium|low")) {
                errorCollection.addError(CFG_FAIL_ON_SEVERITY,
                        i18nResolver.getText("devsec.error.invalid.severity"));
            }
        }
    }

    private void populateDropdownOptions(Map<String, Object> context) {
        // Severity options
        context.put("severityOptions", Arrays.asList(
                new SelectOption("critical", "Critical"),
                new SelectOption("high", "High"),
                new SelectOption("medium", "Medium"),
                new SelectOption("low", "Low")
        ));

        // Compliance frameworks
        context.put("frameworkOptions", Arrays.asList(
                new SelectOption("soc2", "SOC 2"),
                new SelectOption("iso27001", "ISO 27001"),
                new SelectOption("gdpr", "GDPR")
        ));

        // Report formats
        context.put("formatOptions", Arrays.asList(
                new SelectOption("json", "JSON"),
                new SelectOption("sarif", "SARIF"),
                new SelectOption("markdown", "Markdown"),
                new SelectOption("text", "Text")
        ));
    }

    /**
     * Helper class for dropdown options.
     */
    public static class SelectOption {
        private final String value;
        private final String label;

        public SelectOption(String value, String label) {
            this.value = value;
            this.label = label;
        }

        public String getValue() {
            return value;
        }

        public String getLabel() {
            return label;
        }
    }
}
