package com.company.taskmanager.common.util;

import com.company.taskmanager.common.exception.BadRequestException;
import org.springframework.data.domain.Sort;

import java.util.Set;

public final class SortValidator {

    private SortValidator() {}

    public static void validateSortField(String fieldName, Set<String> allowedFields) {
        if (fieldName == null || fieldName.isBlank()) {
            return;
        }
        if (!allowedFields.contains(fieldName)) {
            throw new BadRequestException("Invalid sort field: '" + fieldName + "'. Allowed fields: " + allowedFields);
        }
    }

    public static void validateSort(Sort sort, Set<String> allowedFields) {
        if (sort == null) {
            return;
        }
        for (Sort.Order order : sort) {
            validateSortField(order.getProperty(), allowedFields);
        }
    }
}

