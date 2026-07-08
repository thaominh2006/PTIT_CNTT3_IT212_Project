# Software Requirements Specification (SRS)
## Feature: Peer Review (Cross-Grading) System

**Version:** 1.0.0  
**Date:** July 8, 2026  
**Author:** Senior Software Analyst & Technical Writer  
**Status:** Draft for Review  

---

## 1. Introduction

### 1.1 Purpose
This document specifies the software requirements and system design for the **Peer Review (Cross-Grading)** feature. Due to high student enrollment in courses, instructors are unable to grade all submissions in a timely manner. The Peer Review system automates the grading workflow by assigning students to grade their peers' work, distributing the grading load while maintaining academic integrity.

### 1.2 Scope
This feature includes:
- Automated, randomized assignment of two (2) peer reviewers to each assignment submission.
- Independent double-blind scoring by the assigned peer reviewers.
- Automated calculation of the final official submission score based on the average of peer reviews once both are submitted.
- Handling edge cases such as low course enrollment, unenrollments, and grading deadlines.

---

## 2. Existing System Analysis

The current e-learning base project contains two core entities: `User` and `Course`.

### 2.1 Existing Entities

#### 1. `User` ([User.java](file:///c:/Users/Admin/Downloads/elearning_base-main/elearning_base-main/src/main/java/com/elearning/models/entities/User.java))
Represents system users (Students and Instructors).
- **Table Name:** `users`
- **Fields:**
  - `id` (Long, PK, IDENTITY)
  - `fullName` (String)
  - `email` (String, Unique)
  - `password` (String, BCrypt Encrypted)
  - `role` (String: `STUDENT` or `INSTRUCTOR`)

#### 2. `Course` ([Course.java](file:///c:/Users/Admin/Downloads/elearning_base-main/elearning_base-main/src/main/java/com/elearning/models/entities/Course.java))
Represents courses managed by instructors.
- **Table Name:** `courses`
- **Fields:**
  - `id` (Long, PK, IDENTITY)
  - `title` (String)
  - `description` (String)
  - `instructor` (User, `@ManyToOne` mapping to `users.id`)

### 2.2 Architectural Gap
Currently, there is no entity representing student enrollment in a course. To satisfy the business requirement that *"reviewers must be students already enrolled in the same course"*, we must introduce a **Course Enrollment** mechanism. 

---

## 3. Data Model & Schema Design

To support Peer Review, we introduce four new entities: `Enrollment`, `Assignment`, `Submission`, and `PeerReview`.

### 3.1 Entity Relationship Diagram (ERD)

```mermaid
erDiagram
    users ||--o{ enrollments : "registers"
    courses ||--o{ enrollments : "has"
    courses ||--o{ assignments : "contains"
    users ||--o{ courses : "instructs"
    assignments ||--o{ submissions : "collects"
    users ||--o{ submissions : "submits"
    submissions ||--o{ peer_reviews : "receives"
    users ||--o{ peer_reviews : "conducts"

    users {
        Long id PK
        String fullName
        String email UK
        String password
        String role
    }

    courses {
        Long id PK
        String title
        String description
        Long instructor_id FK
    }

    enrollments {
        Long id PK
        Long student_id FK
        Long course_id FK
        DateTime enrolledAt
    }

    assignments {
        Long id PK
        String title
        String description
        Double maxScore
        DateTime dueDate
        Long course_id FK
    }

    submissions {
        Long id PK
        Long assignment_id FK
        Long student_id FK
        String content
        DateTime submittedAt
        Double score "NULL until COMPLETED"
        String status "'PENDING', 'COMPLETED', 'PENDING_INSTRUCTOR'"
    }

    peer_reviews {
        Long id PK
        Long submission_id FK
        Long reviewer_id FK
        Double score "NULL until graded"
        String feedback "NULL until graded"
        DateTime reviewedAt "NULL until graded"
        Boolean isCompleted
    }
```

### 3.2 Detailed Schema Specifications

#### 1. `Enrollment` Entity
Tracks student enrollment in courses. This is a join entity between `User` and `Course`.
*   **Table Name:** `enrollments`
*   **Unique Constraint:** `(student_id, course_id)` - A student can enroll in a course only once.
*   **Fields:**
    *   `id` (`Long`): Primary key, auto-increment.
    *   `student` (`User`): `@ManyToOne` reference to `users.id`, nullable = false. Role must be `STUDENT`.
    *   `course` (`Course`): `@ManyToOne` reference to `courses.id`, nullable = false.
    *   `enrolledAt` (`LocalDateTime`): Timestamp of enrollment, defaults to current time.

