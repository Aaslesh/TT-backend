package com.company.taskmanager.activity.repository;

import com.company.taskmanager.activity.entity.TaskActivity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TaskActivityRepository extends JpaRepository<TaskActivity, Long> {

    Page<TaskActivity> findByTaskId(Long taskId, Pageable pageable);

    Page<TaskActivity> findByProjectId(Long projectId, Pageable pageable);
}

