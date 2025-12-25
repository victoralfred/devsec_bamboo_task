package com.devsec.bamboo.config;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Tests for PolicyGenerator.
 */
public class PolicyGeneratorTest {

    private PolicyGenerator generator;

    @Before
    public void setUp() {
        generator = new PolicyGenerator();
    }

    @Test
    public void testGeneratePolicyWithCriticalSeverity() {
        String policy = generator.generateSecurityPolicy("critical");

        assertNotNull(policy);
        assertTrue("Should contain package declaration", policy.contains("package devsec.security"));
        assertTrue("Should contain allow rule", policy.contains("default allow := false"));
        assertTrue("Should check critical findings", policy.contains("count(critical_findings) == 0"));
        assertFalse("Should not check high findings in allow rule",
                policy.contains("count(high_findings) == 0") &&
                        policy.indexOf("count(high_findings) == 0") < policy.indexOf("allow if"));
    }

    @Test
    public void testGeneratePolicyWithHighSeverity() {
        String policy = generator.generateSecurityPolicy("high");

        assertNotNull(policy);
        assertTrue("Should contain package declaration", policy.contains("package devsec.security"));
        assertTrue("Should check critical findings", policy.contains("count(critical_findings) == 0"));
        assertTrue("Should check high findings", policy.contains("count(high_findings) == 0"));
    }

    @Test
    public void testGeneratePolicyWithMediumSeverity() {
        String policy = generator.generateSecurityPolicy("medium");

        assertNotNull(policy);
        assertTrue("Should check critical findings", policy.contains("count(critical_findings) == 0"));
        assertTrue("Should check high findings", policy.contains("count(high_findings) == 0"));
        assertTrue("Should check medium findings", policy.contains("count(medium_findings) == 0"));
    }

    @Test
    public void testGeneratePolicyWithLowSeverity() {
        String policy = generator.generateSecurityPolicy("low");

        assertNotNull(policy);
        assertTrue("Should check critical findings", policy.contains("count(critical_findings) == 0"));
        assertTrue("Should check high findings", policy.contains("count(high_findings) == 0"));
        assertTrue("Should check medium findings", policy.contains("count(medium_findings) == 0"));
        assertTrue("Should check low findings", policy.contains("count(low_findings) == 0"));
    }

    @Test
    public void testGeneratePolicyWithNullSeverityDefaultsToHigh() {
        String policy = generator.generateSecurityPolicy(null);

        assertNotNull(policy);
        assertTrue("Should check critical findings", policy.contains("count(critical_findings) == 0"));
        assertTrue("Should check high findings", policy.contains("count(high_findings) == 0"));
    }

    @Test
    public void testGeneratePolicyWithEmptySeverityDefaultsToHigh() {
        String policy = generator.generateSecurityPolicy("");

        assertNotNull(policy);
        assertTrue("Should check critical findings", policy.contains("count(critical_findings) == 0"));
        assertTrue("Should check high findings", policy.contains("count(high_findings) == 0"));
    }

    @Test
    public void testGeneratePolicyContainsFindingCollectors() {
        String policy = generator.generateSecurityPolicy("high");

        assertTrue("Should define critical_findings", policy.contains("critical_findings contains finding"));
        assertTrue("Should define high_findings", policy.contains("high_findings contains finding"));
        assertTrue("Should define medium_findings", policy.contains("medium_findings contains finding"));
        assertTrue("Should define low_findings", policy.contains("low_findings contains finding"));
    }

    @Test
    public void testGeneratePolicyContainsSummary() {
        String policy = generator.generateSecurityPolicy("high");

        assertTrue("Should contain summary", policy.contains("summary :="));
        assertTrue("Should include total_findings in summary", policy.contains("\"total_findings\""));
        assertTrue("Should include passed in summary", policy.contains("\"passed\": allow"));
    }

    @Test
    public void testGeneratePolicyContainsDenyRules() {
        String policy = generator.generateSecurityPolicy("high");

        assertTrue("Should contain deny rules", policy.contains("deny contains msg"));
        assertTrue("Should have critical deny message", policy.contains("Critical finding"));
        assertTrue("Should have high deny message", policy.contains("High severity finding"));
    }

    @Test
    public void testGeneratePolicyIsValidRego() {
        String policy = generator.generateSecurityPolicy("high");

        assertTrue("Should import rego.v1", policy.contains("import rego.v1"));
        assertTrue("Should use proper Rego syntax for contains",
                policy.contains("contains finding if"));
    }
}
