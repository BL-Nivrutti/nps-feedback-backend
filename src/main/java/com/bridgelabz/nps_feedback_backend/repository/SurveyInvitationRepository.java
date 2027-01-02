package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.SurveyInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SurveyInvitationRepository extends JpaRepository<SurveyInvitation, Long> {

    List<SurveyInvitation> findByWaveWaveIdAndLabIdOrderByInvitationIdAsc(Long waveId, Long labId);

    List<SurveyInvitation> findByWaveWaveIdOrderByInvitationIdAsc(Long waveId);

    Optional<SurveyInvitation> findByInvitationIdAndWaveWaveId(Long invitationId, Long waveId);

    Optional<SurveyInvitation> findByWaveWaveIdAndLearnerId(Long waveId, String learnerId);

    Optional<SurveyInvitation> findByToken(String token);

    Optional<SurveyInvitation> findByTokenHash(String tokenHash);

    boolean existsByToken(String token);

    boolean existsByTokenHash(String tokenHash);

    @Query("SELECT i.labId, COUNT(i), SUM(CASE WHEN i.respondedAt IS NOT NULL THEN 1 ELSE 0 END) " +
            "FROM SurveyInvitation i WHERE i.wave.waveId = :waveId GROUP BY i.labId")
    List<Object[]> countInvitationsAndRespondedGroupedByLab(@Param("waveId") Long waveId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE SurveyInvitation i SET i.token = :token, i.tokenHash = :tokenHash, " +
            "i.active = true, i.disabledAt = NULL " +
            "WHERE i.invitationId = :invitationId AND i.wave.waveId = :waveId AND i.respondedAt IS NULL")
    int regenerateTokenIfNotResponded(
            @Param("invitationId") Long invitationId,
            @Param("waveId") Long waveId,
            @Param("token") String token,
            @Param("tokenHash") String tokenHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE SurveyInvitation i SET i.active = false, i.disabledAt = :disabledAt " +
            "WHERE i.invitationId = :invitationId AND i.wave.waveId = :waveId AND i.respondedAt IS NULL")
    int disableIfNotResponded(
            @Param("invitationId") Long invitationId,
            @Param("waveId") Long waveId,
            @Param("disabledAt") Instant disabledAt);
}
