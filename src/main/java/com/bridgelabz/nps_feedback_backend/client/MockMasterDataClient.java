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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


@Service
@ConditionalOnProperty(name = "app.master-data.mode", havingValue = "mock", matchIfMissing = true)
@Slf4j
public class MockMasterDataClient extends AbstractMasterDataClient {

    private static final String MOCK_DATA_PATH = "mock/master-data.json";

    private record ScopeKey(Long coeId, Long labTypeId, Long academicYearId, Long semesterId) {}

    private final MasterDataSnapshot snapshot;
    private final Map<Long, LabDto> labsById;
    private final Map<Long, List<MentorDto>> mentorsByLabId;
    private final Map<Long, List<LearnerDto>> learnersByLabId;
    private final Map<ScopeKey, List<LabDto>> labsByFullScope;

    public MockMasterDataClient(ObjectMapper objectMapper) {
        this.snapshot = loadSnapshot(objectMapper);
        this.labsById = buildLabsById(snapshot.labs());
        this.mentorsByLabId = buildMentorsByLabId(snapshot.mentors());
        this.learnersByLabId = buildLearnersByLabId(snapshot.learners());
        this.labsByFullScope = buildLabsByFullScope(snapshot.labs());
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
    public List<MentorDto> getMentorsByLab(Long labId) {
        if (labId == null) {
            return List.of();
        }
        return mentorsByLabId.getOrDefault(labId, List.of());
    }

    @Override
    public List<LearnerDto> getLearnersByLab(Long labId) {
        if (labId == null) {
            return List.of();
        }
        return learnersByLabId.getOrDefault(labId, List.of());
    }

    @Override
    public List<LabDto> getLabsByScope(Long coeId, Long labTypeId, Long academicYearId, Long semesterId) {
        if (coeId != null && labTypeId != null && academicYearId != null && semesterId != null) {
            return labsByFullScope.getOrDefault(new ScopeKey(coeId, labTypeId, academicYearId, semesterId), List.of());
        }
        return super.getLabsByScope(coeId, labTypeId, academicYearId, semesterId);
    }

    @Override
    public Optional<LabDto> getLabById(Long labId) {
        if (labId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(labsById.get(labId));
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

    private static Map<Long, LabDto> buildLabsById(List<LabDto> labs) {
        Map<Long, LabDto> index = new HashMap<>(labs.size() * 2);
        for (LabDto lab : labs) {
            index.put(lab.labId(), lab);
        }
        return Collections.unmodifiableMap(index);
    }

    private static Map<Long, List<MentorDto>> buildMentorsByLabId(List<MentorDto> mentors) {
        Map<Long, List<MentorDto>> index = new HashMap<>();
        for (MentorDto mentor : mentors) {
            for (Long labId : mentor.labIds()) {
                index.computeIfAbsent(labId, k -> new ArrayList<>(1)).add(mentor);
            }
        }
        index.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(index);
    }

    private static Map<Long, List<LearnerDto>> buildLearnersByLabId(List<LearnerDto> learners) {
        Map<Long, List<LearnerDto>> index = new HashMap<>();
        for (LearnerDto learner : learners) {
            index.computeIfAbsent(learner.labId(), k -> new ArrayList<>(8)).add(learner);
        }
        index.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(index);
    }

    private static Map<ScopeKey, List<LabDto>> buildLabsByFullScope(List<LabDto> labs) {
        Map<ScopeKey, List<LabDto>> index = new HashMap<>(512);
        for (LabDto lab : labs) {
            ScopeKey key = new ScopeKey(lab.coeId(), lab.labTypeId(), lab.academicYearId(), lab.semesterId());
            index.computeIfAbsent(key, k -> new ArrayList<>(20)).add(lab);
        }
        index.replaceAll((k, v) -> Collections.unmodifiableList(v));
        return Collections.unmodifiableMap(index);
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
