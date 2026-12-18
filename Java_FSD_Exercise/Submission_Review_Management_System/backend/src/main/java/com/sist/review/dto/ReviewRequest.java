package com.sist.review.dto;

import com.sist.review.model.SubmissionStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** decision must be APPROVED or REJECTED. */
public record ReviewRequest(
        @NotNull SubmissionStatus decision,
        @Size(max = 1000) String comment) {
}
