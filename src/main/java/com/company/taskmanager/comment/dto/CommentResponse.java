package com.company.taskmanager.comment.dto;

import com.company.taskmanager.comment.entity.Comment;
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
public class CommentResponse {

    private Long id;
    private Long taskId;
    private UserResponse author;
    private String content;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public static CommentResponse fromEntity(Comment comment) {
        if (comment == null) {
            return null;
        }
        return CommentResponse.builder()
                .id(comment.getId())
                .taskId(comment.getTask().getId())
                .author(UserResponse.fromEntity(comment.getUser()))
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .build();
    }
}

