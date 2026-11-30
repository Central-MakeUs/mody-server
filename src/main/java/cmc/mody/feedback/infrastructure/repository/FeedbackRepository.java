package cmc.mody.feedback.infrastructure.repository;

import cmc.mody.feedback.domain.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
}
