package com.devsec.bamboo.report.servlet;

import com.atlassian.bamboo.plan.PlanKeys;
import com.atlassian.bamboo.plan.PlanResultKey;
import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.resultsummary.ResultsSummaryManager;
import com.atlassian.sal.api.component.ComponentLocator;
import com.devsec.bamboo.report.model.DevSecFinding;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.model.SeveritySummary;
import com.devsec.bamboo.report.storage.DevSecReportStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

/**
 * Servlet for displaying the DevSec security report.
 * URL pattern: /plugins/servlet/devsec/security?buildKey=PROJ-PLAN-123
 */
public class SecurityReportServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger log = LoggerFactory.getLogger(SecurityReportServlet.class);

    private volatile DevSecReportStorageService reportStorage;
    private volatile ResultsSummaryManager resultsSummaryManager;

    public SecurityReportServlet() {
        // Default constructor required for servlet instantiation
    }

    private DevSecReportStorageService getReportStorage() {
        if (reportStorage == null) {
            synchronized (this) {
                if (reportStorage == null) {
                    reportStorage = ComponentLocator.getComponent(DevSecReportStorageService.class);
                }
            }
        }
        return reportStorage;
    }

    private ResultsSummaryManager getResultsSummaryManager() {
        if (resultsSummaryManager == null) {
            synchronized (this) {
                if (resultsSummaryManager == null) {
                    resultsSummaryManager = ComponentLocator.getComponent(ResultsSummaryManager.class);
                }
            }
        }
        return resultsSummaryManager;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String buildKey = request.getParameter("buildKey");

        log.info("Security report servlet called with buildKey: {}", buildKey);

        if (buildKey == null || buildKey.isEmpty()) {
            renderError(request, response, "Missing buildKey parameter");
            return;
        }

        try {
            PlanResultKey planResultKey = PlanKeys.getPlanResultKey(buildKey);
            ResultsSummary resultsSummary = getResultsSummaryManager().getResultsSummary(planResultKey);

            if (resultsSummary == null) {
                renderError(request, response, "Build result not found: " + buildKey);
                return;
            }

            DevSecReport report = getReportStorage().getReport(resultsSummary);
            if (report == null) {
                renderNoReport(request, response, buildKey);
                return;
            }

            renderReport(request, response, buildKey, report);

        } catch (Exception e) {
            log.error("Error loading security report for: {}", buildKey, e);
            renderError(request, response, "Error loading report: " + e.getMessage());
        }
    }

    private void renderReport(HttpServletRequest request, HttpServletResponse response, String buildKey, DevSecReport report) throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String contextPath = request.getContextPath();

        SeveritySummary summary = report.getSummary();
        List<DevSecFinding> findings = report.getFindingsSortedBySeverity();

        out.println("<!DOCTYPE html>");
        out.println("<html>");
        out.println("<head>");
        out.println("<title>Security Report - " + escapeHtml(buildKey) + "</title>");
        out.println("<link rel=\"stylesheet\" href=\"" + contextPath + "/s/en_US/84100/4dfd53/2/_/download/batch/com.atlassian.auiplugin:aui-css/com.atlassian.auiplugin:aui-css.css\" type=\"text/css\" />");
        out.println("<style>");
        out.println(getStyles());
        out.println("</style>");
        out.println("</head>");
        out.println("<body class=\"aui-page-focused aui-page-focused-large\">");

        // Main content
        out.println("<div id=\"content\">");
        out.println("<div class=\"aui-page-panel\"><div class=\"aui-page-panel-inner\"><section class=\"aui-page-panel-content\">");

        // Header with title and back link
        out.println("<div class=\"devsec-header\">");
        out.println("<h2>Security Scan Report</h2>");
        out.println("<span class=\"devsec-build-info\">Build: <strong>" + escapeHtml(buildKey) + "</strong></span>");
        out.println("</div>");

        // Summary cards
        out.println("<div class=\"devsec-summary-grid\">");
        renderSummaryCard(out, "Critical", summary.getCritical(), "critical");
        renderSummaryCard(out, "High", summary.getHigh(), "high");
        renderSummaryCard(out, "Medium", summary.getMedium(), "medium");
        renderSummaryCard(out, "Low", summary.getLow(), "low");
        renderSummaryCard(out, "Info", summary.getInfo(), "info");
        renderSummaryCard(out, "Total", summary.getTotal(), "total");
        out.println("</div>");

        // Scanners run
        List<String> scanners = report.getScannersRunList();
        if (!scanners.isEmpty()) {
            out.println("<div class=\"devsec-scanners\">");
            out.println("<strong>Scanners:</strong> ");
            for (int i = 0; i < scanners.size(); i++) {
                if (i > 0) out.print(", ");
                out.print("<span class=\"aui-lozenge\">" + escapeHtml(scanners.get(i)) + "</span>");
            }
            out.println("</div>");
        }

        // Findings table
        if (!findings.isEmpty()) {
            out.println("<div class=\"devsec-findings-section\">");
            out.println("<h3>Findings (" + findings.size() + ")</h3>");
            out.println("<table class=\"devsec-findings-table\">");
            out.println("<thead><tr>");
            out.println("<th style=\"width: 100px;\">Severity</th>");
            out.println("<th>Finding</th>");
            out.println("<th style=\"width: 100px;\">Scanner</th>");
            out.println("<th style=\"width: 280px;\">Location</th>");
            out.println("<th style=\"width: 150px;\">Rule</th>");
            out.println("</tr></thead>");
            out.println("<tbody>");

            for (DevSecFinding finding : findings) {
                String severityLower = finding.getSeverity() != null ? finding.getSeverity().toLowerCase() : "info";
                out.println("<tr>");
                out.println("<td><span class=\"devsec-severity-badge devsec-severity-" + escapeHtml(severityLower) + "\">" + escapeHtml(finding.getSeverity()) + "</span></td>");
                out.println("<td>");
                out.println("<div class=\"devsec-finding-title\">" + escapeHtml(finding.getTitle()) + "</div>");
                if (finding.getDescription() != null && !finding.getDescription().isEmpty()) {
                    out.println("<div class=\"devsec-description\">" + escapeHtml(truncate(finding.getDescription(), 200)) + "</div>");
                }
                out.println("</td>");
                out.println("<td><span class=\"devsec-scanner-name\">" + escapeHtml(finding.getScanner()) + "</span></td>");
                out.println("<td><span class=\"devsec-location\">" + escapeHtml(finding.getLocation()) + "</span></td>");
                out.println("<td><span class=\"devsec-rule\">" + escapeHtml(finding.getRuleId() != null ? finding.getRuleId() : "-") + "</span></td>");
                out.println("</tr>");
            }

            out.println("</tbody></table>");
            out.println("</div>");
        } else {
            out.println("<div class=\"devsec-success\">");
            out.println("<div class=\"devsec-success-icon\">✅</div>");
            out.println("<h3>No Security Findings!</h3>");
            out.println("<p>The security scan completed successfully without detecting any issues.</p>");
            out.println("</div>");
        }

        // Back link
        out.println("<div style=\"margin-top: 32px; padding-top: 24px; border-top: 1px solid #e1e4e8;\">");
        out.println("<a href=\"" + contextPath + "/browse/" + escapeHtml(buildKey) + "\" class=\"devsec-back-link\">← Back to Build Results</a>");
        out.println("</div>");

        out.println("</section></div></div>");
        out.println("</div>");
        out.println("</body></html>");
    }

    private void renderSummaryCard(PrintWriter out, String label, int count, String severity) {
        out.println("<div class=\"devsec-summary-card devsec-" + severity + "\">");
        out.println("<div class=\"devsec-count\">" + count + "</div>");
        out.println("<div class=\"devsec-label\">" + label + "</div>");
        out.println("</div>");
    }

    private void renderNoReport(HttpServletRequest request, HttpServletResponse response, String buildKey) throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String contextPath = request.getContextPath();

        out.println("<!DOCTYPE html><html><head><title>No Security Report</title>");
        out.println("<link rel=\"stylesheet\" href=\"" + contextPath + "/s/en_US/84100/4dfd53/2/_/download/batch/com.atlassian.auiplugin:aui-css/com.atlassian.auiplugin:aui-css.css\" type=\"text/css\" />");
        out.println("</head><body class=\"aui-page-focused\">");
        out.println("<div id=\"content\"><div class=\"aui-page-panel\"><div class=\"aui-page-panel-inner\"><section class=\"aui-page-panel-content\">");
        out.println("<div class=\"aui-message aui-message-info\">");
        out.println("<p class=\"title\">No Security Report Available</p>");
        out.println("<p>No security scan report was found for build <strong>" + escapeHtml(buildKey) + "</strong>.</p>");
        out.println("<p>This could mean the DevSec task did not run or did not generate a report.</p>");
        out.println("</div>");
        out.println("<p><a href=\"" + contextPath + "/browse/" + escapeHtml(buildKey) + "\" class=\"aui-button\">← Back to Build</a></p>");
        out.println("</section></div></div></div></body></html>");
    }

    private void renderError(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        PrintWriter out = response.getWriter();
        String contextPath = request.getContextPath();

        out.println("<!DOCTYPE html><html><head><title>Error</title>");
        out.println("<link rel=\"stylesheet\" href=\"" + contextPath + "/s/en_US/84100/4dfd53/2/_/download/batch/com.atlassian.auiplugin:aui-css/com.atlassian.auiplugin:aui-css.css\" type=\"text/css\" />");
        out.println("</head><body class=\"aui-page-focused\">");
        out.println("<div id=\"content\"><div class=\"aui-page-panel\"><div class=\"aui-page-panel-inner\"><section class=\"aui-page-panel-content\">");
        out.println("<div class=\"aui-message aui-message-error\">");
        out.println("<p class=\"title\">Error Loading Security Report</p>");
        out.println("<p>" + escapeHtml(message) + "</p>");
        out.println("</div>");
        out.println("<p><a href=\"" + contextPath + "/\" class=\"aui-button\">← Home</a></p>");
        out.println("</section></div></div></div></body></html>");
    }

    private String getStyles() {
        return "/* Base styles */\n" +
               "body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, sans-serif; background: #f4f5f7; }\n" +
               ".aui-page-panel { background: white; border-radius: 8px; box-shadow: 0 1px 3px rgba(0,0,0,0.12), 0 1px 2px rgba(0,0,0,0.08); margin: 24px auto; max-width: 1400px; }\n" +
               ".aui-page-panel-content { padding: 32px 40px; }\n" +
               "\n" +
               "/* Header */\n" +
               ".devsec-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 32px; padding-bottom: 24px; border-bottom: 1px solid #e1e4e8; }\n" +
               ".devsec-header h2 { margin: 0; font-size: 28px; font-weight: 600; color: #172b4d; display: flex; align-items: center; gap: 12px; }\n" +
               ".devsec-header h2::before { content: '\\1F6E1'; font-size: 32px; }\n" +
               ".devsec-build-info { color: #6b778c; font-size: 14px; background: #f4f5f7; padding: 8px 16px; border-radius: 20px; }\n" +
               "\n" +
               "/* Summary Cards */\n" +
               ".devsec-summary-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 16px; margin: 24px 0 32px 0; }\n" +
               ".devsec-summary-card { padding: 20px; border-radius: 12px; text-align: center; transition: transform 0.2s, box-shadow 0.2s; cursor: default; position: relative; overflow: hidden; }\n" +
               ".devsec-summary-card:hover { transform: translateY(-2px); box-shadow: 0 4px 12px rgba(0,0,0,0.15); }\n" +
               ".devsec-summary-card .devsec-count { font-size: 36px; font-weight: 700; line-height: 1.2; }\n" +
               ".devsec-summary-card .devsec-label { font-size: 11px; text-transform: uppercase; letter-spacing: 0.5px; margin-top: 8px; font-weight: 600; opacity: 0.9; }\n" +
               ".devsec-critical { background: linear-gradient(135deg, #ff4757 0%, #c0392b 100%); color: white; }\n" +
               ".devsec-high { background: linear-gradient(135deg, #ff6b35 0%, #e55039 100%); color: white; }\n" +
               ".devsec-medium { background: linear-gradient(135deg, #ffc048 0%, #f39c12 100%); color: #1a1a2e; }\n" +
               ".devsec-low { background: linear-gradient(135deg, #26de81 0%, #20bf6b 100%); color: white; }\n" +
               ".devsec-info { background: linear-gradient(135deg, #54a0ff 0%, #2e86de 100%); color: white; }\n" +
               ".devsec-total { background: linear-gradient(135deg, #576574 0%, #222f3e 100%); color: white; }\n" +
               "\n" +
               "/* Scanners section */\n" +
               ".devsec-scanners { margin: 24px 0; padding: 16px 20px; background: #f8f9fa; border-radius: 8px; border-left: 4px solid #0052cc; }\n" +
               ".devsec-scanners strong { color: #172b4d; }\n" +
               ".devsec-scanners .aui-lozenge { margin-left: 8px; background: #0052cc; color: white; padding: 4px 10px; border-radius: 12px; font-size: 12px; font-weight: 500; }\n" +
               "\n" +
               "/* Findings Table */\n" +
               ".devsec-findings-section { margin-top: 32px; }\n" +
               ".devsec-findings-section h3 { font-size: 18px; font-weight: 600; color: #172b4d; margin-bottom: 16px; display: flex; align-items: center; gap: 8px; }\n" +
               ".devsec-findings-section h3::before { content: '\\26A0'; }\n" +
               ".devsec-findings-table { width: 100%; border-collapse: separate; border-spacing: 0; border-radius: 8px; overflow: hidden; box-shadow: 0 1px 3px rgba(0,0,0,0.1); }\n" +
               ".devsec-findings-table thead { background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); }\n" +
               ".devsec-findings-table th { padding: 14px 16px; text-align: left; font-weight: 600; color: white; font-size: 12px; text-transform: uppercase; letter-spacing: 0.5px; }\n" +
               ".devsec-findings-table td { padding: 16px; vertical-align: top; border-bottom: 1px solid #e9ecef; background: white; }\n" +
               ".devsec-findings-table tbody tr:hover td { background: #f8f9ff; }\n" +
               ".devsec-findings-table tbody tr:last-child td { border-bottom: none; }\n" +
               "\n" +
               "/* Severity badges */\n" +
               ".devsec-severity-badge { display: inline-flex; align-items: center; padding: 6px 12px; border-radius: 20px; font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; }\n" +
               ".devsec-severity-critical { background: #ff4757; color: white; }\n" +
               ".devsec-severity-high { background: #ff6b35; color: white; }\n" +
               ".devsec-severity-medium { background: #ffc048; color: #1a1a2e; }\n" +
               ".devsec-severity-low { background: #26de81; color: white; }\n" +
               ".devsec-severity-info { background: #54a0ff; color: white; }\n" +
               "\n" +
               "/* Finding details */\n" +
               ".devsec-finding-title { font-weight: 600; color: #172b4d; margin-bottom: 4px; }\n" +
               ".devsec-description { color: #6b778c; font-size: 13px; line-height: 1.5; margin-top: 6px; }\n" +
               ".devsec-location { font-family: 'SF Mono', Monaco, 'Courier New', monospace; font-size: 12px; color: #5243aa; background: #f4f5f7; padding: 4px 8px; border-radius: 4px; word-break: break-all; }\n" +
               ".devsec-rule { font-family: 'SF Mono', Monaco, 'Courier New', monospace; font-size: 12px; color: #0052cc; background: #deebff; padding: 4px 8px; border-radius: 4px; }\n" +
               ".devsec-scanner-name { font-size: 13px; color: #505f79; }\n" +
               "\n" +
               "/* Success message */\n" +
               ".devsec-success { text-align: center; padding: 48px 24px; }\n" +
               ".devsec-success-icon { font-size: 64px; margin-bottom: 16px; }\n" +
               ".devsec-success h3 { color: #00875a; font-size: 24px; margin-bottom: 8px; }\n" +
               ".devsec-success p { color: #6b778c; font-size: 16px; }\n" +
               "\n" +
               "/* Back button */\n" +
               ".devsec-back-link { display: inline-flex; align-items: center; gap: 8px; color: #0052cc; text-decoration: none; font-weight: 500; padding: 10px 20px; border-radius: 6px; transition: background 0.2s; }\n" +
               ".devsec-back-link:hover { background: #deebff; text-decoration: none; }\n" +
               "\n" +
               "/* Legacy lozenge overrides */\n" +
               ".aui-lozenge-error { background: #ff4757 !important; color: white !important; }\n" +
               ".aui-lozenge-moved { background: #ff6b35 !important; color: white !important; }\n" +
               ".aui-lozenge-current { background: #ffc048 !important; color: #1a1a2e !important; }\n" +
               ".aui-lozenge-success { background: #26de81 !important; color: white !important; }\n";
    }

    private String getSeverityLozengeClass(String severity) {
        if (severity == null) return "";
        switch (severity.toLowerCase()) {
            case "critical": return "error";
            case "high": return "moved";
            case "medium": return "current";
            case "low": return "success";
            default: return "";
        }
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength) + "...";
    }
}
