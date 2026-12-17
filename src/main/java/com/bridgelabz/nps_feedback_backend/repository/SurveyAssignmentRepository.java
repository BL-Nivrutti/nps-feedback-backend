package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignment;
import com.bridgelabz.nps_feedback_backend.entity.SurveyAssignmentId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SurveyAssignmentRepository extends JpaRepository<SurveyAssignment, SurveyAssignmentId> {

    List<SurveyAssignment> findByIdFormIdOrderByIdLabIdAsc(Long formId);

    boolean existsByIdFormIdAndIdLabId(Long formId, Long labId);

    void deleteByIdFormIdAndIdLabId(Long formId, Long labId);

    long countByIdFormId(Long formId);
}
