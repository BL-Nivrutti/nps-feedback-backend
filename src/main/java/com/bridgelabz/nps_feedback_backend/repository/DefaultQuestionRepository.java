package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.DefaultQuestion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Repository for {@link DefaultQuestion} templates seeded into newly created question banks.
 */
public interface DefaultQuestionRepository extends JpaRepository<DefaultQuestion, Long> {

	@Query("""
		SELECT DISTINCT dq
		FROM DefaultQuestion dq
		LEFT JOIN FETCH dq.options
		WHERE dq.active = true
		ORDER BY dq.sortOrder ASC, dq.defaultQuestionId ASC
		""")
	List<DefaultQuestion> findAllActiveWithOptions();
}
