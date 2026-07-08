package com.elearning.models.services;

import com.elearning.exceptions.BusinessException;
import com.elearning.models.entities.*;
import com.elearning.models.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PeerReviewService {

    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final PeerReviewRepository peerReviewRepository;

    public Submission submitAssignment(Long userId, Long assignmentId, String content) {
        User student = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(404, "User not found"));

        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new BusinessException(404, "Assignment not found"));

        // Check if student is enrolled in the course
        List<Long> enrolledStudentIds = new ArrayList<>(
                enrollmentRepository.findStudentIdsEnrolledInCourse(assignment.getCourse().getId())
        );

        if (!enrolledStudentIds.contains(userId)) {
            throw new BusinessException(403, "Student is not enrolled in this course");
        }

        // Exclude the author of the submission
        enrolledStudentIds.remove(userId);

        // Check if we have at least 2 eligible peer reviewers
        if (enrolledStudentIds.size() < 2) {
            throw new BusinessException(400, "Not enough eligible students in the course to assign as reviewers");
        }

        // Randomly select 2 reviewers
        Collections.shuffle(enrolledStudentIds);
        Long reviewer1Id = enrolledStudentIds.get(0);
        Long reviewer2Id = enrolledStudentIds.get(1);

        User reviewer1 = userRepository.findById(reviewer1Id)
                .orElseThrow(() -> new BusinessException(404, "Reviewer 1 not found"));
        User reviewer2 = userRepository.findById(reviewer2Id)
                .orElseThrow(() -> new BusinessException(404, "Reviewer 2 not found"));

        // Create the submission
        Submission submission = new Submission();
        submission.setAssignment(assignment);
        submission.setStudent(student);
        submission.setContent(content);
        submission.setSubmittedAt(LocalDateTime.now());
        submission.setStatus("PENDING");
        submission = submissionRepository.save(submission);

        // Create peer review assignments
        PeerReview review1 = new PeerReview();
        review1.setSubmission(submission);
        review1.setReviewer(reviewer1);
        review1.setIsCompleted(false);
        peerReviewRepository.save(review1);

        PeerReview review2 = new PeerReview();
        review2.setSubmission(submission);
        review2.setReviewer(reviewer2);
        review2.setIsCompleted(false);
        peerReviewRepository.save(review2);

        return submission;
    }

    public void gradePeerReview(Long reviewerId, Long reviewId, Double score, String feedback) {
        PeerReview peerReview = peerReviewRepository.findById(reviewId)
                .orElseThrow(() -> new BusinessException(404, "Peer review assignment not found"));

        // Check if the reviewer is authorized
        if (!peerReview.getReviewer().getId().equals(reviewerId)) {
            throw new BusinessException(403, "Unauthorized: You are not assigned to review this submission");
        }

        // Check if a student attempts to review their own submission
        if (peerReview.getSubmission().getStudent().getId().equals(reviewerId)) {
            throw new BusinessException(400, "A student cannot review their own submission");
        }

        if (Boolean.TRUE.equals(peerReview.getIsCompleted())) {
            throw new BusinessException(400, "This peer review has already been completed");
        }

        // Update the peer review record
        peerReview.setScore(score);
        peerReview.setFeedback(feedback);
        peerReview.setReviewedAt(LocalDateTime.now());
        peerReview.setIsCompleted(true);
        peerReviewRepository.save(peerReview);

        // Check if all reviews for this submission are completed
        Submission submission = peerReview.getSubmission();
        List<PeerReview> reviews = peerReviewRepository.findBySubmissionId(submission.getId());

        boolean allCompleted = reviews.size() == 2 && reviews.stream().allMatch(PeerReview::getIsCompleted);
        if (allCompleted) {
            double totalScore = reviews.stream().mapToDouble(PeerReview::getScore).sum();
            submission.setScore(totalScore / 2.0);
            submission.setStatus("COMPLETED");
            submissionRepository.save(submission);
        }
    }
}
