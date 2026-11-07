package com.company.taskmanager.project.repository;

import com.company.taskmanager.project.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Query("SELECT p FROM Project p WHERE p.id IN (" +
           "  SELECT pm.project.id FROM ProjectMember pm WHERE pm.user.id = :userId" +
           ")")
    Page<Project> findAccessibleProjects(@Param("userId") Long userId, Pageable pageable);
}

