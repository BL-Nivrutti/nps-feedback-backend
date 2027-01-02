package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.SurveyInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SurveyInvitationRepository extends JpaRepository<SurveyInvitation, Long> {

    List<SurveyInvitation> findByWaveWaveIdAndLabIdOrderByInvitationIdAsc(Long waveId, Long labId);

    List<SurveyInvitation> findByWaveWaveIdOrderByInvitationIdAsc(Long waveId);

    Optional<SurveyInvitation> findByWaveWaveIdAndLearnerId(Long waveId, String learnerId);

    Optional<SurveyInvitation> findByToken(String token);

    Optional<SurveyInvitation> findByTokenHash(String tokenHash);

    boolean existsByToken(String token);

    boolean existsByTokenHash(String tokenHash);
}
