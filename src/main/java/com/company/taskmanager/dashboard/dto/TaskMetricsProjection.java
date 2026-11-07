package com.company.taskmanager.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TaskMetricsProjection {

    private Long total;
    private Long todo;
    private Long inProgress;
    private Long completed;
    private Long overdue;

    public long getTotal() {
        return total != null ? total : 0L;
    }

    public long getTodo() {
        return todo != null ? todo : 0L;
    }

    public long getInProgress() {
        return inProgress != null ? inProgress : 0L;
    }

    public long getCompleted() {
        return completed != null ? completed : 0L;
    }

    public long getOverdue() {
        return overdue != null ? overdue : 0L;
    }
}