#### 2. `Assignment` Entity
Created by instructors for a specific course.
*   **Table Name:** `assignments`
*   **Fields:**
    *   `id` (`Long`): Primary key, auto-increment.
    *   `title` (`String`): Title of the assignment, nullable = false.
    *   `description` (`String`): Detailed text, nullable = true.
    *   `maxScore` (`Double`): Maximum achievable score, default `100.0`.
    *   `dueDate` (`LocalDateTime`): Assignment deadline, nullable = false.
    *   `course` (`Course`): `@ManyToOne` reference to `courses.id`, nullable = false.

#### 3. `Submission` Entity
Students submit their work against an assignment.
*   **Table Name:** `submissions`
*   **Fields:**
    *   `id` (`Long`): Primary key, auto-increment.
    *   `assignment` (`Assignment`): `@ManyToOne` reference to `assignments.id`, nullable = false.
    *   `student` (`User`): `@ManyToOne` reference to `users.id`, nullable = false. The student who authored the submission.
    *   `content` (`String`): Text or file path/URL containing the student's solution.
    *   `submittedAt` (`LocalDateTime`): Timestamp of submission, nullable = false.
    *   `score` (`Double`): Calculated official grade (average of peer scores), nullable = true.
    *   `status` (`String`): Status of the submission:
        *   `PENDING`: Reviewers assigned, waiting for grades.
        *   `COMPLETED`: Both reviewers have graded, official score computed.
        *   `PENDING_INSTRUCTOR`: Insufficient enrollment to assign peer reviewers; escalated to instructor grading.

#### 4. `PeerReview` Entity
Represents the assignment of a reviewer to a submission and holds their specific score and feedback.
*   **Table Name:** `peer_reviews`
*   **Unique Constraint:** `(submission_id, reviewer_id)` - A reviewer can review a submission only once.
*   **Fields:**
    *   `id` (`Long`): Primary key, auto-increment.
    *   `submission` (`Submission`): `@ManyToOne` reference to `submissions.id`, nullable = false.
    *   `reviewer` (`User`): `@ManyToOne` reference to `users.id`, nullable = false. The reviewer assigned (must be a student, not the author, enrolled in the same course).
    *   `score` (`Double`): Grade assigned by the reviewer, nullable = true.
    *   `feedback` (`String`): Comments written by the reviewer, nullable = true.
    *   `reviewedAt` (`LocalDateTime`): Timestamp when review was submitted, nullable = true.
    *   `isCompleted` (`Boolean`): Flag indicating if the review is finalized, defaults to `false`.

---

## 4. Business Logic & Algorithms

### 4.1 Random Reviewer Assignment Algorithm
When a student creates a `Submission` for an `Assignment`:

```
Algorithm: AssignReviewers(submission)
Input: A new Submission object
Output: None (creates database records)

1. Get the Course associated with the Submission's Assignment:
   course = submission.assignment.course
   
2. Get the Author of the Submission:
   author = submission.student
   
3. Query all students enrolled in the Course, excluding the Author:
   eligibleStudents = Query("SELECT e.student FROM Enrollment e 
                             WHERE e.course = :course 
                             AND e.student <> :author 
                             AND e.student.role = 'STUDENT'")
                             
4. Check the size of eligibleStudents:
   if size(eligibleStudents) < 2:
       // Edge Case: Insufficient reviewers
       submission.status = "PENDING_INSTRUCTOR"
       Save(submission)
       LogWarning("Insufficient enrollment for Peer Review. Submission " + submission.id + " flagged for Instructor.")
       return
       
5. Randomly select exactly 2 students from eligibleStudents:
   Shuffle(eligibleStudents)
   reviewer1 = eligibleStudents[0]
   reviewer2 = eligibleStudents[1]
   
6. Create two PeerReview records:
   review1 = PeerReview(submission = submission, reviewer = reviewer1, isCompleted = false)
   review2 = PeerReview(submission = submission, reviewer = reviewer2, isCompleted = false)
   
7. Save both PeerReview records:
   Save(review1)
   Save(review2)
   
8. Set Submission status to PENDING:
   submission.status = "PENDING"
   submission.score = null
   Save(submission)
```

### 4.2 Scoring & Status Calculation
When a reviewer submits their score and feedback for a `PeerReview` record:

