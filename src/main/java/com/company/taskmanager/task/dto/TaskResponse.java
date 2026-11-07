package com.company.taskmanager.task.dto;

import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.enums.TaskPriority;
import com.company.taskmanager.task.enums.TaskStatus;
import com.company.taskmanager.user.dto.UserResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponse {

    private Long id;
    private Long projectId;
    private String projectTitle;
    private String title;
    private String description;
    private UserResponse assignee;
    private TaskStatus status;
    private TaskPriority priority;
    private LocalDate dueDate;
    private boolean overdue;
    private UserResponse createdBy;
    private UserResponse updatedBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public static TaskResponse fromEntity(Task task, LocalDate currentDate) {
        if (task == null) {
            return null;
        }

        boolean isOverdue = task.getDueDate() != null
                && task.getDueDate().isBefore(currentDate)
                && task.getStatus() != TaskStatus.DONE
                && task.getDeletedAt() == null;

        return TaskResponse.builder()
                .id(task.getId())
                .projectId(task.getProject().getId())
                .projectTitle(task.getProject().getName())
                .title(task.getTitle())
                .description(task.getDescription())
                .assignee(task.getAssignee() != null ? UserResponse.fromEntity(task.getAssignee()) : null)
                .status(task.getStatus())
                .priority(task.getPriority())
                .dueDate(task.getDueDate())
                .overdue(isOverdue)
                .createdBy(UserResponse.fromEntity(task.getCreatedBy()))
                .updatedBy(task.getUpdatedBy() != null ? UserResponse.fromEntity(task.getUpdatedBy()) : null)
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }
}

