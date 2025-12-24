package com.devsec.bamboo.config;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

/**
 * Unit tests for DevSecConfiguration.
 */
public class DevSecConfigurationTest {

    @Test
    public void builder_withDefaults_createsValidConfiguration() {
        DevSecConfiguration config = DevSecConfiguration.builder().build();

        assertTrue("Gitleaks should be enabled by default", config.isGitleaksEnabled());
        assertTrue("Semgrep should be enabled by default", config.isSemgrepEnabled());
        assertTrue("Trivy should be enabled by default", config.isTrivyEnabled());
        assertFalse("OSV should be disabled by default", config.isOsvEnabled());
        assertTrue("Policy should be enabled by default", config.isPolicyEnabled());
        assertEquals("high", config.getFailOnSeverity());
        assertFalse("Compliance should be disabled by default", config.isComplianceEnabled());
        assertTrue("Report should be enabled by default", config.isReportEnabled());
        assertEquals("markdown", config.getReportFormat());
        assertEquals("security-report.md", config.getReportOutput());
        assertEquals("30m", config.getPipelineTimeout());
        assertTrue("Fail fast should be enabled by default", config.isFailFast());
        assertEquals("latest", config.getDevsecVersion());
    }

    @Test
    public void builder_withCustomValues_overridesDefaults() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(false)
                .semgrepEnabled(false)
                .trivyEnabled(false)
                .osvEnabled(true)
                .policyEnabled(false)
                .failOnSeverity("critical")
                .complianceEnabled(true)
                .complianceFrameworks(Arrays.asList("soc2", "gdpr"))
                .reportEnabled(false)
                .reportFormat("json")
                .reportOutput("custom-report.json")
                .pipelineTimeout("1h")
                .failFast(false)
                .devsecVersion("v0.1.1")
                .binaryPath("/custom/path")
                .build();

        assertFalse(config.isGitleaksEnabled());
        assertFalse(config.isSemgrepEnabled());
        assertFalse(config.isTrivyEnabled());
        assertTrue(config.isOsvEnabled());
        assertFalse(config.isPolicyEnabled());
        assertEquals("critical", config.getFailOnSeverity());
        assertTrue(config.isComplianceEnabled());
        assertEquals(2, config.getComplianceFrameworks().size());
        assertTrue(config.getComplianceFrameworks().contains("soc2"));
        assertTrue(config.getComplianceFrameworks().contains("gdpr"));
        assertFalse(config.isReportEnabled());
        assertEquals("json", config.getReportFormat());
        assertEquals("custom-report.json", config.getReportOutput());
        assertEquals("1h", config.getPipelineTimeout());
        assertFalse(config.isFailFast());
        assertEquals("v0.1.1", config.getDevsecVersion());
        assertEquals("/custom/path", config.getBinaryPath());
    }

    @Test
    public void hasAnyScannerEnabled_withOneEnabled_returnsTrue() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .semgrepEnabled(false)
                .trivyEnabled(false)
                .osvEnabled(false)
                .build();

        assertTrue(config.hasAnyScannerEnabled());
    }

    @Test
    public void hasAnyScannerEnabled_withNoneEnabled_returnsFalse() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(false)
                .semgrepEnabled(false)
                .trivyEnabled(false)
                .osvEnabled(false)
                .build();

        assertFalse(config.hasAnyScannerEnabled());
    }

    @Test
    public void hasAnyScannerEnabled_withAllEnabled_returnsTrue() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .gitleaksEnabled(true)
                .semgrepEnabled(true)
                .trivyEnabled(true)
                .osvEnabled(true)
                .build();

        assertTrue(config.hasAnyScannerEnabled());
    }

    @Test
    public void complianceFrameworks_withNullList_returnsEmptyList() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .complianceFrameworks(null)
                .build();

        assertNotNull(config.getComplianceFrameworks());
        assertTrue(config.getComplianceFrameworks().isEmpty());
    }

    @Test
    public void complianceFrameworks_withEmptyList_returnsEmptyList() {
        DevSecConfiguration config = DevSecConfiguration.builder()
                .complianceFrameworks(Collections.emptyList())
                .build();

        assertNotNull(config.getComplianceFrameworks());
        assertTrue(config.getComplianceFrameworks().isEmpty());
    }
}
