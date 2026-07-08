package com.elearning.controllers;

import com.elearning.advice.ApiResponse;
import com.elearning.exceptions.BusinessException;
import com.elearning.models.entities.PeerReview;
import com.elearning.models.entities.Submission;
import com.elearning.models.entities.User;
import com.elearning.models.repositories.PeerReviewRepository;
import com.elearning.models.repositories.UserRepository;
import com.elearning.models.services.PeerReviewService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/peer-reviews")
@RequiredArgsConstructor
public class PeerReviewController {

    private final PeerReviewService peerReviewService;
    private final UserRepository userRepository;
    private final PeerReviewRepository peerReviewRepository;

    @PostMapping("/submissions")
    public ResponseEntity<ApiResponse<Submission>> submitAssignment(
            @RequestBody SubmitAssignmentRequest request,
            Principal principal) {
        if (principal == null) {
            throw new BusinessException(401, "Unauthorized");
        }

        User student = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new BusinessException(404, "User not found"));

        Submission submission = peerReviewService.submitAssignment(
                student.getId(),
                request.getAssignmentId(),
                request.getContent()
        );

        return ResponseEntity.ok(ApiResponse.success(submission, "Submission created and reviewers assigned successfully"));
    }

    @GetMapping("/my-reviews")
    public ResponseEntity<ApiResponse<List<PeerReview>>> getMyReviews(Principal principal) {
        if (principal == null) {
            throw new BusinessException(401, "Unauthorized");
        }

        User reviewer = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new BusinessException(404, "User not found"));

        List<PeerReview> myReviews = peerReviewRepository.findByReviewerId(reviewer.getId());
        return ResponseEntity.ok(ApiResponse.success(myReviews, "Fetched assigned peer reviews successfully"));
    }

    @PostMapping("/{reviewId}/grade")
    public ResponseEntity<ApiResponse<Void>> gradePeerReview(
            @PathVariable Long reviewId,
            @RequestBody GradeReviewRequest request,
            Principal principal) {
        if (principal == null) {
            throw new BusinessException(401, "Unauthorized");
        }

        User reviewer = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new BusinessException(404, "User not found"));

        peerReviewService.gradePeerReview(
                reviewer.getId(),
                reviewId,
                request.getScore(),
                request.getFeedback()
        );

        return ResponseEntity.ok(ApiResponse.success(null, "Peer review graded successfully"));
    }

    @Data
    public static class SubmitAssignmentRequest {
        private Long assignmentId;
        private String content;
    }

    @Data
    public static class GradeReviewRequest {
        private Double score;
        private String feedback;
    }
}
