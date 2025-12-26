package com.devsec.bamboo.jira.service;

import com.atlassian.applinks.api.ApplicationLink;
import com.atlassian.applinks.api.ApplicationLinkRequest;
import com.atlassian.applinks.api.ApplicationLinkRequestFactory;
import com.atlassian.applinks.api.ApplicationLinkService;
import com.atlassian.applinks.api.application.jira.JiraApplicationType;
import com.atlassian.plugin.spring.scanner.annotation.export.ExportAsService;
import com.atlassian.sal.api.component.ComponentLocator;
import com.atlassian.sal.api.net.Request;
import com.devsec.bamboo.jira.model.JiraCachedStatus;
import com.devsec.bamboo.jira.model.JiraIssueType;
import com.devsec.bamboo.jira.model.JiraProject;
import com.devsec.bamboo.report.model.DevSecFinding;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
/**
 * Implementation of JiraIntegrationService using Application Links.
 * ApplicationLinkService is loaded lazily via ComponentLocator for remote agent compatibility.
 */
@Component
@ExportAsService({JiraIntegrationService.class})
public class JiraIntegrationServiceImpl implements JiraIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(JiraIntegrationServiceImpl.class);
    private static final Gson GSON = new Gson();

    private volatile ApplicationLinkService appLinkService;
    private volatile boolean appLinkServiceLookupAttempted = false;

    @Nullable
    private ApplicationLinkService getAppLinkService() {
        if (!appLinkServiceLookupAttempted) {
            synchronized (this) {
                if (!appLinkServiceLookupAttempted) {
                    try {
                        appLinkService = ComponentLocator.getComponent(ApplicationLinkService.class);
                        log.debug("ApplicationLinkService loaded successfully");
                    } catch (Exception e) {
                        log.debug("ApplicationLinkService not available (expected on remote agents): {}", e.getMessage());
                        appLinkService = null;
                    }
                    appLinkServiceLookupAttempted = true;
                }
            }
        }
        return appLinkService;
    }

    @Override
    public boolean isJiraLinked() {
        try {
            ApplicationLink jiraLink = getJiraLink();
            return jiraLink != null;
        } catch (Exception e) {
            log.debug("No Jira application link found", e);
            return false;
        }
    }

    @Nullable
    private ApplicationLink getJiraLink() {
        ApplicationLinkService service = getAppLinkService();
        if (service == null) {
            return null;
        }
        try {
            return service.getPrimaryApplicationLink(JiraApplicationType.class);
        } catch (Exception e) {
            log.debug("Failed to get Jira application link", e);
            return null;
        }
    }

    @Override
    @Nullable
    public String getJiraBaseUrl() {
        ApplicationLink jiraLink = getJiraLink();
        if (jiraLink == null) {
            return null;
        }
        return jiraLink.getDisplayUrl().toString();
    }

    @Override
    public List<JiraProject> getAvailableProjects() {
        ApplicationLink jiraLink = getJiraLink();
        if (jiraLink == null) {
            log.warn("Cannot get projects: No Jira application link");
            return Collections.emptyList();
        }

        try {
            ApplicationLinkRequestFactory requestFactory =
                    jiraLink.createAuthenticatedRequestFactory();

            ApplicationLinkRequest request = requestFactory.createRequest(
                    Request.MethodType.GET,
                    "/rest/api/2/project"
            );

            String responseBody = request.execute();
            JsonArray projectsJson = GSON.fromJson(responseBody, JsonArray.class);

            List<JiraProject> projects = new ArrayList<>();
            for (JsonElement elem : projectsJson) {
                JsonObject projectObj = elem.getAsJsonObject();
                JiraProject project = new JiraProject();
                project.setKey(projectObj.get("key").getAsString());
                project.setName(projectObj.get("name").getAsString());

                // Get issue types for this project
                if (projectObj.has("issueTypes")) {
                    JsonArray issueTypesJson = projectObj.getAsJsonArray("issueTypes");
                    for (JsonElement typeElem : issueTypesJson) {
                        JsonObject typeObj = typeElem.getAsJsonObject();
                        JiraIssueType issueType = new JiraIssueType();
                        issueType.setId(typeObj.get("id").getAsString());
                        issueType.setName(typeObj.get("name").getAsString());
                        if (typeObj.has("subtask")) {
                            issueType.setSubtask(typeObj.get("subtask").getAsBoolean());
                        }
                        project.addIssueType(issueType);
                    }
                }

                projects.add(project);
            }

            log.debug("Found {} Jira projects", projects.size());
            return projects;

        } catch (Exception e) {
            log.error("Failed to fetch Jira projects", e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<JiraIssueType> getIssueTypes(String projectKey) {
        ApplicationLink jiraLink = getJiraLink();
        if (jiraLink == null) {
            return Collections.emptyList();
        }

        try {
            ApplicationLinkRequestFactory requestFactory =
                    jiraLink.createAuthenticatedRequestFactory();

            // Get project with issue types expanded
            ApplicationLinkRequest request = requestFactory.createRequest(
                    Request.MethodType.GET,
                    "/rest/api/2/project/" + projectKey
            );

            String responseBody = request.execute();
            JsonObject projectJson = GSON.fromJson(responseBody, JsonObject.class);

            List<JiraIssueType> issueTypes = new ArrayList<>();
            if (projectJson.has("issueTypes")) {
                JsonArray issueTypesJson = projectJson.getAsJsonArray("issueTypes");
                for (JsonElement elem : issueTypesJson) {
                    JsonObject typeObj = elem.getAsJsonObject();
                    JiraIssueType issueType = new JiraIssueType();
                    issueType.setId(typeObj.get("id").getAsString());
                    issueType.setName(typeObj.get("name").getAsString());
                    if (typeObj.has("description")) {
                        issueType.setDescription(typeObj.get("description").getAsString());
                    }
                    if (typeObj.has("iconUrl")) {
                        issueType.setIconUrl(typeObj.get("iconUrl").getAsString());
                    }
                    if (typeObj.has("subtask")) {
                        issueType.setSubtask(typeObj.get("subtask").getAsBoolean());
                    }
                    // Skip subtask types for now
                    if (!issueType.isSubtask()) {
                        issueTypes.add(issueType);
                    }
                }
            }

            return issueTypes;

        } catch (Exception e) {
            log.error("Failed to fetch issue types for project: {}", projectKey, e);
            return Collections.emptyList();
        }
    }

    @Override
    public String createIssueFromFinding(
            DevSecFinding finding,
            String projectKey,
            String issueTypeId,
            String buildKey) {

        ApplicationLink jiraLink = getJiraLink();
        if (jiraLink == null) {
            throw new IllegalStateException("No Jira application link configured");
        }

        try {
            ApplicationLinkRequestFactory requestFactory =
                    jiraLink.createAuthenticatedRequestFactory();

            // Build issue JSON
            JsonObject issueData = new JsonObject();
            JsonObject fields = new JsonObject();

            JsonObject project = new JsonObject();
            project.addProperty("key", projectKey);
            fields.add("project", project);

            JsonObject issueType = new JsonObject();
            issueType.addProperty("id", issueTypeId);
            fields.add("issuetype", issueType);

            // Summary: [DevSec] SEVERITY: Title
            String summary = "[DevSec] " + finding.getSeverity().toUpperCase() + ": " + finding.getTitle();
            if (summary.length() > 255) {
                summary = summary.substring(0, 252) + "...";
            }
            fields.addProperty("summary", summary);

            // Description with finding details
            String description = buildIssueDescription(finding, buildKey);
            fields.addProperty("description", description);

            // Add labels for filtering
            JsonArray labels = new JsonArray();
            labels.add("devsec");
            labels.add("security");
            labels.add(finding.getSeverity().toLowerCase());
            if (finding.getScanner() != null) {
                labels.add(finding.getScanner().toLowerCase());
            }
            fields.add("labels", labels);

            issueData.add("fields", fields);

            ApplicationLinkRequest request = requestFactory.createRequest(
                    Request.MethodType.POST,
                    "/rest/api/2/issue"
            );
            request.setRequestBody(GSON.toJson(issueData));
            request.addHeader("Content-Type", "application/json");

            String responseBody = request.execute();
            JsonObject response = GSON.fromJson(responseBody, JsonObject.class);

            String issueKey = response.get("key").getAsString();
            log.info("Created Jira issue {} for finding: {}", issueKey, finding.getTitle());

            return issueKey;

        } catch (Exception e) {
            log.error("Failed to create Jira issue for finding: {}", finding.getTitle(), e);
            throw new RuntimeException("Failed to create Jira issue: " + e.getMessage(), e);
        }
    }

    private String buildIssueDescription(DevSecFinding finding, String buildKey) {
        StringBuilder desc = new StringBuilder();

        desc.append("h2. Security Finding Details\n\n");

        desc.append("||Property||Value||\n");
        desc.append("|*Severity*|").append(finding.getSeverity()).append("|\n");
        desc.append("|*Scanner*|").append(finding.getScanner() != null ? finding.getScanner() : "-").append("|\n");
        desc.append("|*Rule ID*|").append(finding.getRuleId() != null ? finding.getRuleId() : "-").append("|\n");
        desc.append("|*Location*|{code}").append(finding.getLocation()).append("{code}|\n");
        desc.append("|*Build*|").append(buildKey).append("|\n\n");

        if (finding.getDescription() != null && !finding.getDescription().isEmpty()) {
            desc.append("h3. Description\n\n");
            desc.append(finding.getDescription()).append("\n\n");
        }

        desc.append("----\n");
        desc.append("_Created automatically by DevSec Bamboo Plugin_\n");

        return desc.toString();
    }

    @Override
    @Nullable
    public JiraCachedStatus getIssueStatus(String issueKey) {
        ApplicationLink jiraLink = getJiraLink();
        if (jiraLink == null) {
            return null;
        }

        try {
            ApplicationLinkRequestFactory requestFactory =
                    jiraLink.createAuthenticatedRequestFactory();

            ApplicationLinkRequest request = requestFactory.createRequest(
                    Request.MethodType.GET,
                    "/rest/api/2/issue/" + issueKey + "?fields=status"
            );

            String responseBody = request.execute();
            JsonObject response = GSON.fromJson(responseBody, JsonObject.class);
            JsonObject status = response.getAsJsonObject("fields")
                    .getAsJsonObject("status");

            JiraCachedStatus cached = new JiraCachedStatus();
            cached.setIssueKey(issueKey);
            cached.setStatus(status.get("name").getAsString());

            if (status.has("statusCategory")) {
                JsonObject category = status.getAsJsonObject("statusCategory");
                cached.setStatusCategory(category.get("key").getAsString());
            }

            cached.setIssueUrl(getJiraBaseUrl() + "/browse/" + issueKey);

            return cached;

        } catch (Exception e) {
            log.warn("Failed to fetch status for issue: {}", issueKey, e);
            return null;
        }
    }

    @Override
    public Map<String, JiraCachedStatus> getIssueStatuses(Set<String> issueKeys) {
        if (issueKeys == null || issueKeys.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, JiraCachedStatus> result = new HashMap<>();

        // Fetch statuses individually (could be optimized with JQL bulk query)
        for (String issueKey : issueKeys) {
            JiraCachedStatus status = getIssueStatus(issueKey);
            if (status != null) {
                result.put(issueKey, status);
            }
        }

        return result;
    }
}
