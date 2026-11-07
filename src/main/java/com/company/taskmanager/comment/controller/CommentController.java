package com.company.taskmanager.comment.controller;

import com.company.taskmanager.comment.dto.CommentResponse;
import com.company.taskmanager.comment.dto.CreateCommentRequest;
import com.company.taskmanager.comment.dto.UpdateCommentRequest;
import com.company.taskmanager.comment.service.CommentService;
import com.company.taskmanager.common.response.ApiResponse;
import com.company.taskmanager.common.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Comments", description = "Endpoints for task comments and moderation")
public class CommentController {

    private final CommentService commentService;

    @PostMapping("/tasks/{taskId}/comments")
    @Operation(summary = "Add a comment to an accessible task")
    public ResponseEntity<ApiResponse<CommentResponse>> createComment(
            @PathVariable Long taskId,
            @Valid @RequestBody CreateCommentRequest request) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        CommentResponse response = commentService.createComment(taskId, request, currentUserId, isAdmin);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Comment added successfully", response));
    }

    @GetMapping("/tasks/{taskId}/comments")
    @Operation(summary = "Get all comments for a task")
    public ResponseEntity<ApiResponse<List<CommentResponse>>> getComments(@PathVariable Long taskId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        List<CommentResponse> comments = commentService.getComments(taskId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(comments));
    }

    @PutMapping("/comments/{commentId}")
    @Operation(summary = "Update comment (Author or ADMIN only)")
    public ResponseEntity<ApiResponse<CommentResponse>> updateComment(
            @PathVariable Long commentId,
            @Valid @RequestBody UpdateCommentRequest request) {

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        CommentResponse response = commentService.updateComment(commentId, request, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success("Comment updated successfully", response));
    }

    @DeleteMapping("/comments/{commentId}")
    @Operation(summary = "Delete comment (Author or ADMIN only)")
    public ResponseEntity<ApiResponse<Void>> deleteComment(@PathVariable Long commentId) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.isCurrentUserAdmin();
        commentService.deleteComment(commentId, currentUserId, isAdmin);
        return ResponseEntity.ok(ApiResponse.success("Comment deleted successfully"));
    }
}

