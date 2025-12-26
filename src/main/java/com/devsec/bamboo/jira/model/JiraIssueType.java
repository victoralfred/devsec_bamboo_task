package com.devsec.bamboo.jira.model;

import java.io.Serializable;

/**
 * Represents a Jira issue type (Bug, Task, Story, etc.).
 */
public class JiraIssueType implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String description;
    private String iconUrl;
    private boolean subtask;

    public JiraIssueType() {
    }

    public JiraIssueType(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getIconUrl() {
        return iconUrl;
    }

    public void setIconUrl(String iconUrl) {
        this.iconUrl = iconUrl;
    }

    public boolean isSubtask() {
        return subtask;
    }

    public void setSubtask(boolean subtask) {
        this.subtask = subtask;
    }

    @Override
    public String toString() {
        return "JiraIssueType{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                '}';
    }
}
