package com.company.taskmanager.comment.service;

import com.company.taskmanager.activity.enums.ActivityAction;
import com.company.taskmanager.activity.service.ActivityService;
import com.company.taskmanager.comment.dto.CommentResponse;
import com.company.taskmanager.comment.dto.CreateCommentRequest;
import com.company.taskmanager.comment.dto.UpdateCommentRequest;
import com.company.taskmanager.comment.entity.Comment;
import com.company.taskmanager.comment.repository.CommentRepository;
import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.common.exception.ResourceNotFoundException;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final ActivityService activityService;

    @Transactional
    public CommentResponse createComment(Long taskId, CreateCommentRequest request, Long currentUserId, boolean isAdmin) {
        Task task = findActiveTaskById(taskId);
        Project project = task.getProject();

        if (project.isArchived()) {
            throw new BadRequestException("Cannot add comments to tasks in an archived project");
        }

        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(project.getId(), currentUserId)) {
            throw new ForbiddenException("Access denied: You must be a member of this project to comment");
        }

        User author = findUserById(currentUserId);
        Comment comment = Comment.builder()
                .task(task)
                .user(author)
                .content(request.getContent().trim())
                .build();

        Comment saved = commentRepository.save(comment);

        // Record activity
        activityService.recordActivity(
                project, task, author, ActivityAction.COMMENT_CREATED,
                "Added comment on task '" + task.getTitle() + "'",
                null, saved.getContent()
        );

        log.info("Comment ID {} created on task ID {} by user ID {}", saved.getId(), taskId, currentUserId);
        return CommentResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long taskId, Long currentUserId, boolean isAdmin) {
        Task task = findActiveTaskById(taskId);
        Long projectId = task.getProject().getId();

        if (!isAdmin && !projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUserId)) {
            throw new ForbiddenException("Access denied: You are not a member of this project");
        }

        return commentRepository.findByTaskIdAndDeletedAtIsNullOrderByCreatedAtAsc(taskId)
                .stream()
                .map(CommentResponse::fromEntity)
                .toList();
    }

    @Transactional
    public CommentResponse updateComment(Long commentId, UpdateCommentRequest request, Long currentUserId, boolean isAdmin) {
        Comment comment = findActiveCommentById(commentId);
        Task task = comment.getTask();
        Project project = task.getProject();

        if (project.isArchived()) {
            throw new BadRequestException("Cannot update comments in an archived project");
        }

        // Author or ADMIN can edit comments
        if (!isAdmin && !comment.getUser().getId().equals(currentUserId)) {
            throw new ForbiddenException("Access denied: You can only edit your own comments");
        }

        String oldContent = comment.getContent();
        comment.setContent(request.getContent().trim());
        Comment updated = commentRepository.save(comment);

        User actor = findUserById(currentUserId);
        activityService.recordActivity(
                project, task, actor, ActivityAction.COMMENT_UPDATED,
                "Updated comment on task '" + task.getTitle() + "'",
                oldContent, updated.getContent()
        );

        log.info("Comment ID {} updated by user ID {}", commentId, currentUserId);
        return CommentResponse.fromEntity(updated);
    }

    @Transactional
    public void deleteComment(Long commentId, Long currentUserId, boolean isAdmin) {
        Comment comment = findActiveCommentById(commentId);
        Task task = comment.getTask();
        Project project = task.getProject();

        // Author or ADMIN can delete/moderate comments
        if (!isAdmin && !comment.getUser().getId().equals(currentUserId)) {
            throw new ForbiddenException("Access denied: You can only delete your own comments");
        }

        comment.setDeletedAt(OffsetDateTime.now());
        commentRepository.save(comment);

        User actor = findUserById(currentUserId);
        activityService.recordActivity(
                project, task, actor, ActivityAction.COMMENT_DELETED,
                "Deleted comment on task '" + task.getTitle() + "'",
                comment.getContent(), null
        );

        log.info("Comment ID {} soft-deleted by user ID {}", commentId, currentUserId);
    }

    private Task findActiveTaskById(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));
        if (task.getDeletedAt() != null) {
            throw new ResourceNotFoundException("Task not found with ID: " + taskId);
        }
        return task;
    }

    private Comment findActiveCommentById(Long commentId) {
        return commentRepository.findByIdAndDeletedAtIsNull(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with ID: " + commentId));
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }
}

