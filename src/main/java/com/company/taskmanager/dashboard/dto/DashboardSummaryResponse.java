package com.company.taskmanager.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {

    private long totalTasks;
    private long pendingTasks;
    private long completedTasks;
    private long overdueTasks;
    private long todoTasks;
    private long inProgressTasks;

    public static DashboardSummaryResponse fromProjection(TaskMetricsProjection p) {
        if (p == null) {
            return DashboardSummaryResponse.builder().build();
        }
        long pending = p.getTodo() + p.getInProgress();
        return DashboardSummaryResponse.builder()
                .totalTasks(p.getTotal())
                .pendingTasks(pending)
                .completedTasks(p.getCompleted())
                .overdueTasks(p.getOverdue())
                .todoTasks(p.getTodo())
                .inProgressTasks(p.getInProgress())
                .build();
    }
}

