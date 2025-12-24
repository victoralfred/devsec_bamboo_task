package com.devsec.bamboo.config;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Unit tests for PipelineConfigGenerator.
 */
public class PipelineConfigGeneratorTest {

    private PipelineConfigGenerator generator;

    @Before
    public void setUp() {
        generator = new PipelineConfigGenerator();
    }

    @Test
    public void generate_withAllScannersEnabled_createsCorrectYaml() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .semgrepEnabled(true)
                .trivyEnabled(true)
                .osvEnabled(true)
                .policyEnabled(true)
                .failOnSeverity("high")
                .reportEnabled(true)
                .reportFormat("markdown")
                .reportOutput("report.md")
                .pipelineTimeout("30m")
                .failFast(true)
                .build();

        String yaml = generator.generate(config);

        assertNotNull(yaml);
        assertTrue("Should contain pipeline name", yaml.contains("name: bamboo-security-pipeline"));
        assertTrue("Should contain version", yaml.contains("version:") && yaml.contains("1.0.0"));
        assertTrue("Should contain gitleaks scanner", yaml.contains("scanner: gitleaks"));
        assertTrue("Should contain semgrep scanner", yaml.contains("scanner: semgrep"));
        assertTrue("Should contain trivy scanner", yaml.contains("scanner: trivy"));
        assertTrue("Should contain osv scanner", yaml.contains("scanner: osv"));
        assertTrue("Should contain policy stage", yaml.contains("kind: policy"));
        assertTrue("Should contain fail_on", yaml.contains("fail_on: high"));
        assertTrue("Should contain report stage", yaml.contains("kind: report"));
        assertTrue("Should contain format", yaml.contains("format: markdown"));
    }

    @Test
    public void generate_withOnlyGitleaks_createsSingleScannerYaml() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .semgrepEnabled(false)
                .trivyEnabled(false)
                .osvEnabled(false)
                .policyEnabled(false)
                .reportEnabled(false)
                .build();

        String yaml = generator.generate(config);

        assertNotNull(yaml);
        assertTrue("Should contain gitleaks", yaml.contains("scanner: gitleaks"));
        assertFalse("Should not contain semgrep", yaml.contains("scanner: semgrep"));
        assertFalse("Should not contain trivy", yaml.contains("scanner: trivy"));
        assertFalse("Should not contain osv", yaml.contains("scanner: osv"));
    }

    @Test
    public void generate_withCompliance_includesComplianceStage() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .semgrepEnabled(false)
                .trivyEnabled(false)
                .osvEnabled(false)
                .policyEnabled(false)
                .complianceEnabled(true)
                .complianceFrameworks(Arrays.asList("soc2", "iso27001"))
                .reportEnabled(false)
                .build();

        String yaml = generator.generate(config);

        assertNotNull(yaml);
        assertTrue("Should contain compliance stage", yaml.contains("kind: compliance"));
        assertTrue("Should contain frameworks", yaml.contains("frameworks: soc2,iso27001"));
    }

    @Test
    public void generate_withDependencies_setsDependsOn() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .semgrepEnabled(true)
                .trivyEnabled(false)
                .osvEnabled(false)
                .policyEnabled(true)
                .failOnSeverity("high")
                .reportEnabled(false)
                .build();

        String yaml = generator.generate(config);

        assertNotNull(yaml);
        assertTrue("Should contain depends_on", yaml.contains("depends_on:"));
        assertTrue("Should depend on secrets", yaml.contains("- secrets"));
        assertTrue("Should depend on sast", yaml.contains("- sast"));
    }

    @Test
    public void generate_withTimeout_includesTimeout() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .pipelineTimeout("45m")
                .build();

        String yaml = generator.generate(config);

        assertNotNull(yaml);
        assertTrue("Should contain timeout", yaml.contains("timeout: 45m"));
    }

    @Test
    public void generate_withFailFast_includesFailFast() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .failFast(true)
                .build();

        String yaml = generator.generate(config);

        assertNotNull(yaml);
        assertTrue("Should contain fail_fast true", yaml.contains("fail_fast: true"));
    }

    @Test
    public void validate_withNoScanner_returnsError() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(false)
                .semgrepEnabled(false)
                .trivyEnabled(false)
                .osvEnabled(false)
                .build();

        List<String> errors = generator.validate(config);

        assertFalse("Should have errors", errors.isEmpty());
        assertTrue("Should have scanner error",
                errors.stream().anyMatch(e -> e.contains("scanner")));
    }

    @Test
    public void validate_withValidConfig_returnsNoErrors() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .pipelineTimeout("30m")
                .reportFormat("json")
                .failOnSeverity("high")
                .build();

        List<String> errors = generator.validate(config);

        assertTrue("Should have no errors", errors.isEmpty());
    }

    @Test
    public void validate_withInvalidTimeout_returnsError() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .pipelineTimeout("invalid")
                .build();

        List<String> errors = generator.validate(config);

        assertFalse("Should have errors", errors.isEmpty());
        assertTrue("Should have timeout error",
                errors.stream().anyMatch(e -> e.toLowerCase().contains("timeout")));
    }

    @Test
    public void validate_withInvalidSeverity_returnsError() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .policyEnabled(true)
                .failOnSeverity("invalid")
                .build();

        List<String> errors = generator.validate(config);

        assertFalse("Should have errors", errors.isEmpty());
        assertTrue("Should have severity error",
                errors.stream().anyMatch(e -> e.toLowerCase().contains("severity")));
    }

    @Test
    public void generate_reportFormats_usesCorrectExtensions() {
        // Test JSON format
        DevSecConfiguration jsonConfig = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .reportEnabled(true)
                .reportFormat("json")
                .reportOutput("")
                .build();

        String jsonYaml = generator.generate(jsonConfig);
        assertTrue("Should have json extension", jsonYaml.contains("output: security-report.json"));

        // Test SARIF format
        DevSecConfiguration sarifConfig = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .reportEnabled(true)
                .reportFormat("sarif")
                .reportOutput("")
                .build();

        String sarifYaml = generator.generate(sarifConfig);
        assertTrue("Should have sarif extension", sarifYaml.contains("output: security-report.sarif"));

        // Test Markdown format
        DevSecConfiguration mdConfig = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .reportEnabled(true)
                .reportFormat("markdown")
                .reportOutput("")
                .build();

        String mdYaml = generator.generate(mdConfig);
        assertTrue("Should have md extension", mdYaml.contains("output: security-report.md"));
    }
}
