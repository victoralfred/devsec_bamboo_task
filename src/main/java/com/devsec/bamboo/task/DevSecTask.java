package com.devsec.bamboo.task;

import com.atlassian.bamboo.build.logger.BuildLogger;
import com.atlassian.bamboo.process.ExternalProcessBuilder;
import com.atlassian.bamboo.process.ProcessService;
import com.atlassian.bamboo.task.*;
import com.atlassian.plugin.spring.scanner.annotation.imports.ComponentImport;
import com.atlassian.sal.api.component.ComponentLocator;
import com.devsec.bamboo.binary.DevSecBinaryManager;
import com.devsec.bamboo.config.DevSecConfiguration;
import com.devsec.bamboo.config.PipelineConfigGenerator;
import com.devsec.bamboo.config.PolicyGenerator;
import com.devsec.bamboo.exception.BinaryNotFoundException;
import com.devsec.bamboo.jira.service.AutoResolutionService;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.parser.DevSecReportParser;
import com.devsec.bamboo.report.storage.DevSecReportStorageService;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import jakarta.inject.Inject;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * DevSec security scan task implementation.
 * Executes the DevSec security pipeline during Bamboo builds.
 * Storage and auto-resolution services are loaded lazily for remote agent compatibility.
 */
@Component
public class DevSecTask implements TaskType {

    private static final String PIPELINE_CONFIG_FILE = ".devsec-bamboo.yml";

    private final ProcessService processService;
    private final DevSecBinaryManager binaryManager;
    private final PipelineConfigGenerator configGenerator;
    private final PolicyGenerator policyGenerator;
    private final DevSecReportParser reportParser;

    private volatile DevSecReportStorageService reportStorage;
    private volatile AutoResolutionService autoResolutionService;
    private volatile boolean servicesLookupAttempted = false;

    @Inject
    public DevSecTask(@ComponentImport ProcessService processService,
                      DevSecBinaryManager binaryManager,
                      PipelineConfigGenerator configGenerator,
                      PolicyGenerator policyGenerator,
                      DevSecReportParser reportParser) {
        this.processService = processService;
        this.binaryManager = binaryManager;
        this.configGenerator = configGenerator;
        this.policyGenerator = policyGenerator;
        this.reportParser = reportParser;
    }

    @Nullable
    private DevSecReportStorageService getReportStorage() {
        initServicesIfNeeded();
        return reportStorage;
    }

    @Nullable
    private AutoResolutionService getAutoResolutionService() {
        initServicesIfNeeded();
        return autoResolutionService;
    }

    private void initServicesIfNeeded() {
        if (!servicesLookupAttempted) {
            synchronized (this) {
                if (!servicesLookupAttempted) {
                    try {
                        reportStorage = ComponentLocator.getComponent(DevSecReportStorageService.class);
                    } catch (Exception e) {
                        // Not available on remote agents
                    }
                    try {
                        autoResolutionService = ComponentLocator.getComponent(AutoResolutionService.class);
                    } catch (Exception e) {
                        // Not available on remote agents
                    }
                    servicesLookupAttempted = true;
                }
            }
        }
    }

