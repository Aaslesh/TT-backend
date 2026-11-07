package com.company.taskmanager.activity.dto;

import com.company.taskmanager.activity.entity.TaskActivity;
import com.company.taskmanager.activity.enums.ActivityAction;
import com.company.taskmanager.user.dto.UserResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityResponse {

    private Long id;
    private Long projectId;
    private Long taskId;
    private UserResponse actor;
    private ActivityAction action;
    private String description;
    private String oldValue;
    private String newValue;
    private OffsetDateTime createdAt;

    public static ActivityResponse fromEntity(TaskActivity activity) {
        if (activity == null) {
            return null;
        }
        return ActivityResponse.builder()
                .id(activity.getId())
                .projectId(activity.getProject().getId())
                .taskId(activity.getTask() != null ? activity.getTask().getId() : null)
                .actor(activity.getUser() != null ? UserResponse.fromEntity(activity.getUser()) : null)
                .action(activity.getAction())
                .description(activity.getDescription())
                .oldValue(activity.getOldValue())
                .newValue(activity.getNewValue())
                .createdAt(activity.getCreatedAt())
                .build();
    }
}

