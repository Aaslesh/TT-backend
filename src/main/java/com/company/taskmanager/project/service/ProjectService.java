package com.company.taskmanager.project.service;

import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.common.response.PagedResponse;
import com.company.taskmanager.common.util.SortValidator;
import com.company.taskmanager.project.dto.CreateProjectRequest;
import com.company.taskmanager.project.dto.ProjectResponse;
import com.company.taskmanager.project.dto.UpdateProjectRequest;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.entity.ProjectMember;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.project.repository.ProjectRepository;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.repository.UserRepository;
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
public class ProjectService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "startDate", "deadline", "archived", "createdAt", "updatedAt"
    );

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final com.company.taskmanager.activity.service.ActivityService activityService;

    @Transactional
    public ProjectResponse createProject(CreateProjectRequest request, Long creatorId) {
        validateProjectDates(request.getStartDate(), request.getDeadline());

        User creator = userRepository.findById(creatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + creatorId));

        Project project = Project.builder()
                .name(request.getName().trim())
                .description(request.getDescription())
                .startDate(request.getStartDate())
                .deadline(request.getDeadline())
                .archived(false)
                .createdBy(creator)
                .build();

        Project savedProject = projectRepository.save(project);

        // Project creator automatically becomes the first member
        ProjectMember creatorMembership = ProjectMember.builder()
                .project(savedProject)
                .user(creator)
                .build();
        projectMemberRepository.save(creatorMembership);

        activityService.recordActivity(
                savedProject, null, creator,
                com.company.taskmanager.activity.enums.ActivityAction.PROJECT_CREATED,
                "Created project '" + savedProject.getName() + "'",
                null, savedProject.getName()
        );

        log.info("Project '{}' (ID: {}) created by user ID {}", savedProject.getName(), savedProject.getId(), creatorId);
        return ProjectResponse.fromEntity(savedProject);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ProjectResponse> getProjects(Long currentUserId, boolean isAdmin, Pageable pageable) {
        SortValidator.validateSort(pageable.getSort(), ALLOWED_SORT_FIELDS);

        Page<Project> page;
        if (isAdmin) {
            page = projectRepository.findAll(pageable);
        } else {
            page = projectRepository.findAccessibleProjects(currentUserId, pageable);
        }

        return PagedResponse.of(page.map(ProjectResponse::fromEntity));
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long projectId, Long currentUserId, boolean isAdmin) {
        Project project = findProjectById(projectId);

        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
            throw new ForbiddenException("Access denied: You are not a member of this project");
        }

        return ProjectResponse.fromEntity(project);
    }

    @Transactional
    public ProjectResponse updateProject(Long projectId, UpdateProjectRequest request, Long currentUserId, boolean isAdmin) {
        Project project = findProjectById(projectId);

        if (project.isArchived()) {
            throw new BadRequestException("Cannot modify an archived project");
        }

        if (!isAdmin && !project.getCreatedBy().getId().equals(currentUserId)) {
            throw new ForbiddenException("Access denied: You can only edit projects you created");
        }

        validateProjectDates(request.getStartDate(), request.getDeadline());

        project.setName(request.getName().trim());
        project.setDescription(request.getDescription());
        project.setStartDate(request.getStartDate());
        project.setDeadline(request.getDeadline());

        Project updated = projectRepository.save(project);

        User actor = userRepository.findById(currentUserId).orElse(null);
        activityService.recordActivity(
                updated, null, actor,
                com.company.taskmanager.activity.enums.ActivityAction.PROJECT_UPDATED,
                "Updated project '" + updated.getName() + "'",
                null, updated.getName()
        );

        log.info("Project ID {} updated by user ID {}", projectId, currentUserId);
        return ProjectResponse.fromEntity(updated);
    }

    @Transactional
    public ProjectResponse archiveProject(Long projectId) {
        Project project = findProjectById(projectId);
        if (project.isArchived()) {
            throw new BadRequestException("Project is already archived");
        }
        project.setArchived(true);
        Project saved = projectRepository.save(project);

        activityService.recordActivity(
                saved, null, null,
                com.company.taskmanager.activity.enums.ActivityAction.PROJECT_ARCHIVED,
                "Archived project '" + saved.getName() + "'",
                "false", "true"
        );

        log.info("Project ID {} archived by admin", projectId);
        return ProjectResponse.fromEntity(saved);
    }

    @Transactional
    public ProjectResponse restoreProject(Long projectId) {
        Project project = findProjectById(projectId);
        if (!project.isArchived()) {
            throw new BadRequestException("Project is not archived");
        }
        project.setArchived(false);
        Project saved = projectRepository.save(project);

        activityService.recordActivity(
                saved, null, null,
                com.company.taskmanager.activity.enums.ActivityAction.PROJECT_RESTORED,
                "Restored project '" + saved.getName() + "'",
                "true", "false"
        );

        log.info("Project ID {} restored by admin", projectId);
        return ProjectResponse.fromEntity(saved);
    }

    public Project findProjectById(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));
    }

    private void validateProjectDates(java.time.LocalDate startDate, java.time.LocalDate deadline) {
        if (startDate != null && deadline != null && startDate.isAfter(deadline)) {
            throw new BadRequestException("Project start date cannot be later than its deadline");
        }
    }
}

