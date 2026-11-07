package com.company.taskmanager.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectStatisticsResponse {

    private Long projectId;
    private String projectName;
    private boolean archived;
    private long totalTasks;
    private long pendingTasks;
    private long completedTasks;
    private long overdueTasks;
    private long todoTasks;
    private long inProgressTasks;
}

