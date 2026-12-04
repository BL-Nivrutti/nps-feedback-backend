package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access for {@link Question}.
 */
public interface QuestionRepository extends JpaRepository<Question, Long> {

	@Query("""
		SELECT DISTINCT q FROM Question q
		LEFT JOIN FETCH q.options
		WHERE q.questionId = :questionId
		""")
	Optional<Question> findByIdWithOptions(@Param("questionId") Long questionId);

	@Query("""
		SELECT DISTINCT q FROM Question q
		LEFT JOIN FETCH q.options
		WHERE q.bank.bankId = :bankId
		  AND (:includeArchived = true OR q.archived = false)
		  AND (:type IS NULL OR q.type = :type)
		  AND (:nps IS NULL OR q.nps = :nps)
		  AND (:search IS NULL
		       OR LOWER(q.text) LIKE LOWER(CONCAT('%', :search, '%'))
		       OR LOWER(q.code) LIKE LOWER(CONCAT('%', :search, '%')))
		ORDER BY q.questionId ASC
		""")
	List<Question> findByBankFiltered(
		@Param("bankId") Long bankId,
		@Param("type") QuestionType type,
		@Param("nps") Boolean nps,
		@Param("search") String search,
		@Param("includeArchived") boolean includeArchived
	);

	boolean existsByBankBankIdAndCodeIgnoreCase(Long bankId, String code);

	long countByBankBankIdAndArchivedFalse(Long bankId);
}
