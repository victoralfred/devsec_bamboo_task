package com.devsec.bamboo.report.model;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Tests for DevSecFinding deduplication logic.
 */
public class DevSecFindingTest {

    @Test
    public void testContentHash_sameContent_sameHash() {
        DevSecFinding finding1 = DevSecFinding.builder()
                .id("1")
                .title("SQL Injection")
                .description("SQL injection vulnerability")
                .filePath("src/main/java/App.java")
                .startLine(10)
                .severity("high")
                .build();

        DevSecFinding finding2 = DevSecFinding.builder()
                .id("2")  // Different ID
                .title("SQL Injection")
                .description("SQL injection vulnerability")
                .filePath("src/main/java/App.java")
                .startLine(10)
                .severity("high")
                .build();

        assertEquals("Same content should have same hash",
                finding1.getContentHash(), finding2.getContentHash());
    }

    @Test
    public void testContentHash_differentContent_differentHash() {
        DevSecFinding finding1 = DevSecFinding.builder()
                .title("SQL Injection")
                .filePath("src/main/java/App.java")
                .startLine(10)
                .severity("high")
                .build();

        DevSecFinding finding2 = DevSecFinding.builder()
                .title("XSS Vulnerability")
                .filePath("src/main/java/App.java")
                .startLine(10)
                .severity("high")
                .build();

        assertNotEquals("Different content should have different hash",
                finding1.getContentHash(), finding2.getContentHash());
    }

    @Test
    public void testContentHash_caseInsensitive() {
        DevSecFinding finding1 = DevSecFinding.builder()
                .title("SQL Injection")
                .filePath("src/main/java/App.java")
                .severity("HIGH")
                .build();

        DevSecFinding finding2 = DevSecFinding.builder()
                .title("sql injection")
                .filePath("SRC/MAIN/JAVA/APP.JAVA")
                .severity("high")
                .build();

        assertEquals("Content hash should be case insensitive",
                finding1.getContentHash(), finding2.getContentHash());
    }

    @Test
    public void testEquals_sameContent_areEqual() {
        DevSecFinding finding1 = DevSecFinding.builder()
                .id("1")
                .title("Secret detected")
                .filePath("config.json")
                .startLine(5)
                .severity("critical")
                .build();

        DevSecFinding finding2 = DevSecFinding.builder()
                .id("99")  // Different ID
                .title("Secret detected")
                .filePath("config.json")
                .startLine(5)
                .severity("critical")
                .build();

        assertEquals("Findings with same content should be equal", finding1, finding2);
    }

    @Test
    public void testEquals_differentContent_notEqual() {
        DevSecFinding finding1 = DevSecFinding.builder()
                .title("Secret detected")
                .filePath("config.json")
                .startLine(5)
                .severity("critical")
                .build();

        DevSecFinding finding2 = DevSecFinding.builder()
                .title("Secret detected")
                .filePath("config.json")
                .startLine(10)  // Different line
                .severity("critical")
                .build();

        assertNotEquals("Findings with different content should not be equal", finding1, finding2);
    }

    @Test
    public void testHashCode_sameContent_sameHashCode() {
        DevSecFinding finding1 = DevSecFinding.builder()
                .title("Vulnerability")
                .filePath("test.java")
                .startLine(1)
                .severity("medium")
                .build();

        DevSecFinding finding2 = DevSecFinding.builder()
                .title("Vulnerability")
                .filePath("test.java")
                .startLine(1)
                .severity("medium")
                .build();

        assertEquals("Same content should have same hashCode",
                finding1.hashCode(), finding2.hashCode());
    }

    @Test
    public void testReport_getUniqueFindings_removesDuplicates() {
        DevSecReport report = DevSecReport.builder()
                .addFinding(DevSecFinding.builder()
                        .id("1")
                        .title("SQL Injection")
                        .filePath("App.java")
                        .startLine(10)
                        .severity("high")
                        .build())
                .addFinding(DevSecFinding.builder()
                        .id("2")
                        .title("SQL Injection")  // Duplicate
                        .filePath("App.java")
                        .startLine(10)
                        .severity("high")
                        .build())
                .addFinding(DevSecFinding.builder()
                        .id("3")
                        .title("XSS")
                        .filePath("Web.java")
                        .startLine(20)
                        .severity("medium")
                        .build())
                .build();

        assertEquals("Should have 3 total findings", 3, report.getFindings().size());
        assertEquals("Should have 2 unique findings", 2, report.getUniqueFindings().size());
        assertEquals("Unique count method should match", 2, report.getUniqueFindingsCount());
    }

    @Test
    public void testReport_getUniqueFindingsSortedBySeverity() {
        DevSecReport report = DevSecReport.builder()
                .addFinding(DevSecFinding.builder()
                        .title("Low issue")
                        .severity("low")
                        .build())
                .addFinding(DevSecFinding.builder()
                        .title("Critical issue")
                        .severity("critical")
                        .build())
                .addFinding(DevSecFinding.builder()
                        .title("High issue")
                        .severity("high")
                        .build())
                .build();

        List<DevSecFinding> sorted = report.getUniqueFindingsSortedBySeverity();

        assertEquals("First should be critical", "critical", sorted.get(0).getSeverity());
        assertEquals("Second should be high", "high", sorted.get(1).getSeverity());
        assertEquals("Third should be low", "low", sorted.get(2).getSeverity());
    }

    @Test
    public void testReport_getUniqueFindings_emptyReport() {
        DevSecReport report = DevSecReport.builder().build();

        assertTrue("Empty report should have empty unique findings",
                report.getUniqueFindings().isEmpty());
        assertEquals("Unique count should be 0", 0, report.getUniqueFindingsCount());
    }
}
