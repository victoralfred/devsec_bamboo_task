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

        // Header
        out.println("<header id=\"header\" role=\"banner\">");
        out.println("<nav class=\"aui-header aui-dropdown2-trigger-group\">");
        out.println("<div class=\"aui-header-primary\"><h1><a href=\"" + contextPath + "/browse/" + escapeHtml(buildKey) + "\">← Back to Build #" + escapeHtml(buildKey) + "</a></h1></div>");
        out.println("</nav>");
        out.println("</header>");

        // Main content
        out.println("<div id=\"content\">");
        out.println("<div class=\"aui-page-panel\"><div class=\"aui-page-panel-inner\"><section class=\"aui-page-panel-content\">");

        // Title
        out.println("<h2>Security Scan Report</h2>");
        out.println("<p class=\"devsec-build-info\">Build: <strong>" + escapeHtml(buildKey) + "</strong></p>");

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
            out.println("<h3>Findings (" + findings.size() + ")</h3>");
            out.println("<table class=\"aui devsec-findings-table\">");
            out.println("<thead><tr>");
            out.println("<th>Severity</th>");
            out.println("<th>Title</th>");
            out.println("<th>Scanner</th>");
            out.println("<th>Location</th>");
            out.println("<th>Rule</th>");
            out.println("</tr></thead>");
            out.println("<tbody>");

            for (DevSecFinding finding : findings) {
                out.println("<tr class=\"devsec-severity-" + escapeHtml(finding.getSeverity().toLowerCase()) + "\">");
                out.println("<td><span class=\"aui-lozenge aui-lozenge-" + getSeverityLozengeClass(finding.getSeverity()) + "\">" + escapeHtml(finding.getSeverity()) + "</span></td>");
                out.println("<td><strong>" + escapeHtml(finding.getTitle()) + "</strong>");
                if (finding.getDescription() != null && !finding.getDescription().isEmpty()) {
                    out.println("<br/><small class=\"devsec-description\">" + escapeHtml(truncate(finding.getDescription(), 150)) + "</small>");
                }
                out.println("</td>");
                out.println("<td>" + escapeHtml(finding.getScanner()) + "</td>");
                out.println("<td class=\"devsec-location\"><code>" + escapeHtml(finding.getLocation()) + "</code></td>");
                out.println("<td><code>" + escapeHtml(finding.getRuleId() != null ? finding.getRuleId() : "-") + "</code></td>");
                out.println("</tr>");
            }

            out.println("</tbody></table>");
        } else {
            out.println("<div class=\"aui-message aui-message-success\">");
            out.println("<p class=\"title\">No security findings!</p>");
            out.println("<p>The security scan completed without detecting any issues.</p>");
            out.println("</div>");
        }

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
        return ".devsec-summary-grid { display: flex; gap: 16px; margin: 24px 0; flex-wrap: wrap; }\n" +
               ".devsec-summary-card { padding: 16px 24px; border-radius: 4px; text-align: center; min-width: 100px; }\n" +
               ".devsec-summary-card .devsec-count { font-size: 28px; font-weight: bold; }\n" +
               ".devsec-summary-card .devsec-label { font-size: 12px; text-transform: uppercase; margin-top: 4px; }\n" +
               ".devsec-critical { background: #ffebe6; color: #de350b; }\n" +
               ".devsec-high { background: #fff4e5; color: #ff8b00; }\n" +
               ".devsec-medium { background: #fff3e0; color: #ff991f; }\n" +
               ".devsec-low { background: #e3fcef; color: #00875a; }\n" +
               ".devsec-info { background: #deebff; color: #0052cc; }\n" +
               ".devsec-total { background: #f4f5f7; color: #172b4d; }\n" +
               ".devsec-findings-table { margin-top: 24px; }\n" +
               ".devsec-findings-table td { vertical-align: top; }\n" +
               ".devsec-location { font-size: 12px; word-break: break-all; }\n" +
               ".devsec-description { color: #6b778c; }\n" +
               ".devsec-scanners { margin: 16px 0; }\n" +
               ".devsec-build-info { color: #6b778c; margin-bottom: 24px; }\n" +
               ".aui-lozenge-error { background: #de350b; color: white; }\n" +
               ".aui-lozenge-moved { background: #ff8b00; color: white; }\n" +
               ".aui-lozenge-current { background: #ff991f; color: white; }\n" +
               ".aui-lozenge-success { background: #00875a; color: white; }\n";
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
