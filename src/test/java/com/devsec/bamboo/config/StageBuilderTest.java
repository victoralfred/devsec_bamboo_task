package com.devsec.bamboo.config;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Unit tests for StageBuilder.
 */
public class StageBuilderTest {

    @Test
    public void secrets_createsCorrectStage() {
        Map<String, Object> stage = StageBuilder.secrets().build();

        assertEquals("secrets", stage.get("name"));
        assertEquals("scan", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("gitleaks", config.get("scanner"));
        assertEquals("5m", stage.get("timeout"));
    }

    @Test
    public void sast_createsCorrectStage() {
        Map<String, Object> stage = StageBuilder.sast().build();

        assertEquals("sast", stage.get("name"));
        assertEquals("scan", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("semgrep", config.get("scanner"));
        assertEquals("10m", stage.get("timeout"));
    }

    @Test
    public void vulnerabilities_createsCorrectStage() {
        Map<String, Object> stage = StageBuilder.vulnerabilities().build();

        assertEquals("vulnerabilities", stage.get("name"));
        assertEquals("scan", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("trivy", config.get("scanner"));
        assertEquals("10m", stage.get("timeout"));
    }

    @Test
    public void dependencies_createsCorrectStage() {
        Map<String, Object> stage = StageBuilder.dependencies().build();

        assertEquals("dependencies", stage.get("name"));
        assertEquals("scan", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("osv", config.get("scanner"));
        assertEquals("5m", stage.get("timeout"));
    }

    @Test
    public void policy_createsCorrectStage() {
        Map<String, Object> stage = StageBuilder.policy("high").build();

        assertEquals("policy-check", stage.get("name"));
        assertEquals("policy", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("high", config.get("fail_on"));
    }

    @Test
    public void compliance_createsCorrectStage() {
        Map<String, Object> stage = StageBuilder.compliance("soc2,iso27001").build();

        assertEquals("compliance", stage.get("name"));
        assertEquals("compliance", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("soc2,iso27001", config.get("frameworks"));
    }

    @Test
    public void report_createsCorrectStage() {
        Map<String, Object> stage = StageBuilder.report("json", "output.json").build();

        assertEquals("report", stage.get("name"));
        assertEquals("report", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("json", config.get("format"));
        assertEquals("output.json", config.get("output"));
    }

    @Test
    public void scan_createsCustomStage() {
        Map<String, Object> stage = StageBuilder.scan("custom-scan", "custom-scanner").build();

        assertEquals("custom-scan", stage.get("name"));
        assertEquals("scan", stage.get("kind"));

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");
        assertEquals("custom-scanner", config.get("scanner"));
    }

    @Test
    public void dependsOn_withList_setsDependencies() {
        List<String> deps = Arrays.asList("stage1", "stage2", "stage3");
        Map<String, Object> stage = StageBuilder.policy("high")
                .dependsOn(deps)
                .build();

        @SuppressWarnings("unchecked")
        List<String> dependsOn = (List<String>) stage.get("depends_on");

        assertNotNull(dependsOn);
        assertEquals(3, dependsOn.size());
        assertTrue(dependsOn.contains("stage1"));
        assertTrue(dependsOn.contains("stage2"));
        assertTrue(dependsOn.contains("stage3"));
    }

    @Test
    public void dependsOn_withVarargs_setsDependencies() {
        Map<String, Object> stage = StageBuilder.policy("high")
                .dependsOn("stage1", "stage2")
                .build();

        @SuppressWarnings("unchecked")
        List<String> dependsOn = (List<String>) stage.get("depends_on");

        assertNotNull(dependsOn);
        assertEquals(2, dependsOn.size());
        assertTrue(dependsOn.contains("stage1"));
        assertTrue(dependsOn.contains("stage2"));
    }

    @Test
    public void timeout_overridesDefault() {
        Map<String, Object> stage = StageBuilder.secrets()
                .timeout("15m")
                .build();

        assertEquals("15m", stage.get("timeout"));
    }

    @Test
    public void config_addsMultipleEntries() {
        Map<String, Object> stage = StageBuilder.scan("test", "scanner")
                .config("key1", "value1")
                .config("key2", "value2")
                .build();

        @SuppressWarnings("unchecked")
        Map<String, String> config = (Map<String, String>) stage.get("config");

        assertEquals("scanner", config.get("scanner"));
        assertEquals("value1", config.get("key1"));
        assertEquals("value2", config.get("key2"));
    }

    @Test
    public void getName_returnsCorrectName() {
        StageBuilder builder = StageBuilder.secrets();
        assertEquals("secrets", builder.getName());
    }
}
