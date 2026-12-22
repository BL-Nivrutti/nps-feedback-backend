package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SurveyFormRepository extends JpaRepository<SurveyForm, Long> {

    List<SurveyForm> findAllByOrderByFormIdDesc();

    List<SurveyForm> findByCoeIdOrderByFormIdDesc(Long coeId);

    boolean existsByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterId(
            Long coeId, Long labTypeId, Long academicYearId, Long semesterId);

    Optional<SurveyForm> findByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdAndStatus(
            Long coeId, Long labTypeId, Long academicYearId, Long semesterId, FormStatus status);

    List<SurveyForm> findAllByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdAndStatus(
            Long coeId, Long labTypeId, Long academicYearId, Long semesterId, FormStatus status);

    List<SurveyForm> findByCoeIdAndLabTypeIdAndAcademicYearIdAndSemesterIdOrderByVersionDesc(
            Long coeId, Long labTypeId, Long academicYearId, Long semesterId);

    @Query("""
            SELECT COALESCE(MAX(f.version), 0) FROM SurveyForm f
            WHERE f.coeId = :coeId
              AND f.labTypeId = :labTypeId
              AND f.academicYearId = :academicYearId
              AND f.semesterId = :semesterId
            """)
    int findMaxVersionByScope(
            @Param("coeId") Long coeId,
            @Param("labTypeId") Long labTypeId,
            @Param("academicYearId") Long academicYearId,
            @Param("semesterId") Long semesterId);
}