    @NotNull
    @Override
    public TaskResult execute(@NotNull TaskContext taskContext) throws TaskException {
        BuildLogger buildLogger = taskContext.getBuildLogger();
        Map<String, String> config = taskContext.getConfigurationMap();
        Path workingDir = taskContext.getWorkingDirectory().toPath();

        buildLogger.addBuildLogEntry("========================================");
        buildLogger.addBuildLogEntry("DevSec Security Scan");
        buildLogger.addBuildLogEntry("========================================");

        try {
            // 1. Build configuration from task config
            DevSecConfiguration devSecConfig = buildConfiguration(config);

            // 2. Validate configuration
            List<String> validationErrors = configGenerator.validate(devSecConfig);
            if (!validationErrors.isEmpty()) {
                for (String error : validationErrors) {
                    buildLogger.addErrorLogEntry("[DevSec] Configuration error: " + error);
                }
                return TaskResultBuilder.newBuilder(taskContext)
                        .failedWithError()
                        .build();
            }

            // 3. Resolve binary
            buildLogger.addBuildLogEntry("Resolving DevSec binary...");
            Path binary;
            try {
                binary = binaryManager.resolveBinary(
                        config.get(DevSecTaskConfigurator.CFG_BINARY_PATH),
                        config.get(DevSecTaskConfigurator.CFG_DEVSEC_VERSION)
                );
                buildLogger.addBuildLogEntry("Using DevSec binary: " + binary);
            } catch (BinaryNotFoundException e) {
                buildLogger.addErrorLogEntry("[DevSec] " + e.getUserMessage());
                throw new TaskException("DevSec binary not found", e);
            }

            // 4. Generate pipeline configuration
            buildLogger.addBuildLogEntry("Generating pipeline configuration...");
            String yamlContent = configGenerator.generate(devSecConfig);
            Path pipelineFile = workingDir.resolve(PIPELINE_CONFIG_FILE);
            Files.writeString(pipelineFile, yamlContent);

            buildLogger.addBuildLogEntry("Pipeline configuration:");
            buildLogger.addBuildLogEntry("----------------------------------------");
            // Use split with limit to avoid creating unnecessary array for large files
            String[] lines = yamlContent.split("\n", -1);
            for (String line : lines) {
                buildLogger.addBuildLogEntry("  " + line);
            }
            buildLogger.addBuildLogEntry("----------------------------------------");

            // 5. Create policy files if policy evaluation is enabled
            if (devSecConfig.isPolicyEnabled()) {
                buildLogger.addBuildLogEntry("Creating policy files...");
                Path policiesDir = workingDir.resolve("policies");
                Files.createDirectories(policiesDir);

                String policyContent = policyGenerator.generateSecurityPolicy(devSecConfig.getFailOnSeverity());
                Path policyFile = policiesDir.resolve("security.rego");
                Files.writeString(policyFile, policyContent);

                buildLogger.addBuildLogEntry("Policy file created: " + policyFile.getFileName());
                buildLogger.addBuildLogEntry("Fail-on severity: " + devSecConfig.getFailOnSeverity());
            }

            // 6. Validate pipeline (dry run)
            buildLogger.addBuildLogEntry("Validating pipeline...");
            int validateExitCode = executeCommand(taskContext, buildLogger, Arrays.asList(
                    binary.toString(),
                    "pipeline", "validate",
                    pipelineFile.toString()
            ), workingDir);

            if (validateExitCode != 0) {
                buildLogger.addErrorLogEntry("[DevSec] Pipeline validation failed");
                return TaskResultBuilder.newBuilder(taskContext)
                        .failed()
                        .build();
            }
            buildLogger.addBuildLogEntry("Pipeline validation passed");

            // 7. Execute pipeline
            buildLogger.addBuildLogEntry("Executing security pipeline...");
            int runExitCode = executeCommand(taskContext, buildLogger, Arrays.asList(
                    binary.toString(),
                    "pipeline", "run",
                    pipelineFile.toString(),
                    workingDir.toString()
            ), workingDir);

            // 8. Process results
            if (runExitCode == 0) {
                buildLogger.addBuildLogEntry("========================================");
                buildLogger.addBuildLogEntry("Security scan completed successfully");
                buildLogger.addBuildLogEntry("========================================");

                // Check for report file and store it
                DevSecReport storedReport = null;
                if (devSecConfig.isReportEnabled()) {
                    buildLogger.addBuildLogEntry("[DevSec] Report enabled, checking for report file...");
                    buildLogger.addBuildLogEntry("[DevSec] Report format: " + devSecConfig.getReportFormat());
                    buildLogger.addBuildLogEntry("[DevSec] Report output: " + devSecConfig.getReportOutput());
                    Path reportPath = workingDir.resolve(devSecConfig.getReportOutput());
                    buildLogger.addBuildLogEntry("[DevSec] Full report path: " + reportPath.toAbsolutePath());
                    if (Files.exists(reportPath)) {
                        buildLogger.addBuildLogEntry("[DevSec] Report file found: " + reportPath.getFileName());
                        buildLogger.addBuildLogEntry("[DevSec] Report file size: " + Files.size(reportPath) + " bytes");
                        storedReport = storeSecurityReport(taskContext, buildLogger, reportPath, devSecConfig.getReportFormat());
                    } else {
                        buildLogger.addErrorLogEntry("[DevSec] Report file NOT found at: " + reportPath.toAbsolutePath());
                    }
                } else {
                    buildLogger.addBuildLogEntry("[DevSec] Report generation is disabled");
                }

                // Process auto-resolution for Jira mappings
                if (storedReport != null && getAutoResolutionService() != null) {
                    String buildKey = taskContext.getBuildContext().getPlanResultKey().getKey();
                    try {
                        getAutoResolutionService().processSuccessfulBuild(buildKey, storedReport, true);
                        buildLogger.addBuildLogEntry("[DevSec] Jira auto-resolution check completed");
                    } catch (Exception e) {
                        // Don't fail the build if auto-resolution fails
                        buildLogger.addBuildLogEntry("[DevSec] Jira auto-resolution check skipped: " + e.getMessage());
                    }
                }

                return TaskResultBuilder.newBuilder(taskContext)
                        .success()
                        .build();
            } else {
                buildLogger.addErrorLogEntry("========================================");
                buildLogger.addErrorLogEntry("Security scan failed with exit code: " + runExitCode);
                buildLogger.addErrorLogEntry("========================================");

                // Still check if report was generated even on failure
                if (devSecConfig.isReportEnabled()) {
                    Path reportPath = workingDir.resolve(devSecConfig.getReportOutput());
                    if (Files.exists(reportPath)) {
                        buildLogger.addBuildLogEntry("Report generated despite failure: " + reportPath.getFileName());
                        storeSecurityReport(taskContext, buildLogger, reportPath, devSecConfig.getReportFormat());
                    }
                }

                return TaskResultBuilder.newBuilder(taskContext)
                        .failed()
                        .build();
            }

        } catch (IOException e) {
            buildLogger.addErrorLogEntry("[DevSec] IO error: " + e.getMessage());
            throw new TaskException("Failed to execute DevSec", e);
        } catch (Exception e) {
            buildLogger.addErrorLogEntry("[DevSec] Unexpected error: " + e.getMessage());
            throw new TaskException("DevSec execution failed", e);
        }
    }

