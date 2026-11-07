package com.company.taskmanager.project.service;

import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ConflictException;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.project.dto.AddMemberRequest;
import com.company.taskmanager.project.dto.ProjectMemberResponse;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectMemberService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final com.company.taskmanager.activity.service.ActivityService activityService;

    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> getMembers(Long projectId, Long currentUserId, boolean isAdmin) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }

        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
            throw new ForbiddenException("Access denied: You are not a member of this project");
        }

        return projectMemberRepository.findByProjectId(projectId)
                .stream()
                .map(ProjectMemberResponse::fromEntity)
                .toList();
    }

    @Transactional
    public ProjectMemberResponse addMember(Long projectId, AddMemberRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));

        if (project.isArchived()) {
            throw new BadRequestException("Cannot add members to an archived project");
        }

        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + request.getUserId()));

        if (!user.isActive()) {
            throw new BadRequestException("Cannot add an inactive user to a project");
        }

        if (projectMemberRepository.existsByProjectIdAndUserId(projectId, request.getUserId())) {
            throw new ConflictException("User is already a member of this project");
        }

        ProjectMember member = ProjectMember.builder()
                .project(project)
                .user(user)
                .build();

        ProjectMember saved = projectMemberRepository.save(member);

        activityService.recordActivity(
                project, null, user,
                com.company.taskmanager.activity.enums.ActivityAction.PROJECT_MEMBER_ADDED,
                "Added user '" + user.getName() + "' to project",
                null, user.getName()
        );

        log.info("Added user ID {} to project ID {}", user.getId(), projectId);
        return ProjectMemberResponse.fromEntity(saved);
    }

    @Transactional
    public void removeMember(Long projectId, Long targetUserId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));

        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User ID " + targetUserId + " is not a member of project ID " + projectId));

        // Business rule 5.4: Project creator cannot be removed through normal member removal endpoint
        if (project.getCreatedBy().getId().equals(targetUserId)) {
            throw new BadRequestException("The project creator cannot be removed from project members");
        }

        // Business rule 5.4: Cannot remove user while they have active assigned tasks
        long activeTasks = taskRepository.countActiveAssignedTasks(projectId, targetUserId);
        if (activeTasks > 0) {
            throw new BadRequestException("Cannot remove member who has " + activeTasks + " active assigned tasks. Reassign or complete their tasks first.");
        }

        projectMemberRepository.delete(member);

        activityService.recordActivity(
                project, null, member.getUser(),
                com.company.taskmanager.activity.enums.ActivityAction.PROJECT_MEMBER_REMOVED,
                "Removed user '" + member.getUser().getName() + "' from project",
                member.getUser().getName(), null
        );

        log.info("Removed member ID {} from project ID {}", targetUserId, projectId);
    }
}

