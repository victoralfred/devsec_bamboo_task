package com.devsec.bamboo.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fluent builder for constructing DevSec pipeline stages.
 * Provides static factory methods for common stage types.
 */
public class StageBuilder {

    private String name;
    private String kind;
    private Map<String, String> config = new LinkedHashMap<>();
    private String timeout;
    private List<String> dependsOn = new ArrayList<>();

    private StageBuilder() {
    }

    /**
     * Creates a scan stage for secret detection using gitleaks.
     */
    public static StageBuilder secrets() {
        return new StageBuilder()
                .name("secrets")
                .kind("scan")
                .config("scanner", "gitleaks")
                .timeout("5m");
    }

    /**
     * Creates a scan stage for SAST scanning using semgrep.
     */
    public static StageBuilder sast() {
        return new StageBuilder()
                .name("sast")
                .kind("scan")
                .config("scanner", "semgrep")
                .timeout("10m");
    }

    /**
     * Creates a scan stage for vulnerability scanning using trivy.
     */
    public static StageBuilder vulnerabilities() {
        return new StageBuilder()
                .name("vulnerabilities")
                .kind("scan")
                .config("scanner", "trivy")
                .timeout("10m");
    }

    /**
     * Creates a scan stage for dependency vulnerability scanning using osv.
     */
    public static StageBuilder dependencies() {
        return new StageBuilder()
                .name("dependencies")
                .kind("scan")
                .config("scanner", "osv")
                .timeout("5m");
    }

    /**
     * Creates a policy evaluation stage.
     */
    public static StageBuilder policy(String failOn) {
        return new StageBuilder()
                .name("policy-check")
                .kind("policy")
                .config("policy_dir", "./policies")
                .config("fail_on", failOn);
    }

    /**
     * Creates a compliance mapping stage.
     */
    public static StageBuilder compliance(String frameworks) {
        return new StageBuilder()
                .name("compliance")
                .kind("compliance")
                .config("frameworks", frameworks);
    }

    /**
     * Creates a report generation stage.
     */
    public static StageBuilder report(String format, String output) {
        return new StageBuilder()
                .name("report")
                .kind("report")
                .config("format", format)
                .config("output", output);
    }

    /**
     * Creates a custom scan stage with specified scanner.
     */
    public static StageBuilder scan(String name, String scanner) {
        return new StageBuilder()
                .name(name)
                .kind("scan")
                .config("scanner", scanner);
    }

    public StageBuilder name(String name) {
        this.name = name;
        return this;
    }

    public StageBuilder kind(String kind) {
        this.kind = kind;
        return this;
    }

    public StageBuilder config(String key, String value) {
        this.config.put(key, value);
        return this;
    }

    public StageBuilder timeout(String timeout) {
        this.timeout = timeout;
        return this;
    }

    public StageBuilder dependsOn(List<String> stages) {
        this.dependsOn = new ArrayList<>(stages);
        return this;
    }

    public StageBuilder dependsOn(String... stages) {
        this.dependsOn = new ArrayList<>();
        for (String stage : stages) {
            this.dependsOn.add(stage);
        }
        return this;
    }

    /**
     * Builds the stage as a Map suitable for YAML serialization.
     */
    public Map<String, Object> build() {
        Map<String, Object> stage = new LinkedHashMap<>();
        stage.put("name", name);
        stage.put("kind", kind);

        if (!config.isEmpty()) {
            stage.put("config", new LinkedHashMap<>(config));
        }

        if (timeout != null && !timeout.isEmpty()) {
            stage.put("timeout", timeout);
        }

        if (!dependsOn.isEmpty()) {
            stage.put("depends_on", new ArrayList<>(dependsOn));
        }

        return stage;
    }

    public String getName() {
        return name;
    }
}
