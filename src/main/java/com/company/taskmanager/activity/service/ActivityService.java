package com.company.taskmanager.activity.service;

import com.company.taskmanager.activity.dto.ActivityResponse;
import com.company.taskmanager.activity.entity.TaskActivity;
import com.company.taskmanager.activity.enums.ActivityAction;
import com.company.taskmanager.activity.repository.TaskActivityRepository;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.common.util.SortValidator;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "action", "createdAt"
    );

    private final TaskActivityRepository activityRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TaskRepository taskRepository;

    @Transactional
    public TaskActivity recordActivity(
            Project project,
            Task task,
            User actor,
            ActivityAction action,
            String description,
            String oldValue,
            String newValue) {

        TaskActivity activity = TaskActivity.builder()
                .project(project)
                .task(task)
                .user(actor)
                .action(action)
                .description(description)
                .oldValue(oldValue)
                .newValue(newValue)
                .build();

        return activityRepository.save(activity);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ActivityResponse> getTaskActivities(
            Long taskId,
            Long currentUserId,
            boolean isAdmin,
            Pageable pageable) {

        SortValidator.validateSort(pageable.getSort(), ALLOWED_SORT_FIELDS);

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        Long projectId = task.getProject().getId();
        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
            throw new ForbiddenException("Access denied: You are not a member of this project");
        }

        Page<TaskActivity> page = activityRepository.findByTaskId(taskId, pageable);
        return PagedResponse.of(page.map(ActivityResponse::fromEntity));
    }

    @Transactional(readOnly = true)
    public PagedResponse<ActivityResponse> getProjectActivities(
            Long projectId,
            Long currentUserId,
            boolean isAdmin,
            Pageable pageable) {

        SortValidator.validateSort(pageable.getSort(), ALLOWED_SORT_FIELDS);

        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }

        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
            throw new ForbiddenException("Access denied: You are not a member of this project");
        }

        Page<TaskActivity> page = activityRepository.findByProjectId(projectId, pageable);
        return PagedResponse.of(page.map(ActivityResponse::fromEntity));
    }
}

