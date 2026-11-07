package com.company.taskmanager.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiErrorResponse {

    private boolean success;
    private String message;
    private List<FieldErrorItem> errors;
    @Builder.Default
    private OffsetDateTime timestamp = OffsetDateTime.now();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldErrorItem {
        private String field;
        private String message;
    }

    public static ApiErrorResponse of(String message) {
        return ApiErrorResponse.builder()
                .success(false)
                .message(message)
                .timestamp(OffsetDateTime.now())
                .build();
    }

    public static ApiErrorResponse of(String message, List<FieldErrorItem> errors) {
        return ApiErrorResponse.builder()
                .success(false)
                .message(message)
                .errors(errors)
                .timestamp(OffsetDateTime.now())
                .build();
    }
}

