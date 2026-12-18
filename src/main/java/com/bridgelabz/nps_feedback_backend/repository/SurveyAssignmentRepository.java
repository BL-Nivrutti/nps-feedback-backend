package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignment;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignmentId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
public interface SurveyAssignmentRepository extends JpaRepository<SurveyAssignment, SurveyAssignmentId> {

    List<SurveyAssignment> findByIdFormIdOrderByIdLabIdAsc(Long formId);

    boolean existsByIdFormIdAndIdLabId(Long formId, Long labId);

    void deleteByIdFormIdAndIdLabId(Long formId, Long labId);

    long countByIdFormId(Long formId);

    @Query("""
            SELECT sa FROM SurveyAssignment sa
            JOIN sa.form f
            WHERE sa.id.labId IN :labIds
              AND f.status = com.bridgelabz.nps_feedback_backend.enums.FormStatus.ACTIVE
              AND f.coeId = :coeId
              AND f.labTypeId = :labTypeId
              AND f.academicYearId = :academicYearId
              AND f.semesterId = :semesterId
              AND f.formId <> :excludeFormId
            """)
    List<SurveyAssignment> findConflictingActiveAssignments(
            @Param("labIds") Collection<Long> labIds,
            @Param("coeId") Long coeId,
            @Param("labTypeId") Long labTypeId,
            @Param("academicYearId") Long academicYearId,
            @Param("semesterId") Long semesterId,
            @Param("excludeFormId") Long excludeFormId);

    @Query("""
            SELECT DISTINCT sa.id.labId FROM SurveyAssignment sa
            JOIN sa.form f
            WHERE f.status = com.bridgelabz.nps_feedback_backend.enums.FormStatus.ACTIVE
              AND f.coeId = :coeId
              AND f.labTypeId = :labTypeId
              AND f.academicYearId = :academicYearId
              AND f.semesterId = :semesterId
            """)
    Set<Long> findAssignedLabIdsForActiveFormInScope(
            @Param("coeId") Long coeId,
            @Param("labTypeId") Long labTypeId,
            @Param("academicYearId") Long academicYearId,
            @Param("semesterId") Long semesterId);
}
