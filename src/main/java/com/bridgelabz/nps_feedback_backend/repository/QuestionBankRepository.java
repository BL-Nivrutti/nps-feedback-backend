package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access for {@link QuestionBank}.
 */
public interface QuestionBankRepository extends JpaRepository<QuestionBank, Long> {

	@Query("""
		SELECT b FROM QuestionBank b
		WHERE (:includeArchived = true OR b.archived = false)
		  AND (:coeId IS NULL OR b.coeId = :coeId)
		  AND (:semesterId IS NULL OR b.semesterId = :semesterId)
		ORDER BY b.bankId ASC
		""")
	List<QuestionBank> findAllFiltered(
		@Param("coeId") Long coeId,
		@Param("semesterId") Long semesterId,
		@Param("includeArchived") boolean includeArchived
	);

	@Query("""
		SELECT b FROM QuestionBank b
		WHERE (:includeArchived = true OR b.archived = false)
		  AND (b.coeId IS NULL OR b.coeId = :userCoeId)
		  AND (:semesterId IS NULL OR b.semesterId = :semesterId)
		ORDER BY b.bankId ASC
		""")
	List<QuestionBank> findVisibleForCoe(
		@Param("userCoeId") Long userCoeId,
		@Param("semesterId") Long semesterId,
		@Param("includeArchived") boolean includeArchived
	);

	boolean existsByNameIgnoreCaseAndCoeIdAndSemesterId(String name, Long coeId, Long semesterId);
}