    /**
     * Executes a command and returns the exit code.
     */
    private int executeCommand(TaskContext taskContext, BuildLogger buildLogger,
                                List<String> command, Path workingDir) {
        ExternalProcessBuilder builder = new ExternalProcessBuilder()
                .command(command)
                .workingDirectory(workingDir.toFile());

        com.atlassian.utils.process.ExternalProcess process =
                processService.executeExternalProcess(taskContext, builder);

        return process.getHandler().getExitCode();
    }

    /**
     * Builds DevSecConfiguration from task configuration map.
     */
    private DevSecConfiguration buildConfiguration(Map<String, String> config) {
        return DevSecConfiguration.builder()
                .gitleaksEnabled(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_GITLEAKS_ENABLED, "true")))
                .semgrepEnabled(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_SEMGREP_ENABLED, "true")))
                .trivyEnabled(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_TRIVY_ENABLED, "true")))
                .osvEnabled(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_OSV_ENABLED, "false")))
                .policyEnabled(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_POLICY_ENABLED, "true")))
                .failOnSeverity(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_FAIL_ON_SEVERITY, "high"))
                .complianceEnabled(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_COMPLIANCE_ENABLED, "false")))
                .complianceFrameworks(parseFrameworks(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_COMPLIANCE_FRAMEWORKS, "")))
                .reportEnabled(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_REPORT_ENABLED, "true")))
                .reportFormat(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_REPORT_FORMAT, "json"))
                .reportOutput(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_REPORT_OUTPUT, "security-report.json"))
                .pipelineTimeout(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_TIMEOUT, "30m"))
                .failFast(Boolean.parseBoolean(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_FAIL_FAST, "false")))
                .devsecVersion(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_DEVSEC_VERSION, "latest"))
                .binaryPath(
                        config.getOrDefault(DevSecTaskConfigurator.CFG_BINARY_PATH, ""))
                .build();
    }

    /**
     * Parses comma-separated frameworks string into a list.
     */
    private List<String> parseFrameworks(String frameworksStr) {
        if (frameworksStr == null || frameworksStr.trim().isEmpty()) {
            return List.of();
        }
        // Use ArrayList instead of Arrays.asList to allow modifications if needed
        return new ArrayList<>(Arrays.asList(frameworksStr.split(",")));
    }

    /**
     * Parses and stores the security report for later display in the UI.
     * @return the parsed report, or null if parsing failed
     */
    private DevSecReport storeSecurityReport(TaskContext taskContext, BuildLogger buildLogger,
                                              Path reportPath, String format) {
        try {
            buildLogger.addBuildLogEntry("[DevSec] Parsing report file with format: " + format);
            DevSecReport report = reportParser.parseFromFile(reportPath, format);

            if (report != null) {
                buildLogger.addBuildLogEntry("[DevSec] Report parsed successfully");
                buildLogger.addBuildLogEntry("[DevSec] Findings count: " + report.getFindings().size());
                buildLogger.addBuildLogEntry("[DevSec] Scanners run: " + report.getScannersRun());

                // Store report to CustomBuildData (syncs from agent to server)
                try {
                    String reportJson = new com.google.gson.GsonBuilder()
                            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'")
                            .create()
                            .toJson(report);

                    // Store in CustomBuildData - this syncs back to server from remote agents
                    taskContext.getBuildContext().getBuildResult()
                            .getCustomBuildData()
                            .put("devsec.report", reportJson);
                    buildLogger.addBuildLogEntry("[DevSec] Report stored to build data (size: " + reportJson.length() + " bytes)");

                    // Also store to BandanaManager if available (server-side only, for faster retrieval)
                    DevSecReportStorageService storage = getReportStorage();
                    if (storage != null) {
                        storage.storeReport(taskContext.getBuildContext(), report);
                        buildLogger.addBuildLogEntry("[DevSec] Report also stored to Bandana");
                    }
                } catch (Exception e) {
                    buildLogger.addErrorLogEntry("[DevSec] Failed to store report: " + e.getMessage());
                }

                // Log summary
                int total = report.getSummary().getTotal();
                int critical = report.getSummary().getCritical();
                int high = report.getSummary().getHigh();

                buildLogger.addBuildLogEntry(String.format(
                        "[DevSec] Security findings: %d total (%d critical, %d high)",
                        total, critical, high));

                if (report.hasFindings()) {
                    buildLogger.addBuildLogEntry("[DevSec] View details in the Security tab of build results.");
                } else {
                    buildLogger.addBuildLogEntry("[DevSec] No security findings detected.");
                }

                return report;
            } else {
                buildLogger.addErrorLogEntry("[DevSec] Report parser returned null - format may not be supported: " + format);
            }
        } catch (IOException e) {
            buildLogger.addErrorLogEntry("[DevSec] Failed to parse security report: " + e.getMessage());
        } catch (Exception e) {
            buildLogger.addErrorLogEntry("[DevSec] Error storing security report: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }
}
