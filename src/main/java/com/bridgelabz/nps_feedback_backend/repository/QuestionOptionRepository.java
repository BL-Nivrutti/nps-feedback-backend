package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for {@link QuestionOption}.
 */
public interface QuestionOptionRepository extends JpaRepository<QuestionOption, Long> {

	List<QuestionOption> findByQuestionQuestionIdOrderBySortOrderAsc(Long questionId);
}
