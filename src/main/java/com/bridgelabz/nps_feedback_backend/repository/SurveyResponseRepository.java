package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.SurveyResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SurveyResponseRepository extends JpaRepository<SurveyResponse, Long> {

    long countByWaveWaveIdAndLabId(Long waveId, Long labId);

    long countByWaveWaveId(Long waveId);

    List<SurveyResponse> findByWaveWaveIdOrderBySubmittedAtDesc(Long waveId);
}
