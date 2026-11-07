package com.company.taskmanager.comment;

import com.company.taskmanager.activity.enums.ActivityAction;
import com.company.taskmanager.activity.service.ActivityService;
import com.company.taskmanager.comment.dto.CommentResponse;
import com.company.taskmanager.comment.dto.CreateCommentRequest;
import com.company.taskmanager.comment.dto.UpdateCommentRequest;
import com.company.taskmanager.comment.entity.Comment;
import com.company.taskmanager.comment.repository.CommentRepository;
import com.company.taskmanager.comment.service.CommentService;
import com.company.taskmanager.common.exception.BadRequestException;
import com.company.taskmanager.common.exception.ForbiddenException;
import com.company.taskmanager.project.entity.Project;
import com.company.taskmanager.project.repository.ProjectMemberRepository;
import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.repository.TaskRepository;
import com.company.taskmanager.user.entity.User;
import com.company.taskmanager.user.enums.Role;
import com.company.taskmanager.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ActivityService activityService;

    @InjectMocks
    private CommentService commentService;

    private User alice;
    private User bob;
    private Project project;
    private Task task;
    private Comment comment;

    @BeforeEach
    void setUp() {
        alice = User.builder().id(1L).name("Alice").role(Role.USER).active(true).build();
        bob = User.builder().id(2L).name("Bob").role(Role.USER).active(true).build();

        project = Project.builder().id(10L).name("Main Project").archived(false).build();
        task = Task.builder().id(100L).project(project).title("Write Docs").build();
        comment = Comment.builder().id(1000L).task(task).user(alice).content("Initial comment").build();
    }

    @Test
    @DisplayName("Create comment succeeds and logs activity")
    void createCommentSuccess() {
        CreateCommentRequest request = CreateCommentRequest.builder().content("Looks good!").build();

        when(taskRepository.findById(100L)).thenReturn(Optional.of(task));
        when(projectMemberRepository.existsByProjectIdAndUserId(10L, 1L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId(1001L);
            return c;
        });

        CommentResponse response = commentService.createComment(100L, request, 1L, false);

        assertNotNull(response);
        assertEquals("Looks good!", response.getContent());
        verify(activityService, times(1)).recordActivity(
                eq(project), eq(task), eq(alice), eq(ActivityAction.COMMENT_CREATED),
                anyString(), isNull(), eq("Looks good!")
        );
    }

    @Test
    @DisplayName("Creating comment in archived project throws BadRequestException")
    void createCommentInArchivedProjectThrowsBadRequest() {
        project.setArchived(true);
        CreateCommentRequest request = CreateCommentRequest.builder().content("Comment").build();

        when(taskRepository.findById(100L)).thenReturn(Optional.of(task));

        assertThrows(BadRequestException.class, () -> commentService.createComment(100L, request, 1L, false));
    }

    @Test
    @DisplayName("Author editing own comment succeeds and logs activity")
    void authorEditCommentSuccess() {
        UpdateCommentRequest request = UpdateCommentRequest.builder().content("Updated comment").build();

        when(commentRepository.findByIdAndDeletedAtIsNull(1000L)).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));

        CommentResponse response = commentService.updateComment(1000L, request, 1L, false);

        assertNotNull(response);
        assertEquals("Updated comment", response.getContent());
        verify(activityService, times(1)).recordActivity(
                eq(project), eq(task), eq(alice), eq(ActivityAction.COMMENT_UPDATED),
                anyString(), eq("Initial comment"), eq("Updated comment")
        );
    }

    @Test
    @DisplayName("Non-author user editing comment throws ForbiddenException")
    void nonAuthorEditCommentThrowsForbidden() {
        UpdateCommentRequest request = UpdateCommentRequest.builder().content("Hacked").build();

        when(commentRepository.findByIdAndDeletedAtIsNull(1000L)).thenReturn(Optional.of(comment));

        assertThrows(ForbiddenException.class, () -> commentService.updateComment(1000L, request, 2L, false));
    }

    @Test
    @DisplayName("Admin moderating comment succeeds")
    void adminModeratesCommentSuccess() {
        UpdateCommentRequest request = UpdateCommentRequest.builder().content("Moderated content").build();

        when(commentRepository.findByIdAndDeletedAtIsNull(1000L)).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(99L)).thenReturn(Optional.of(User.builder().id(99L).role(Role.ADMIN).build()));

        CommentResponse response = commentService.updateComment(1000L, request, 99L, true);

        assertNotNull(response);
        assertEquals("Moderated content", response.getContent());
    }
}

