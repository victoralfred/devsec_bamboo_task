package com.devsec.bamboo.report.servlet;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.atlassian.bamboo.plan.PlanKeys;
import com.atlassian.bamboo.plan.PlanResultKey;
import com.atlassian.bamboo.resultsummary.ResultsSummary;
import com.atlassian.bamboo.resultsummary.ResultsSummaryManager;
import com.atlassian.bamboo.security.BambooPermissionManager;
import com.atlassian.bamboo.security.acegi.acls.BambooPermission;
import com.atlassian.bamboo.user.BambooAuthenticationContext;
import com.atlassian.sal.api.component.ComponentLocator;
import com.atlassian.user.User;
import com.devsec.bamboo.jira.model.JiraCachedStatus;
import com.devsec.bamboo.jira.model.JiraIssueMapping;
import com.devsec.bamboo.jira.model.JiraIssueType;
import com.devsec.bamboo.jira.model.JiraProject;
import com.devsec.bamboo.jira.service.JiraIntegrationService;
import com.devsec.bamboo.jira.storage.JiraMappingStorageService;
import com.devsec.bamboo.report.model.DevSecFinding;
import com.devsec.bamboo.report.model.DevSecReport;
import com.devsec.bamboo.report.model.SeveritySummary;
import com.devsec.bamboo.report.storage.DevSecReportStorageService;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Servlet for displaying the DevSec security report.
 * URL pattern: /plugins/servlet/devsec/security?buildKey=PROJ-PLAN-123
 */
