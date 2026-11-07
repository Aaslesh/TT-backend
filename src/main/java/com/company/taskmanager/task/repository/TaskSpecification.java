package com.company.taskmanager.task.repository;

import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.enums.TaskPriority;
import com.company.taskmanager.task.enums.TaskStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class TaskSpecification {

    private TaskSpecification() {}

    public static Specification<Task> filterTasks(
            Long projectId,
            Collection<Long> accessibleProjectIds,
            TaskStatus status,
            TaskPriority priority,
            Long assigneeId,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            Boolean overdue,
            String keyword,
            LocalDate currentBusinessDate) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Always exclude soft-deleted tasks
            predicates.add(cb.isNull(root.get("deletedAt")));

            // Project filtering
            if (projectId != null) {
                predicates.add(cb.equal(root.get("project").get("id"), projectId));
            } else if (accessibleProjectIds != null) {
                // Restrict to accessible projects for regular users
                predicates.add(root.get("project").get("id").in(accessibleProjectIds));
            }

            // Status filter
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            // Priority filter
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }

            // Assignee filter
            if (assigneeId != null) {
                predicates.add(cb.equal(root.get("assignee").get("id"), assigneeId));
            }

            // Due date range
            if (dueDateFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dueDate"), dueDateFrom));
            }
            if (dueDateTo != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("dueDate"), dueDateTo));
            }

            // Dynamic overdue filter
            if (Boolean.TRUE.equals(overdue)) {
                predicates.add(cb.lessThan(root.get("dueDate"), currentBusinessDate));
                predicates.add(cb.notEqual(root.get("status"), TaskStatus.DONE));
            } else if (Boolean.FALSE.equals(overdue)) {
                Predicate notOverdueByDate = cb.greaterThanOrEqualTo(root.get("dueDate"), currentBusinessDate);
                Predicate isDone = cb.equal(root.get("status"), TaskStatus.DONE);
                Predicate hasNoDueDate = cb.isNull(root.get("dueDate"));
                predicates.add(cb.or(notOverdueByDate, isDone, hasNoDueDate));
            }

            // Keyword filter (title or description)
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                Predicate titleMatch = cb.like(cb.lower(root.get("title")), pattern);
                Predicate descMatch = cb.like(cb.lower(root.get("description")), pattern);
                predicates.add(cb.or(titleMatch, descMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}

