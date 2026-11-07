package com.company.taskmanager.task.repository;

import com.company.taskmanager.dashboard.dto.TaskMetricsProjection;
import com.company.taskmanager.task.entity.Task;
import com.company.taskmanager.task.enums.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    @Query("SELECT COUNT(t) FROM Task t WHERE t.project.id = :projectId AND t.assignee.id = :userId AND t.deletedAt IS NULL AND t.status <> 'DONE'")
    long countActiveAssignedTasks(@Param("projectId") Long projectId, @Param("userId") Long userId);

    @Query("SELECT new com.company.taskmanager.dashboard.dto.TaskMetricsProjection(" +
           "COUNT(t), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.TODO THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.IN_PROGRESS THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.dueDate < :currentDate AND t.status <> com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END)" +
           ") FROM Task t WHERE t.deletedAt IS NULL")
    TaskMetricsProjection calculateGlobalMetrics(@Param("currentDate") LocalDate currentDate);

    @Query("SELECT new com.company.taskmanager.dashboard.dto.TaskMetricsProjection(" +
           "COUNT(t), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.TODO THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.IN_PROGRESS THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.dueDate < :currentDate AND t.status <> com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END)" +
           ") FROM Task t WHERE t.deletedAt IS NULL AND t.project.id = :projectId")
    TaskMetricsProjection calculateMetricsForProject(
           @Param("projectId") Long projectId,
           @Param("currentDate") LocalDate currentDate);

    @Query("SELECT new com.company.taskmanager.dashboard.dto.TaskMetricsProjection(" +
           "COUNT(t), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.TODO THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.IN_PROGRESS THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.dueDate < :currentDate AND t.status <> com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END)" +
           ") FROM Task t WHERE t.deletedAt IS NULL AND t.project.id IN :projectIds")
    TaskMetricsProjection calculateMetricsForProjects(
           @Param("projectIds") Collection<Long> projectIds,
           @Param("currentDate") LocalDate currentDate);

    @Query("SELECT new com.company.taskmanager.dashboard.dto.TaskMetricsProjection(" +
           "COUNT(t), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.TODO THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.IN_PROGRESS THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.status = com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END), " +
           "SUM(CASE WHEN t.dueDate < :currentDate AND t.status <> com.company.taskmanager.task.enums.TaskStatus.DONE THEN 1L ELSE 0L END)" +
           ") FROM Task t WHERE t.deletedAt IS NULL AND t.assignee.id = :userId AND t.project.id IN :projectIds")
    TaskMetricsProjection calculateMetricsForUserAssignedTasks(
           @Param("userId") Long userId,
           @Param("projectIds") Collection<Long> projectIds,
           @Param("currentDate") LocalDate currentDate);
}

