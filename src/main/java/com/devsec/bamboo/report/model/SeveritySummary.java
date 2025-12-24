package com.devsec.bamboo.report.model;

import java.io.Serializable;
import java.util.List;

/**
 * Summary of findings by severity level.
 */
public class SeveritySummary implements Serializable {

    private static final long serialVersionUID = 1L;

    private int critical;
    private int high;
    private int medium;
    private int low;
    private int info;
    private int total;

    public SeveritySummary() {
    }

    public SeveritySummary(int critical, int high, int medium, int low, int info) {
        this.critical = critical;
        this.high = high;
        this.medium = medium;
        this.low = low;
        this.info = info;
        this.total = critical + high + medium + low + info;
    }

    /**
     * Creates a SeveritySummary from a list of findings.
     */
    public static SeveritySummary fromFindings(List<DevSecFinding> findings) {
        if (findings == null || findings.isEmpty()) {
            return new SeveritySummary(0, 0, 0, 0, 0);
        }

        int critical = 0, high = 0, medium = 0, low = 0, info = 0;

        for (DevSecFinding finding : findings) {
            String severity = finding.getSeverity();
            if (severity == null) {
                info++;
                continue;
            }
            switch (severity.toLowerCase()) {
                case "critical":
                    critical++;
                    break;
                case "high":
                    high++;
                    break;
                case "medium":
                    medium++;
                    break;
                case "low":
                    low++;
                    break;
                default:
                    info++;
                    break;
            }
        }

        return new SeveritySummary(critical, high, medium, low, info);
    }

    public int getCritical() {
        return critical;
    }

    public void setCritical(int critical) {
        this.critical = critical;
        recalculateTotal();
    }

    public int getHigh() {
        return high;
    }

    public void setHigh(int high) {
        this.high = high;
        recalculateTotal();
    }

    public int getMedium() {
        return medium;
    }

    public void setMedium(int medium) {
        this.medium = medium;
        recalculateTotal();
    }

    public int getLow() {
        return low;
    }

    public void setLow(int low) {
        this.low = low;
        recalculateTotal();
    }

    public int getInfo() {
        return info;
    }

    public void setInfo(int info) {
        this.info = info;
        recalculateTotal();
    }

    public int getTotal() {
        return total;
    }

    private void recalculateTotal() {
        this.total = critical + high + medium + low + info;
    }

    /**
     * Returns true if there are any critical or high severity findings.
     */
    public boolean hasHighSeverity() {
        return critical > 0 || high > 0;
    }

    /**
     * Returns true if there are any findings at all.
     */
    public boolean hasFindings() {
        return total > 0;
    }

    @Override
    public String toString() {
        return "SeveritySummary{" +
                "critical=" + critical +
                ", high=" + high +
                ", medium=" + medium +
                ", low=" + low +
                ", info=" + info +
                ", total=" + total +
                '}';
    }
}
