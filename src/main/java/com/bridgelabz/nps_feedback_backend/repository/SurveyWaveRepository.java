package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.SurveyWave;
import com.bridgelabz.nps_feedback_backend.enums.WaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface SurveyWaveRepository extends JpaRepository<SurveyWave, Long> {

    List<SurveyWave> findByFormFormIdOrderByWaveNoAsc(Long formId);

    boolean existsByFormFormIdAndStatusIn(Long formId, Collection<WaveStatus> statuses);

    @Query("SELECT COALESCE(MAX(w.waveNo), 0) FROM SurveyWave w WHERE w.form.formId = :formId")
    int findMaxWaveNoByFormId(@Param("formId") Long formId);
}