```
Algorithm: SubmitReview(peerReview, score, feedback)
Input: PeerReview object, score, feedback
Output: None (updates database records)

1. Validate:
   if peerReview.isCompleted == true:
       ThrowException("Review has already been finalized.")
       
2. Update the PeerReview:
   peerReview.score = score
   peerReview.feedback = feedback
   peerReview.reviewedAt = CurrentTime()
   peerReview.isCompleted = true
   Save(peerReview)
   
3. Fetch all PeerReview records for the associated submission:
   allReviews = Query("SELECT r FROM PeerReview r WHERE r.submission = :submission", peerReview.submission)
   
4. Check if all assigned reviews are completed:
   allDone = true
   sumScores = 0.0
   count = 0
   
   for review in allReviews:
       if review.isCompleted == false:
           allDone = false
           break
       sumScores += review.score
       count++
       
5. If all reviews are completed, finalize the submission score:
   if allDone == true AND count == 2:
       submission = peerReview.submission
       submission.score = sumScores / 2.0
       submission.status = "COMPLETED"
       Save(submission)
```

---

## 5. Edge Cases & Fail-safes

### 5.1 Low Course Enrollment (Less than 3 Students)
*   **Problem:** If a course has only 1 or 2 students enrolled, it is impossible to assign 2 distinct peer reviewers who are not the submission owner.
*   **Resolution:**
    *   The system flags the submission as `PENDING_INSTRUCTOR` instead of failing with an exception.
    *   The e-learning system notifies the Course Instructor that they must grade this submission directly.
    *   Instructors can access these submissions via an "Instructor Grading Queue" panel.

### 5.2 Reviewer Unenrolls / Drops Out
*   **Problem:** An assigned reviewer drops out of the course or their account is deleted after they have been assigned reviews but before they submit their grades.
*   **Resolution:**
    *   **Trigger:** Upon student unenrollment from a course, the system queries all pending, uncompleted `PeerReview` records where the student is the `reviewer` for submissions in that course.
    *   **Action:** For each matching pending review:
        1. Find a new random eligible reviewer (enrolled in the course, not the author, and not the other already-assigned reviewer).
        2. If a new reviewer is found, update the `reviewer` field on the existing `PeerReview` record to the new reviewer and reset any draft data.
        3. If no other eligible student is available (e.g., due to dropping enrollment numbers), escalate the submission to the instructor (`status = PENDING_INSTRUCTOR`) and delete the orphaned `PeerReview` record.

### 5.3 Review Deadline Expiration / Non-Responsive Reviewers
*   **Problem:** Students do not complete their peer reviews by the deadline, blocking their peer from receiving a grade.
*   **Resolution:**
    *   Introduce a system configuration parameter `peer_review_duration_days` (e.g., 3 days).
    *   A nightly cron job finds `PENDING` submissions that have passed their review deadline.
    *   **Fallback Strategies:**
        *   **Strategy A (Instructor Intervention):** The system flags these submissions as `PENDING_INSTRUCTOR` so the instructor can grade them or manually override the review assignments.
        *   **Strategy B (Partial Grading):** If one reviewer completed their work and the other did not, the system can be configured to use the single reviewer's score, or trigger an auto-reassignment to a fresh reviewer. *Recommended:* Fall back to instructor intervention to ensure grading reliability.

### 5.4 Concurrency & Race Conditions in Final Score Calculation
*   **Problem:** If both reviewers submit their peer grades at the exact same moment, both concurrent requests might read `isCompleted` states before the updates are committed, leading to an incorrect status check or duplicate calculations.
*   **Resolution:**
    *   Use **Optimistic Locking** on the `Submission` entity by adding a `@Version` field. This prevents concurrent modification conflicts during final status updating.
    *   Alternatively, use a database transaction with a write lock (e.g., `SELECT ... FOR UPDATE` via JPA's `@Lock(LockModeType.PESSIMISTIC_WRITE)`) when querying reviews and updating the submission's status.

---

## 6. Proposed REST API Endpoints

### 6.1 Assignment Endpoints (Instructor Role)
- **POST** `/api/v1/courses/{courseId}/assignments`
  - *Payload:* `{ "title": "Math Homework 1", "description": "Solve Chapter 2", "maxScore": 100.0, "dueDate": "2026-07-15T23:59:59" }`
  - *Response:* `ApiResponse<Assignment>`

### 6.2 Submission Endpoints (Student Role)
- **POST** `/api/v1/assignments/{assignmentId}/submissions`
  - *Payload:* `{ "content": "https://filehost.com/my-solution.pdf" }`
  - *Response:* `ApiResponse<Submission>` (Automatically triggers the random peer review assignment)

### 6.3 Peer Review Endpoints (Student Role)
- **GET** `/api/v1/peer-reviews/pending`
  - *Description:* Retrieve the list of pending peer reviews assigned to the authenticated student.
  - *Response:* `ApiResponse<List<PeerReview>>`
- **POST** `/api/v1/peer-reviews/{reviewId}/submit`
  - *Payload:* `{ "score": 85.0, "feedback": "Great work on the calculations, but missed checking units." }`
  - *Response:* `ApiResponse<Void>`
