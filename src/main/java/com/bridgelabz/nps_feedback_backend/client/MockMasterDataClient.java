package com.bridgelabz.nps_feedback_backend.client;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.AcademicYearDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.CoeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabTypeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.MasterDataSnapshot;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.SemesterDto;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;

@Service
@ConditionalOnProperty(name = "app.master-data.mode", havingValue = "mock", matchIfMissing = true)
@Slf4j
public class MockMasterDataClient implements MasterDataClient {

    private static final String MOCK_DATA_PATH = "mock/master-data.json";

    private final MasterDataSnapshot snapshot;

    public MockMasterDataClient(ObjectMapper objectMapper) {
        this.snapshot = loadSnapshot(objectMapper);
        log.info("Loaded mock master data: {} CoEs, {} labTypes, {} academicYears, {} semesters, {} labs",
                snapshot.coes().size(),
                snapshot.labTypes().size(),
                snapshot.academicYears().size(),
                snapshot.semesters().size(),
                snapshot.labs().size());
    }

    @Override
    public List<CoeDto> getCoes() {
        return snapshot.coes();
    }

    @Override
    public List<LabTypeDto> getLabTypes() {
        return snapshot.labTypes();
    }

    @Override
    public List<AcademicYearDto> getAcademicYears() {
        return snapshot.academicYears();
    }

    @Override
    public List<SemesterDto> getSemesters() {
        return snapshot.semesters();
    }

    @Override
    public List<LabDto> getLabsByScope(Long coeId, Long labTypeId, Long academicYearId, Long semesterId) {
        return snapshot.labs().stream()
                .filter(lab -> coeId == null || lab.coeId().equals(coeId))
                .filter(lab -> labTypeId == null || lab.labTypeId().equals(labTypeId))
                .filter(lab -> academicYearId == null || lab.academicYearId().equals(academicYearId))
                .filter(lab -> semesterId == null || lab.semesterId().equals(semesterId))
                .toList();
    }

    @Override
    public Optional<LabDto> getLabById(Long labId) {
        if (labId == null) {
            return Optional.empty();
        }
        return snapshot.labs().stream()
                .filter(lab -> lab.labId().equals(labId))
                .findFirst();
    }

    @Override
    public boolean existsScopeEntities(Long coeId, Long labTypeId, Long academicYearId, Long semesterId) {
        boolean coeExists = snapshot.coes().stream().anyMatch(c -> c.coeId().equals(coeId));
        boolean labTypeExists = snapshot.labTypes().stream().anyMatch(t -> t.labTypeId().equals(labTypeId));
        boolean ayExists = snapshot.academicYears().stream().anyMatch(y -> y.academicYearId().equals(academicYearId));
        boolean semExists = snapshot.semesters().stream().anyMatch(s -> s.semesterId().equals(semesterId));
        return coeExists && labTypeExists && ayExists && semExists;
    }

    private MasterDataSnapshot loadSnapshot(ObjectMapper objectMapper) {
        ClassPathResource resource = new ClassPathResource(MOCK_DATA_PATH);
        try (InputStream is = resource.getInputStream()) {
            return objectMapper.readValue(is, MasterDataSnapshot.class);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load mock master data from " + MOCK_DATA_PATH, ex);
        }
    }
}
