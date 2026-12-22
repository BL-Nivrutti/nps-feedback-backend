package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository extends JpaRepository<Question, Long> {

	@Query("""
		SELECT DISTINCT q FROM Question q
		LEFT JOIN FETCH q.options
		WHERE q.questionId = :questionId
		""")
	Optional<Question> findByIdWithOptions(@Param("questionId") Long questionId);

	@Query("""
		SELECT q FROM Question q
		JOIN FETCH q.bank b
		WHERE q.questionId IN :questionIds
		""")
	List<Question> findAllByIdWithBank(@Param("questionIds") Collection<Long> questionIds);

	@Query("""
		SELECT DISTINCT q FROM Question q
		LEFT JOIN FETCH q.options
		WHERE q.questionId IN :questionIds
		""")
	List<Question> findAllByQuestionIdInWithOptions(@Param("questionIds") Collection<Long> questionIds);

	@Query("""
		SELECT DISTINCT q FROM Question q
		LEFT JOIN FETCH q.options
		WHERE q.bank.bankId = :bankId
		  AND (:includeArchived = true OR q.archived = false)
		  AND (:type IS NULL OR q.type = :type)
		  AND (:nps IS NULL OR q.nps = :nps)
		  AND (:search IS NULL
		       OR LOWER(q.text) LIKE LOWER(CONCAT('%', :search, '%')) ESCAPE '!'
		       OR LOWER(q.code) LIKE LOWER(CONCAT('%', :search, '%')) ESCAPE '!')
		ORDER BY q.questionId ASC
		""")
	List<Question> findByBankFiltered(
		@Param("bankId") Long bankId,
		@Param("type") QuestionType type,
		@Param("nps") Boolean nps,
		@Param("search") String search,
		@Param("includeArchived") boolean includeArchived
	);

	@Query("""
		SELECT DISTINCT q FROM Question q
		JOIN FETCH q.bank b
		LEFT JOIN FETCH q.options
		WHERE (:includeArchived = true OR (q.archived = false AND b.archived = false))
		  AND (:bankId IS NULL OR b.bankId = :bankId)
		  AND (:isSuperAdmin = true OR b.coeId IS NULL OR b.coeId = :userCoeId)
		  AND (:type IS NULL OR q.type = :type)
		  AND (:nps IS NULL OR q.nps = :nps)
		  AND (:search IS NULL
		       OR LOWER(q.text) LIKE LOWER(CONCAT('%', :search, '%')) ESCAPE '!'
		       OR LOWER(q.code) LIKE LOWER(CONCAT('%', :search, '%')) ESCAPE '!')
		ORDER BY b.bankId ASC, q.questionId ASC
		""")
	List<Question> searchVisibleQuestions(
		@Param("isSuperAdmin") boolean isSuperAdmin,
		@Param("userCoeId") Long userCoeId,
		@Param("bankId") Long bankId,
		@Param("type") QuestionType type,
		@Param("nps") Boolean nps,
		@Param("search") String search,
		@Param("includeArchived") boolean includeArchived
	);

	boolean existsByBankBankIdAndCodeIgnoreCase(Long bankId, String code);

	boolean existsByBankBankIdAndCodeIgnoreCaseAndQuestionIdNot(Long bankId, String code, Long questionId);

	@Query("SELECT LOWER(q.code) FROM Question q WHERE q.bank.bankId = :bankId")
	List<String> findLowercaseCodesByBankId(@Param("bankId") Long bankId);

	long countByBankBankIdAndArchivedFalse(Long bankId);

	@Query("""
		SELECT q.bank.bankId, COUNT(q)
		FROM Question q
		WHERE q.bank.bankId IN :bankIds
		  AND q.archived = false
		GROUP BY q.bank.bankId
		""")
	List<Object[]> countActiveByBankIds(@Param("bankIds") Collection<Long> bankIds);
}
