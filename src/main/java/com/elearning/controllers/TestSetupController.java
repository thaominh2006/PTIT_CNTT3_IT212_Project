package com.elearning.controllers;

import com.elearning.advice.ApiResponse;
import com.elearning.models.entities.*;
import com.elearning.models.repositories.*;
import com.elearning.security.jwt.JwtUtil;
import com.elearning.security.principal.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class TestSetupController {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final PeerReviewRepository peerReviewRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;

    @PostMapping("/test-setup")
    public ResponseEntity<ApiResponse<Map<String, Object>>> bootstrapTestData() {
        // 1. Delete dependent tables in order to avoid foreign key conflicts
        peerReviewRepository.deleteAll();
        submissionRepository.deleteAll();
        assignmentRepository.deleteAll();
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();

        // 2. Delete test users
        List<String> emails = List.of("instructor@elearning.com", "studentA@elearning.com", "studentB@elearning.com", "studentC@elearning.com");
        for (String email : emails) {
            userRepository.findByEmail(email).ifPresent(userRepository::delete);
        }

        // 3. Create test users
        User instructor = new User();
        instructor.setFullName("Instructor Test");
        instructor.setEmail("instructor@elearning.com");
        instructor.setPassword(passwordEncoder.encode("123456"));
        instructor.setRole("INSTRUCTOR");
        userRepository.save(instructor);

        User studentA = new User();
        studentA.setFullName("Student A");
        studentA.setEmail("studentA@elearning.com");
        studentA.setPassword(passwordEncoder.encode("123456"));
        studentA.setRole("STUDENT");
        userRepository.save(studentA);

        User studentB = new User();
        studentB.setFullName("Student B");
        studentB.setEmail("studentB@elearning.com");
        studentB.setPassword(passwordEncoder.encode("123456"));
        studentB.setRole("STUDENT");
        userRepository.save(studentB);

        User studentC = new User();
        studentC.setFullName("Student C");
        studentC.setEmail("studentC@elearning.com");
        studentC.setPassword(passwordEncoder.encode("123456"));
        studentC.setRole("STUDENT");
        userRepository.save(studentC);

        // 4. Create Course
        Course course = new Course();
        course.setTitle("CS101: Introduction to Programming");
        course.setDescription("Learn Java step by step");
        course.setInstructor(instructor);
        courseRepository.save(course);

        // 5. Enroll Students in Course
        Enrollment enrollmentA = new Enrollment();
        enrollmentA.setStudent(studentA);
        enrollmentA.setCourse(course);
        enrollmentA.setEnrolledAt(LocalDateTime.now());
        enrollmentRepository.save(enrollmentA);

        Enrollment enrollmentB = new Enrollment();
        enrollmentB.setStudent(studentB);
        enrollmentB.setCourse(course);
        enrollmentB.setEnrolledAt(LocalDateTime.now());
        enrollmentRepository.save(enrollmentB);

        Enrollment enrollmentC = new Enrollment();
        enrollmentC.setStudent(studentC);
        enrollmentC.setCourse(course);
        enrollmentC.setEnrolledAt(LocalDateTime.now());
        enrollmentRepository.save(enrollmentC);

        // 6. Create Assignment
        Assignment assignment = new Assignment();
        assignment.setTitle("OOP Basics Homework");
        assignment.setDescription("Submit your Java OOP code.");
        assignment.setMaxScore(100.0);
        assignment.setDueDate(LocalDateTime.now().plusDays(7));
        assignment.setCourse(course);
        assignmentRepository.save(assignment);

        // 7. Generate JWT Tokens for all users
        UserDetails instructorDetails = userDetailsService.loadUserByUsername("instructor@elearning.com");
        UserDetails studentADetails = userDetailsService.loadUserByUsername("studentA@elearning.com");
        UserDetails studentBDetails = userDetailsService.loadUserByUsername("studentB@elearning.com");
        UserDetails studentCDetails = userDetailsService.loadUserByUsername("studentC@elearning.com");

        Map<String, Object> result = new HashMap<>();
        result.put("assignmentId", assignment.getId());
        result.put("courseId", course.getId());
        result.put("instructorToken", jwtUtil.generateToken(instructorDetails));
        result.put("studentAToken", jwtUtil.generateToken(studentADetails));
        result.put("studentBToken", jwtUtil.generateToken(studentBDetails));
        result.put("studentCToken", jwtUtil.generateToken(studentCDetails));

        return ResponseEntity.ok(ApiResponse.success(result, "Test data bootstrapped successfully"));
    }
}
