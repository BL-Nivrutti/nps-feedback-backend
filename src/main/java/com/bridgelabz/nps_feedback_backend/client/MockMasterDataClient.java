package com.bridgelabz.nps_feedback_backend.client;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LearnerDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.MentorDto;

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


@Service
@ConditionalOnProperty(name = "app.master-data.mode", havingValue = "mock", matchIfMissing = true)
@Slf4j
public class MockMasterDataClient extends AbstractMasterDataClient {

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
    protected List<LabDto> labs() {
        return snapshot.labs();
    }

    @Override
    protected List<MentorDto> mentors() {
        return snapshot.mentors();
    }

    @Override
    protected List<LearnerDto> learners() {
        return snapshot.learners();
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
