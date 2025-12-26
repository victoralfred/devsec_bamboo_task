package com.devsec.bamboo.jira.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a Jira project available for issue creation.
 */
public class JiraProject implements Serializable {

    private static final long serialVersionUID = 1L;

    private String key;
    private String name;
    private List<JiraIssueType> issueTypes;

    public JiraProject() {
        this.issueTypes = new ArrayList<>();
    }

    public JiraProject(String key, String name) {
        this.key = key;
        this.name = name;
        this.issueTypes = new ArrayList<>();
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<JiraIssueType> getIssueTypes() {
        return issueTypes;
    }

    public void setIssueTypes(List<JiraIssueType> issueTypes) {
        this.issueTypes = issueTypes != null ? issueTypes : new ArrayList<>();
    }

    public void addIssueType(JiraIssueType issueType) {
        this.issueTypes.add(issueType);
    }

    /**
     * Returns display name in format "Name (KEY)".
     */
    public String getDisplayName() {
        return name + " (" + key + ")";
    }

    @Override
    public String toString() {
        return "JiraProject{" +
                "key='" + key + '\'' +
                ", name='" + name + '\'' +
                ", issueTypes=" + issueTypes.size() +
                '}';
    }
}
