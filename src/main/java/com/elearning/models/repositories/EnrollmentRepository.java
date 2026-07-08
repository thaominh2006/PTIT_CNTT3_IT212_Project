package com.elearning.models.repositories;

import com.elearning.models.entities.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    
    List<Enrollment> findByCourseId(Long courseId);

    @Query("SELECT e.student.id FROM Enrollment e WHERE e.course.id = :courseId AND e.student.role = 'STUDENT'")
    List<Long> findStudentIdsEnrolledInCourse(@Param("courseId") Long courseId);
}
