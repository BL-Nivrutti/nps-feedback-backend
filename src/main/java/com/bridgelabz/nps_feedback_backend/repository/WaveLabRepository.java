package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.WaveLab;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WaveLabRepository extends JpaRepository<WaveLab, Long> {

    List<WaveLab> findByWaveWaveIdOrderByLabIdAsc(Long waveId);

    Optional<WaveLab> findByWaveWaveIdAndLabId(Long waveId, Long labId);

    Optional<WaveLab> findByLinkToken(String linkToken);

    boolean existsByLinkToken(String linkToken);
}
