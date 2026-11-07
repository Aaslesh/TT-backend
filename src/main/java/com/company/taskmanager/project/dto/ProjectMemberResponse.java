package com.company.taskmanager.project.dto;

import com.company.taskmanager.project.entity.ProjectMember;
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
public class ProjectMemberResponse {

    private Long id;
    private Long projectId;
    private UserResponse user;
    private OffsetDateTime joinedAt;

    public static ProjectMemberResponse fromEntity(ProjectMember member) {
        if (member == null) {
            return null;
        }
        return ProjectMemberResponse.builder()
                .id(member.getId())
                .projectId(member.getProject().getId())
                .user(UserResponse.fromEntity(member.getUser()))
                .joinedAt(member.getJoinedAt())
                .build();
    }
}

