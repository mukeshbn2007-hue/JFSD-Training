package com.sist.review.dto;

import com.sist.review.model.Submission;
import com.sist.review.model.SubmissionStatus;

import java.time.Instant;

public record SubmissionResponse(
        String id,
        String title,
        String description,
        String contributorId,
        String contributorName,
        SubmissionStatus status,
        int resubmissionCount,
        int resubmissionsRemaining,
        String reviewComment,
        String reviewedBy,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt) {

    public static SubmissionResponse from(Submission s, int maxResubmissions) {
        return new SubmissionResponse(
                s.getId(), s.getTitle(), s.getDescription(),
                s.getContributorId(), s.getContributorName(),
                s.getStatus(), s.getResubmissionCount(),
                Math.max(0, maxResubmissions - s.getResubmissionCount()),
                s.getReviewComment(), s.getReviewedBy(), s.getReviewedAt(),
                s.getCreatedAt(), s.getUpdatedAt());
    }
}
