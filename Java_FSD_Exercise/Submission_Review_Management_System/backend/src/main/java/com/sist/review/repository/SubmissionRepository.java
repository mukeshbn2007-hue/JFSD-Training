package com.sist.review.repository;

import com.sist.review.model.Submission;
import com.sist.review.model.SubmissionStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface SubmissionRepository extends MongoRepository<Submission, String> {
    List<Submission> findByContributorIdOrderByUpdatedAtDesc(String contributorId);

    List<Submission> findAllByOrderByUpdatedAtDesc();

    List<Submission> findByStatusOrderByUpdatedAtDesc(SubmissionStatus status);
}
