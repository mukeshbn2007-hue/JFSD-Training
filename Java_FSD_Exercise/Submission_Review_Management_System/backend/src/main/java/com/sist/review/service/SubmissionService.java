package com.sist.review.service;

import com.sist.review.dto.ReviewRequest;
import com.sist.review.dto.SubmissionRequest;
import com.sist.review.dto.SubmissionResponse;
import com.sist.review.exception.ApiException;
import com.sist.review.model.Submission;
import com.sist.review.model.SubmissionStatus;
import com.sist.review.model.User;
import com.sist.review.repository.SubmissionRepository;
import com.sist.review.repository.UserRepository;
import com.sist.review.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class SubmissionService {

    private final SubmissionRepository submissions;
    private final UserRepository users;
    private final MongoTemplate mongo;
    private final int maxResubmissions;

    public SubmissionService(SubmissionRepository submissions, UserRepository users, MongoTemplate mongo,
                             @Value("${app.submission.max-resubmissions:2}") int maxResubmissions) {
        this.submissions = submissions;
        this.users = users;
        this.mongo = mongo;
        this.maxResubmissions = maxResubmissions;
    }

    // ---------------------------------------------------------------- contributor

    public SubmissionResponse create(AuthenticatedUser caller, SubmissionRequest req) {
        User contributor = users.findById(caller.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
        Submission s = new Submission();
        s.setTitle(req.title().trim());
        s.setDescription(req.description().trim());
        s.setContributorId(contributor.getId());
        s.setContributorName(contributor.getName());
        s.setStatus(SubmissionStatus.PENDING);
        s.setResubmissionCount(0);
        return toResponse(submissions.save(s));
    }

    public List<SubmissionResponse> listMine(AuthenticatedUser caller) {
        return submissions.findByContributorIdOrderByUpdatedAtDesc(caller.id()).stream().map(this::toResponse).toList();
    }

    /**
     * Resubmit an entry. The limit is enforced inside a single atomic findAndModify whose filter
     * contains "resubmissionCount &lt; max", so two concurrent requests can never push the count past the limit.
     */
    public SubmissionResponse resubmit(AuthenticatedUser caller, String id, SubmissionRequest req) {
        Query query = new Query(new Criteria().andOperator(
                Criteria.where("_id").is(id),
                Criteria.where("contributorId").is(caller.id()),
                Criteria.where("status").in(SubmissionStatus.PENDING, SubmissionStatus.REJECTED),
                Criteria.where("resubmissionCount").lt(maxResubmissions)));
        Instant now = Instant.now();
        Update update = new Update()
                .set("title", req.title().trim())
                .set("description", req.description().trim())
                .set("status", SubmissionStatus.PENDING)
                .set("updatedAt", now)
                .unset("reviewComment")
                .unset("reviewedBy")
                .unset("reviewedAt")
                .inc("resubmissionCount", 1);

        Submission updated = mongo.findAndModify(query, update, FindAndModifyOptions.options().returnNew(true), Submission.class);
        if (updated != null) {
            return toResponse(updated);
        }

        // Nothing matched: work out exactly why so the caller gets a precise error.
        Submission existing = submissions.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Submission not found"));
        if (!existing.getContributorId().equals(caller.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only resubmit your own entries");
        }
        if (existing.getStatus() == SubmissionStatus.APPROVED) {
            throw new ApiException(HttpStatus.CONFLICT, "An approved entry cannot be resubmitted");
        }
        throw new ApiException(HttpStatus.CONFLICT,
                "Resubmission limit reached: an entry can be resubmitted at most " + maxResubmissions + " times");
    }

    // ---------------------------------------------------------------- reviewer

    public List<SubmissionResponse> listAll(SubmissionStatus status) {
        List<Submission> list = status == null
                ? submissions.findAllByOrderByUpdatedAtDesc()
                : submissions.findByStatusOrderByUpdatedAtDesc(status);
        return list.stream().map(this::toResponse).toList();
    }

    public SubmissionResponse review(AuthenticatedUser caller, String id, ReviewRequest req) {
        if (req.decision() != SubmissionStatus.APPROVED && req.decision() != SubmissionStatus.REJECTED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "decision must be APPROVED or REJECTED");
        }
        User reviewer = users.findById(caller.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User no longer exists"));

        Query query = new Query(new Criteria().andOperator(
                Criteria.where("_id").is(id),
                Criteria.where("status").is(SubmissionStatus.PENDING)));
        Instant now = Instant.now();
        Update update = new Update()
                .set("status", req.decision())
                .set("reviewComment", req.comment() == null ? null : req.comment().trim())
                .set("reviewedBy", reviewer.getName())
                .set("reviewedAt", now)
                .set("updatedAt", now);

        Submission updated = mongo.findAndModify(query, update, FindAndModifyOptions.options().returnNew(true), Submission.class);
        if (updated != null) {
            return toResponse(updated);
        }
        Submission existing = submissions.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Submission not found"));
        throw new ApiException(HttpStatus.CONFLICT, "Submission has already been " + existing.getStatus().name().toLowerCase());
    }

    // ---------------------------------------------------------------- shared

    public SubmissionResponse get(AuthenticatedUser caller, String id) {
        Submission s = submissions.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Submission not found"));
        boolean reviewer = caller.role() == com.sist.review.model.Role.REVIEWER;
        if (!reviewer && !s.getContributorId().equals(caller.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only view your own entries");
        }
        return toResponse(s);
    }

    private SubmissionResponse toResponse(Submission s) {
        return SubmissionResponse.from(s, maxResubmissions);
    }
}