public class SecurityReportServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger log = LoggerFactory.getLogger(SecurityReportServlet.class);
    private static final Gson GSON = new Gson();

    private volatile DevSecReportStorageService reportStorage;
    private volatile ResultsSummaryManager resultsSummaryManager;
    private volatile JiraIntegrationService jiraService;
    private volatile JiraMappingStorageService jiraMappingStorage;
    private volatile BambooAuthenticationContext authenticationContext;
    private volatile BambooPermissionManager permissionManager;

    public SecurityReportServlet() {
        // Default constructor required for servlet instantiation
    }

    private BambooAuthenticationContext getAuthenticationContext() {
        if (authenticationContext == null) {
            synchronized (this) {
                if (authenticationContext == null) {
                    authenticationContext = ComponentLocator.getComponent(BambooAuthenticationContext.class);
                }
            }
        }
        return authenticationContext;
    }

    private BambooPermissionManager getPermissionManager() {
        if (permissionManager == null) {
            synchronized (this) {
                if (permissionManager == null) {
                    permissionManager = ComponentLocator.getComponent(BambooPermissionManager.class);
                }
            }
        }
        return permissionManager;
    }

    /**
     * Checks if user is authenticated and has permission to view the build.
     * Returns true if access is allowed, false if denied (and response is already sent).
     */
    private boolean checkAuthentication(HttpServletRequest request, HttpServletResponse response,
                                         ResultsSummary resultsSummary) throws IOException {
        BambooAuthenticationContext authContext = getAuthenticationContext();

        if (authContext == null) {
            log.warn("Authentication context not available");
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Authentication service unavailable");
            return false;
        }

        User user = authContext.getUser();

        if (user == null) {
            log.info("Unauthenticated access attempt to security report");
            // Redirect to login page
            String loginUrl = request.getContextPath() + "/userlogin!default.action?os_destination=" +
                    java.net.URLEncoder.encode(request.getRequestURI() + "?" + request.getQueryString(), "UTF-8");
            response.sendRedirect(loginUrl);
            return false;
        }

        // Check if user has permission to view this build
        if (resultsSummary != null) {
            BambooPermissionManager permMgr = getPermissionManager();
            if (permMgr != null) {
                boolean hasPermission = permMgr.hasPermission(
                        user.getName(),
                        BambooPermission.READ,
                        resultsSummary.getImmutablePlan());

                if (!hasPermission) {
                    log.warn("User {} denied access to build {}", user.getName(), resultsSummary.getPlanResultKey());
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "You do not have permission to view this build");
                    return false;
                }
            }
        }

        return true;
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

    private JiraIntegrationService getJiraService() {
        if (jiraService == null) {
            synchronized (this) {
                if (jiraService == null) {
                    jiraService = ComponentLocator.getComponent(JiraIntegrationService.class);
                }
            }
        }
        return jiraService;
    }

    private JiraMappingStorageService getJiraMappingStorage() {
        if (jiraMappingStorage == null) {
            synchronized (this) {
                if (jiraMappingStorage == null) {
                    jiraMappingStorage = ComponentLocator.getComponent(JiraMappingStorageService.class);
                }
            }
        }
        return jiraMappingStorage;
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

            // Check authentication and authorization
            if (!checkAuthentication(request, response, resultsSummary)) {
                return; // Response already sent by checkAuthentication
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

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");

        // Check authentication for POST requests (Jira operations require auth)
        if (!checkAuthenticationForPost(request, response)) {
            return;
        }

        String action = request.getParameter("action");

        if (action == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"error\":\"Missing action parameter\"}");
            return;
        }

        try {
            switch (action) {
                case "getJiraProjects":
                    handleGetJiraProjects(response);
                    break;
                case "getIssueTypes":
                    handleGetIssueTypes(request, response);
                    break;
                case "createJiraIssue":
                    handleCreateJiraIssue(request, response);
                    break;
                case "refreshStatus":
                    handleRefreshStatus(request, response);
                    break;
                default:
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().write("{\"error\":\"Unknown action: " + action + "\"}");
            }
        } catch (Exception e) {
            log.error("Error handling POST action: {}", action, e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    /**
     * Checks authentication for POST requests (JSON response).
     */
    private boolean checkAuthenticationForPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        BambooAuthenticationContext authContext = getAuthenticationContext();

        if (authContext == null) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"error\":\"Authentication service unavailable\"}");
            return false;
        }

        User user = authContext.getUser();

        if (user == null) {
            log.info("Unauthenticated POST attempt to security report servlet");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write("{\"error\":\"Authentication required\"}");
            return false;
        }

        return true;
    }

    private void handleGetJiraProjects(HttpServletResponse response) throws IOException {
        List<JiraProject> projects = getJiraService().getAvailableProjects();
        response.getWriter().write(GSON.toJson(projects));
    }

    private void handleGetIssueTypes(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String projectKey = request.getParameter("projectKey");
        if (projectKey == null || projectKey.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"error\":\"Missing projectKey\"}");
            return;
        }
        List<JiraIssueType> types = getJiraService().getIssueTypes(projectKey);
        response.getWriter().write(GSON.toJson(types));
    }

    private void handleCreateJiraIssue(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String contentHash = request.getParameter("contentHash");
        String projectKey = request.getParameter("projectKey");
        String issueTypeId = request.getParameter("issueTypeId");
        String buildKey = request.getParameter("buildKey");

        if (contentHash == null || projectKey == null || issueTypeId == null || buildKey == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"error\":\"Missing required parameters\"}");
            return;
        }

        // Get finding from report
        DevSecFinding finding = findFindingByHash(buildKey, contentHash);
        if (finding == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().write("{\"error\":\"Finding not found\"}");
            return;
        }

        // Create Jira issue
        String issueKey = getJiraService().createIssueFromFinding(
                finding, projectKey, issueTypeId, buildKey
        );

        // Store mapping
        JiraIssueMapping mapping = JiraIssueMapping.builder()
                .contentHash(contentHash)
                .jiraIssueKey(issueKey)
                .jiraProjectKey(projectKey)
                .issueType(issueTypeId)
                .jiraStatus("Open")
                .jiraStatusCategory("new")
                .createdAt(new Date())
                .lastStatusSync(new Date())
                .lastSeenInBuildKey(buildKey)
                .build();

        getJiraMappingStorage().saveMapping(mapping);

        // Return result
        JsonObject result = new JsonObject();
        result.addProperty("issueKey", issueKey);
        result.addProperty("issueUrl", getJiraService().getJiraBaseUrl() + "/browse/" + issueKey);
        result.addProperty("status", "Open");
        result.addProperty("statusCategory", "new");
        response.getWriter().write(GSON.toJson(result));
    }

    private void handleRefreshStatus(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String contentHash = request.getParameter("contentHash");
        String refreshAll = request.getParameter("all");

        if ("true".equals(refreshAll)) {
            // Refresh all mappings
            List<JiraIssueMapping> allMappings = getJiraMappingStorage().getAllMappings();
            int refreshed = 0;
            for (JiraIssueMapping mapping : allMappings) {
                JiraCachedStatus status = getJiraService().getIssueStatus(mapping.getJiraIssueKey());
                if (status != null) {
                    getJiraMappingStorage().updateCachedStatus(
                            mapping.getContentHash(),
                            status.getStatus(),
                            status.getStatusCategory()
                    );
                    refreshed++;
                }
            }
            JsonObject result = new JsonObject();
            result.addProperty("refreshed", refreshed);
            response.getWriter().write(GSON.toJson(result));
        } else if (contentHash != null) {
            // Refresh single mapping
            JiraIssueMapping mapping = getJiraMappingStorage().getMappingByContentHash(contentHash);
            if (mapping == null) {
                response.getWriter().write("{\"hasIssue\":false}");
                return;
            }

            JiraCachedStatus status = getJiraService().getIssueStatus(mapping.getJiraIssueKey());
            if (status != null) {
                getJiraMappingStorage().updateCachedStatus(
                        contentHash,
                        status.getStatus(),
                        status.getStatusCategory()
                );
            }

            JsonObject result = new JsonObject();
            result.addProperty("hasIssue", true);
            result.addProperty("issueKey", mapping.getJiraIssueKey());
            result.addProperty("status", status != null ? status.getStatus() : mapping.getJiraStatus());
            result.addProperty("statusCategory", status != null ? status.getStatusCategory() : mapping.getJiraStatusCategory());
            result.addProperty("issueUrl", getJiraService().getJiraBaseUrl() + "/browse/" + mapping.getJiraIssueKey());
            response.getWriter().write(GSON.toJson(result));
        } else {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"error\":\"Missing contentHash or all parameter\"}");
        }
    }

    private DevSecFinding findFindingByHash(String buildKey, String contentHash) {
        try {
            PlanResultKey planResultKey = PlanKeys.getPlanResultKey(buildKey);
            ResultsSummary resultsSummary = getResultsSummaryManager().getResultsSummary(planResultKey);
            if (resultsSummary == null) return null;

            DevSecReport report = getReportStorage().getReport(resultsSummary);
            if (report == null) return null;

            return report.getUniqueFindings().stream()
                    .filter(f -> contentHash.equals(f.getContentHash()))
                    .findFirst()
                    .orElse(null);
        } catch (Exception e) {
            log.error("Error finding finding by hash", e);
            return null;
        }
    }

    private void renderReport(HttpServletRequest request, HttpServletResponse response, String buildKey, DevSecReport report) throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String contextPath = request.getContextPath();

        // Check if Jira is linked
        boolean jiraIntegrated = false;
        try {
            jiraIntegrated = getJiraService() != null && getJiraService().isJiraLinked();
        } catch (Exception e) {
            log.debug("Jira service not available", e);
        }

        // Use unique findings to avoid showing duplicates
        SeveritySummary summary = report.getUniqueSummary();
        List<DevSecFinding> findings = report.getUniqueFindingsSortedBySeverity();

        // Get Jira mappings for all findings
        Map<String, JiraIssueMapping> mappingsByHash = Collections.emptyMap();
        if (jiraIntegrated) {
            Set<String> hashes = findings.stream()
                    .map(DevSecFinding::getContentHash)
                    .collect(Collectors.toSet());
            mappingsByHash = getJiraMappingStorage().getMappingsForHashes(hashes);
        }

        out.println("<!DOCTYPE html>");
        out.println("<html>");
        out.println("<head>");
        out.println("<title>Security Report - " + escapeHtml(buildKey) + "</title>");
        out.println("<link rel=\"stylesheet\" href=\"" + contextPath + "/s/en_US/84100/4dfd53/2/_/download/batch/com.atlassian.auiplugin:aui-css/com.atlassian.auiplugin:aui-css.css\" type=\"text/css\" />");
        out.println("<style>");
        out.println(getStyles());
        if (jiraIntegrated) {
            out.println(getJiraStyles());
        }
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
            out.println("<span class=\"aui-icon aui-icon-small aui-iconfont-devtools-task-in-progress\"></span>");
            out.println("<span class=\"devsec-scanners-label\">Scanners executed:</span>");
            for (String scanner : scanners) {
                out.print("<span class=\"devsec-scanner-tag\">" + escapeHtml(scanner) + "</span>");
            }
            out.println("</div>");
        }

        // Findings table
        if (!findings.isEmpty()) {
            out.println("<div class=\"devsec-findings-section\">");
            out.println("<div class=\"devsec-findings-header\">");
            out.println("<h3>Unique Findings (" + findings.size() + ")</h3>");
            if (jiraIntegrated) {
                out.println("<button id=\"refresh-all-btn\" class=\"aui-button\" onclick=\"refreshAllStatuses()\">Refresh All Statuses</button>");
            }
            out.println("</div>");
            out.println("<table class=\"devsec-findings-table\">");
            out.println("<thead><tr>");
            out.println("<th style=\"width: 100px;\">Severity</th>");
            out.println("<th>Finding</th>");
            out.println("<th style=\"width: 100px;\">Scanner</th>");
            out.println("<th style=\"width: 280px;\">Location</th>");
            out.println("<th style=\"width: 150px;\">Rule</th>");
            if (jiraIntegrated) {
                out.println("<th style=\"width: 180px;\">Jira</th>");
            }
            out.println("</tr></thead>");
            out.println("<tbody>");

            String jiraBaseUrl = jiraIntegrated ? getJiraService().getJiraBaseUrl() : "";

            for (DevSecFinding finding : findings) {
                String severityLower = finding.getSeverity() != null ? finding.getSeverity().toLowerCase() : "info";
                String contentHash = finding.getContentHash();
                out.println("<tr data-content-hash=\"" + escapeHtml(contentHash) + "\">");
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

                if (jiraIntegrated) {
                    JiraIssueMapping mapping = mappingsByHash.get(contentHash);
                    out.println("<td class=\"jira-cell\">");
                    if (mapping != null) {
                        String badgeClass = getJiraBadgeClass(mapping.getJiraStatusCategory());
                        out.println("<div class=\"jira-status-container\">");
                        out.println("<a href=\"" + escapeHtml(jiraBaseUrl) + "/browse/" + escapeHtml(mapping.getJiraIssueKey()) +
                                "\" target=\"_blank\" class=\"jira-issue-link\">");
                        out.println("<span class=\"jira-badge " + badgeClass + "\">" +
                                escapeHtml(mapping.getJiraIssueKey()) + "</span>");
                        out.println("<span class=\"jira-status\">" + escapeHtml(mapping.getJiraStatus()) + "</span>");
                        out.println("</a>");
                        out.println("<button class=\"jira-refresh-btn\" onclick=\"refreshStatus('" + escapeHtml(contentHash) + "')\" title=\"Refresh status\">");
                        out.println("<span class=\"aui-icon aui-icon-small aui-iconfont-refresh\"></span>");
                        out.println("</button>");
                        out.println("</div>");
                    } else {
                        out.println("<button class=\"aui-button aui-button-primary jira-create-btn\" " +
                                "onclick=\"openJiraDialog('" + escapeHtml(contentHash) + "')\">");
                        out.println("Open Jira Issue");
                        out.println("</button>");
                    }
                    out.println("</td>");
                }
                out.println("</tr>");
            }

            out.println("</tbody></table>");
            out.println("</div>");
        } else {
            out.println("<div class=\"aui-message aui-message-success devsec-success-message\">");
            out.println("<span class=\"aui-icon aui-icon-small aui-iconfont-approve\"></span>");
            out.println("<p class=\"title\">No Security Findings</p>");
            out.println("<p>The security scan completed successfully without detecting any issues.</p>");
            out.println("</div>");
        }

        // Back link
        out.println("<div style=\"margin-top: 32px; padding-top: 24px; border-top: 1px solid #e1e4e8;\">");
        out.println("<a href=\"" + contextPath + "/browse/" + escapeHtml(buildKey) + "\" class=\"devsec-back-link\">← Back to Build Results</a>");
        out.println("</div>");

        out.println("</section></div></div>");
        out.println("</div>");

        // Jira dialog and JavaScript
        if (jiraIntegrated) {
            out.println(getJiraDialogHtml());
            out.println("<script>");
            out.println(getJiraScript(buildKey));
            out.println("</script>");
        }

        out.println("</body></html>");
    }

    private String getJiraBadgeClass(String statusCategory) {
        if (statusCategory == null) return "jira-badge-new";
        switch (statusCategory.toLowerCase()) {
            case "done": return "jira-badge-done";
            case "indeterminate": return "jira-badge-progress";
            default: return "jira-badge-new";
        }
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
               ".aui-page-panel { background: white; border-radius: 3px; box-shadow: 0 1px 1px rgba(9,30,66,0.25), 0 0 1px rgba(9,30,66,0.31); margin: 20px auto; max-width: 1400px; }\n" +
               ".aui-page-panel-content { padding: 24px 32px; }\n" +
               "\n" +
               "/* Header - AUI aligned */\n" +
               ".devsec-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; padding-bottom: 16px; border-bottom: 1px solid #dfe1e6; }\n" +
               ".devsec-header h2 { margin: 0; font-size: 24px; font-weight: 500; color: #172b4d; }\n" +
               ".devsec-build-info { color: #5e6c84; font-size: 13px; background: #f4f5f7; padding: 6px 12px; border-radius: 3px; }\n" +
               "\n" +
               "/* Summary Cards - AUI aligned */\n" +
               ".devsec-summary-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(130px, 1fr)); gap: 12px; margin: 20px 0 28px 0; }\n" +
               ".devsec-summary-card { padding: 16px; border-radius: 3px; text-align: center; border-left: 4px solid; background: white; box-shadow: 0 1px 1px rgba(9,30,66,0.25), 0 0 1px rgba(9,30,66,0.31); }\n" +
               ".devsec-summary-card .devsec-count { font-size: 28px; font-weight: 600; line-height: 1.2; }\n" +
               ".devsec-summary-card .devsec-label { font-size: 11px; text-transform: uppercase; letter-spacing: 0.5px; margin-top: 6px; font-weight: 500; }\n" +
               ".devsec-critical { background: #ffebe6; border-left-color: #de350b; }\n" +
               ".devsec-critical .devsec-count, .devsec-critical .devsec-label { color: #de350b; }\n" +
               ".devsec-high { background: #fff4e6; border-left-color: #ff8b00; }\n" +
               ".devsec-high .devsec-count, .devsec-high .devsec-label { color: #ff8b00; }\n" +
               ".devsec-medium { background: #fffae6; border-left-color: #ff991f; }\n" +
               ".devsec-medium .devsec-count, .devsec-medium .devsec-label { color: #974f0c; }\n" +
               ".devsec-low { background: #e3fcef; border-left-color: #00875a; }\n" +
               ".devsec-low .devsec-count, .devsec-low .devsec-label { color: #006644; }\n" +
               ".devsec-info { background: #deebff; border-left-color: #0052cc; }\n" +
               ".devsec-info .devsec-count, .devsec-info .devsec-label { color: #0747a6; }\n" +
               ".devsec-total { background: #f4f5f7; border-left-color: #5e6c84; }\n" +
               ".devsec-total .devsec-count, .devsec-total .devsec-label { color: #172b4d; }\n" +
               "\n" +
               "/* Scanners section - AUI aligned */\n" +
               ".devsec-scanners { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin: 20px 0; padding: 12px 16px; background: #f4f5f7; border-radius: 3px; border-left: 3px solid #0052cc; }\n" +
               ".devsec-scanners .aui-icon { color: #0052cc; }\n" +
               ".devsec-scanners-label { color: #172b4d; font-weight: 500; font-size: 13px; }\n" +
               ".devsec-scanner-tag { background: #0052cc; color: white; padding: 2px 8px; border-radius: 3px; font-size: 11px; font-weight: 600; text-transform: uppercase; }\n" +
               "\n" +
               "/* Findings Table - AUI aligned */\n" +
               ".devsec-findings-section { margin-top: 28px; }\n" +
               ".devsec-findings-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; padding-bottom: 12px; border-bottom: 1px solid #dfe1e6; }\n" +
               ".devsec-findings-header h3 { font-size: 16px; font-weight: 600; color: #172b4d; margin: 0; }\n" +
               ".devsec-findings-table { width: 100%; border-collapse: separate; border-spacing: 0; border: 1px solid #dfe1e6; border-radius: 3px; overflow: hidden; }\n" +
               ".devsec-findings-table thead { background: #f4f5f7; }\n" +
               ".devsec-findings-table th { padding: 12px 16px; text-align: left; font-weight: 600; color: #5e6c84; font-size: 11px; text-transform: uppercase; letter-spacing: 0.5px; border-bottom: 2px solid #dfe1e6; }\n" +
               ".devsec-findings-table td { padding: 14px 16px; vertical-align: top; border-bottom: 1px solid #ebecf0; background: white; }\n" +
               ".devsec-findings-table tbody tr:hover td { background: #fafbfc; }\n" +
               ".devsec-findings-table tbody tr:last-child td { border-bottom: none; }\n" +
               "\n" +
               "/* Severity badges - AUI lozenge style */\n" +
               ".devsec-severity-badge { display: inline-block; padding: 2px 8px; border-radius: 3px; font-size: 11px; font-weight: 700; text-transform: uppercase; }\n" +
               ".devsec-severity-critical { background: #de350b; color: white; }\n" +
               ".devsec-severity-high { background: #ff8b00; color: white; }\n" +
               ".devsec-severity-medium { background: #ff991f; color: #172b4d; }\n" +
               ".devsec-severity-low { background: #00875a; color: white; }\n" +
               ".devsec-severity-info { background: #0052cc; color: white; }\n" +
               "\n" +
               "/* Finding details */\n" +
               ".devsec-finding-title { font-weight: 500; color: #172b4d; margin-bottom: 4px; }\n" +
               ".devsec-description { color: #5e6c84; font-size: 12px; line-height: 1.5; margin-top: 4px; }\n" +
               ".devsec-location { font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace; font-size: 11px; color: #403294; background: #f4f5f7; padding: 2px 6px; border-radius: 3px; word-break: break-all; }\n" +
               ".devsec-rule { font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace; font-size: 11px; color: #0052cc; background: #deebff; padding: 2px 6px; border-radius: 3px; }\n" +
               ".devsec-scanner-name { font-size: 12px; color: #5e6c84; }\n" +
               "\n" +
               "/* Success message - AUI message style */\n" +
               ".devsec-success-message { margin: 24px 0; padding: 16px 20px; }\n" +
               ".devsec-success-message .title { font-weight: 600; margin-bottom: 4px; }\n" +
               "\n" +
               "/* Back button */\n" +
               ".devsec-back-link { display: inline-flex; align-items: center; gap: 6px; color: #0052cc; text-decoration: none; font-weight: 500; font-size: 14px; padding: 8px 12px; border-radius: 3px; transition: background 0.2s; }\n" +
               ".devsec-back-link:hover { background: #deebff; text-decoration: none; }\n" +
               "\n" +
               "/* AUI lozenge overrides for consistency */\n" +
               ".aui-lozenge-error { background: #de350b !important; color: white !important; }\n" +
               ".aui-lozenge-moved { background: #ff8b00 !important; color: white !important; }\n" +
               ".aui-lozenge-current { background: #ff991f !important; color: #172b4d !important; }\n" +
               ".aui-lozenge-success { background: #00875a !important; color: white !important; }\n";
    }

    private String getJiraStyles() {
        return "\n/* Jira Integration Styles - AUI aligned */\n" +
               ".jira-cell { vertical-align: middle !important; }\n" +
               ".jira-status-container { display: flex; align-items: center; gap: 8px; }\n" +
               ".jira-issue-link { display: flex; flex-direction: column; gap: 2px; text-decoration: none; }\n" +
               ".jira-issue-link:hover { text-decoration: none; }\n" +
               ".jira-badge { display: inline-block; padding: 2px 8px; border-radius: 3px; font-size: 11px; font-weight: 700; text-transform: uppercase; }\n" +
               ".jira-badge-new { background: #0052cc; color: white; }\n" +
               ".jira-badge-progress { background: #ff991f; color: #172b4d; }\n" +
               ".jira-badge-done { background: #00875a; color: white; }\n" +
               ".jira-status { font-size: 11px; color: #5e6c84; }\n" +
               ".jira-refresh-btn { background: white; border: 1px solid #dfe1e6; cursor: pointer; padding: 4px 6px; border-radius: 3px; color: #5e6c84; transition: all 0.1s; }\n" +
               ".jira-refresh-btn:hover { background: #f4f5f7; border-color: #b3bac5; color: #172b4d; }\n" +
               ".jira-create-btn { font-size: 12px !important; padding: 6px 12px !important; font-weight: 500; }\n" +
               "\n/* Jira Dialog - AUI aligned */\n" +
               ".jira-dialog-overlay { position: fixed; top: 0; left: 0; right: 0; bottom: 0; background: rgba(9,30,66,0.54); z-index: 9999; display: none; }\n" +
               ".jira-dialog-overlay.active { display: flex; justify-content: center; align-items: center; }\n" +
               ".jira-dialog { background: white; border-radius: 3px; box-shadow: 0 0 0 1px rgba(9,30,66,0.08), 0 2px 1px rgba(9,30,66,0.08), 0 0 20px -6px rgba(9,30,66,0.31); width: 480px; max-width: 90%; }\n" +
               ".jira-dialog-header { padding: 16px 20px; border-bottom: 1px solid #dfe1e6; display: flex; justify-content: space-between; align-items: center; }\n" +
               ".jira-dialog-header h3 { margin: 0; font-size: 20px; font-weight: 500; color: #172b4d; }\n" +
               ".jira-dialog-close { background: none; border: none; font-size: 20px; cursor: pointer; color: #5e6c84; padding: 4px 8px; border-radius: 3px; }\n" +
               ".jira-dialog-close:hover { background: #f4f5f7; color: #172b4d; }\n" +
               ".jira-dialog-body { padding: 20px; }\n" +
               ".jira-dialog-field { margin-bottom: 16px; }\n" +
               ".jira-dialog-field label { display: block; font-weight: 600; font-size: 12px; color: #5e6c84; margin-bottom: 6px; text-transform: uppercase; }\n" +
               ".jira-dialog-field select { width: 100%; padding: 8px 10px; border: 2px solid #dfe1e6; border-radius: 3px; font-size: 14px; background: white; }\n" +
               ".jira-dialog-field select:focus { border-color: #4c9aff; outline: none; }\n" +
               ".jira-dialog-footer { padding: 12px 20px; border-top: 1px solid #dfe1e6; display: flex; justify-content: flex-end; gap: 8px; background: #f4f5f7; }\n" +
               ".jira-dialog-footer button { padding: 8px 16px; border-radius: 3px; font-size: 14px; font-weight: 500; cursor: pointer; border: none; }\n" +
               ".jira-dialog-cancel { background: transparent; color: #5e6c84; }\n" +
               ".jira-dialog-cancel:hover { background: rgba(9,30,66,0.08); }\n" +
               ".jira-dialog-submit { background: #0052cc; color: white; }\n" +
               ".jira-dialog-submit:hover { background: #0065ff; }\n" +
               ".jira-dialog-submit:disabled { background: #c1c7d0; cursor: not-allowed; }\n";
    }

    private String getJiraDialogHtml() {
        return "<div id=\"jira-dialog-overlay\" class=\"jira-dialog-overlay\">\n" +
               "  <div class=\"jira-dialog\">\n" +
               "    <div class=\"jira-dialog-header\">\n" +
               "      <h3>Create Jira Issue</h3>\n" +
               "      <button class=\"jira-dialog-close\" onclick=\"closeJiraDialog()\">&times;</button>\n" +
               "    </div>\n" +
               "    <div class=\"jira-dialog-body\">\n" +
               "      <div class=\"jira-dialog-field\">\n" +
               "        <label for=\"jira-project\">Project</label>\n" +
               "        <select id=\"jira-project\" onchange=\"loadIssueTypes()\">\n" +
               "          <option value=\"\">Loading projects...</option>\n" +
               "        </select>\n" +
               "      </div>\n" +
               "      <div class=\"jira-dialog-field\">\n" +
               "        <label for=\"jira-issue-type\">Issue Type</label>\n" +
               "        <select id=\"jira-issue-type\" disabled>\n" +
               "          <option value=\"\">Select a project first</option>\n" +
               "        </select>\n" +
               "      </div>\n" +
               "    </div>\n" +
               "    <div class=\"jira-dialog-footer\">\n" +
               "      <button class=\"jira-dialog-cancel\" onclick=\"closeJiraDialog()\">Cancel</button>\n" +
               "      <button id=\"jira-submit-btn\" class=\"jira-dialog-submit\" onclick=\"createJiraIssue()\" disabled>Create Issue</button>\n" +
               "    </div>\n" +
               "  </div>\n" +
               "</div>\n";
    }

    private String getJiraScript(String buildKey) {
        return "var jiraProjects = null;\n" +
               "var currentContentHash = null;\n" +
               "var buildKey = '" + escapeJs(buildKey) + "';\n" +
               "\n" +
               "function openJiraDialog(contentHash) {\n" +
               "  currentContentHash = contentHash;\n" +
               "  document.getElementById('jira-dialog-overlay').classList.add('active');\n" +
               "  loadProjects();\n" +
               "}\n" +
               "\n" +
               "function closeJiraDialog() {\n" +
               "  document.getElementById('jira-dialog-overlay').classList.remove('active');\n" +
               "  currentContentHash = null;\n" +
               "}\n" +
               "\n" +
               "function loadProjects() {\n" +
               "  if (jiraProjects) {\n" +
               "    populateProjects();\n" +
               "    return;\n" +
               "  }\n" +
               "  fetch(window.location.pathname + '?action=getJiraProjects', { method: 'POST' })\n" +
               "    .then(function(r) { return r.json(); })\n" +
               "    .then(function(projects) {\n" +
               "      jiraProjects = projects;\n" +
               "      populateProjects();\n" +
               "    })\n" +
               "    .catch(function(e) { alert('Failed to load projects: ' + e); });\n" +
               "}\n" +
               "\n" +
               "function populateProjects() {\n" +
               "  var select = document.getElementById('jira-project');\n" +
               "  select.innerHTML = '<option value=\"\">Select project...</option>';\n" +
               "  jiraProjects.forEach(function(p) {\n" +
               "    var opt = document.createElement('option');\n" +
               "    opt.value = p.key;\n" +
               "    opt.textContent = p.name + ' (' + p.key + ')';\n" +
               "    select.appendChild(opt);\n" +
               "  });\n" +
               "}\n" +
               "\n" +
               "function loadIssueTypes() {\n" +
               "  var projectKey = document.getElementById('jira-project').value;\n" +
               "  var typeSelect = document.getElementById('jira-issue-type');\n" +
               "  var submitBtn = document.getElementById('jira-submit-btn');\n" +
               "  \n" +
               "  if (!projectKey) {\n" +
               "    typeSelect.innerHTML = '<option value=\"\">Select a project first</option>';\n" +
               "    typeSelect.disabled = true;\n" +
               "    submitBtn.disabled = true;\n" +
               "    return;\n" +
               "  }\n" +
               "  \n" +
               "  typeSelect.innerHTML = '<option value=\"\">Loading...</option>';\n" +
               "  typeSelect.disabled = true;\n" +
               "  \n" +
               "  fetch(window.location.pathname + '?action=getIssueTypes&projectKey=' + projectKey, { method: 'POST' })\n" +
               "    .then(function(r) { return r.json(); })\n" +
               "    .then(function(types) {\n" +
               "      typeSelect.innerHTML = '<option value=\"\">Select issue type...</option>';\n" +
               "      types.forEach(function(t) {\n" +
               "        var opt = document.createElement('option');\n" +
               "        opt.value = t.id;\n" +
               "        opt.textContent = t.name;\n" +
               "        typeSelect.appendChild(opt);\n" +
               "      });\n" +
               "      typeSelect.disabled = false;\n" +
               "    })\n" +
               "    .catch(function(e) { alert('Failed to load issue types: ' + e); });\n" +
               "}\n" +
               "\n" +
               "document.getElementById('jira-issue-type').addEventListener('change', function() {\n" +
               "  document.getElementById('jira-submit-btn').disabled = !this.value;\n" +
               "});\n" +
               "\n" +
               "function createJiraIssue() {\n" +
               "  var projectKey = document.getElementById('jira-project').value;\n" +
               "  var issueTypeId = document.getElementById('jira-issue-type').value;\n" +
               "  var submitBtn = document.getElementById('jira-submit-btn');\n" +
               "  \n" +
               "  if (!projectKey || !issueTypeId) return;\n" +
               "  \n" +
               "  submitBtn.disabled = true;\n" +
               "  submitBtn.textContent = 'Creating...';\n" +
               "  \n" +
               "  var params = 'action=createJiraIssue&contentHash=' + encodeURIComponent(currentContentHash) +\n" +
               "               '&projectKey=' + encodeURIComponent(projectKey) +\n" +
               "               '&issueTypeId=' + encodeURIComponent(issueTypeId) +\n" +
               "               '&buildKey=' + encodeURIComponent(buildKey);\n" +
               "  \n" +
               "  fetch(window.location.pathname, {\n" +
               "    method: 'POST',\n" +
               "    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },\n" +
               "    body: params\n" +
               "  })\n" +
               "  .then(function(r) { return r.json(); })\n" +
               "  .then(function(result) {\n" +
               "    if (result.error) {\n" +
               "      alert('Error: ' + result.error);\n" +
               "    } else {\n" +
               "      updateRowWithJiraIssue(currentContentHash, result);\n" +
               "      closeJiraDialog();\n" +
               "    }\n" +
               "  })\n" +
               "  .catch(function(e) { alert('Failed to create issue: ' + e); })\n" +
               "  .finally(function() {\n" +
               "    submitBtn.disabled = false;\n" +
               "    submitBtn.textContent = 'Create Issue';\n" +
               "  });\n" +
               "}\n" +
               "\n" +
               "function updateRowWithJiraIssue(contentHash, result) {\n" +
               "  var row = document.querySelector('tr[data-content-hash=\"' + contentHash + '\"]');\n" +
               "  if (!row) return;\n" +
               "  var cell = row.querySelector('.jira-cell');\n" +
               "  if (!cell) return;\n" +
               "  \n" +
               "  cell.innerHTML = '<div class=\"jira-status-container\">' +\n" +
               "    '<a href=\"' + result.issueUrl + '\" target=\"_blank\" class=\"jira-issue-link\">' +\n" +
               "    '<span class=\"jira-badge jira-badge-new\">' + result.issueKey + '</span>' +\n" +
               "    '<span class=\"jira-status\">' + result.status + '</span></a>' +\n" +
               "    '<button class=\"jira-refresh-btn\" onclick=\"refreshStatus(\\'' + contentHash + '\\')\" title=\"Refresh status\">' +\n" +
               "    '<span class=\"aui-icon aui-icon-small aui-iconfont-refresh\"></span></button></div>';\n" +
               "}\n" +
               "\n" +
               "function refreshStatus(contentHash) {\n" +
               "  fetch(window.location.pathname + '?action=refreshStatus&contentHash=' + encodeURIComponent(contentHash), { method: 'POST' })\n" +
               "    .then(function(r) { return r.json(); })\n" +
               "    .then(function(result) {\n" +
               "      if (result.hasIssue) {\n" +
               "        var badgeClass = result.statusCategory === 'done' ? 'jira-badge-done' :\n" +
               "                         result.statusCategory === 'indeterminate' ? 'jira-badge-progress' : 'jira-badge-new';\n" +
               "        updateRowWithStatus(contentHash, result.issueKey, result.status, badgeClass, result.issueUrl);\n" +
               "      }\n" +
               "    })\n" +
               "    .catch(function(e) { alert('Failed to refresh status: ' + e); });\n" +
               "}\n" +
               "\n" +
               "function updateRowWithStatus(contentHash, issueKey, status, badgeClass, issueUrl) {\n" +
               "  var row = document.querySelector('tr[data-content-hash=\"' + contentHash + '\"]');\n" +
               "  if (!row) return;\n" +
               "  var cell = row.querySelector('.jira-cell');\n" +
               "  if (!cell) return;\n" +
               "  \n" +
               "  cell.innerHTML = '<div class=\"jira-status-container\">' +\n" +
               "    '<a href=\"' + issueUrl + '\" target=\"_blank\" class=\"jira-issue-link\">' +\n" +
               "    '<span class=\"jira-badge ' + badgeClass + '\">' + issueKey + '</span>' +\n" +
               "    '<span class=\"jira-status\">' + status + '</span></a>' +\n" +
               "    '<button class=\"jira-refresh-btn\" onclick=\"refreshStatus(\\'' + contentHash + '\\')\" title=\"Refresh status\">' +\n" +
               "    '<span class=\"aui-icon aui-icon-small aui-iconfont-refresh\"></span></button></div>';\n" +
               "}\n" +
               "\n" +
               "function refreshAllStatuses() {\n" +
               "  var btn = document.getElementById('refresh-all-btn');\n" +
               "  btn.disabled = true;\n" +
               "  btn.textContent = 'Refreshing...';\n" +
               "  \n" +
               "  fetch(window.location.pathname + '?action=refreshStatus&all=true', { method: 'POST' })\n" +
               "    .then(function(r) { return r.json(); })\n" +
               "    .then(function(result) {\n" +
               "      window.location.reload();\n" +
               "    })\n" +
               "    .catch(function(e) { alert('Failed to refresh: ' + e); })\n" +
               "    .finally(function() {\n" +
               "      btn.disabled = false;\n" +
               "      btn.textContent = 'Refresh All Statuses';\n" +
               "    });\n" +
               "}\n";
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }

    private String escapeJs(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace("'", "\\'")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r");
    }

    private String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r");
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength) + "...";
    }
}
