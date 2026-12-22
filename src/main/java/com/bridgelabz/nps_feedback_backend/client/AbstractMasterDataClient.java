package com.bridgelabz.nps_feedback_backend.client;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LearnerDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.MentorDto;
import java.util.List;
import java.util.Optional;

abstract class AbstractMasterDataClient implements MasterDataClient {
    protected abstract List<LabDto> labs();
    protected abstract List<MentorDto> mentors();
    protected abstract List<LearnerDto> learners();

    @Override
    public List<MentorDto> getMentorsByLab(Long labId) {
        if (labId == null) return List.of();
        return mentors().stream().filter(m -> m.labIds().contains(labId)).toList();
    }

    @Override
    public List<LearnerDto> getLearnersByLab(Long labId) {
        if (labId == null) return List.of();
        return learners().stream().filter(l -> labId.equals(l.labId())).toList();
    }

    @Override
    public List<LabDto> getLabsByScope(Long coeId, Long labTypeId, Long academicYearId, Long semesterId) {
        return labs().stream()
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
        return labs().stream()
                .filter(lab -> lab.labId().equals(labId))
                .findFirst();
    }

    @Override
    public boolean existsScopeEntities(Long coeId, Long labTypeId, Long academicYearId, Long semesterId) {
        boolean coeExists = getCoes().stream().anyMatch(c -> c.coeId().equals(coeId));
        boolean labTypeExists = getLabTypes().stream().anyMatch(t -> t.labTypeId().equals(labTypeId));
        boolean ayExists = getAcademicYears().stream().anyMatch(y -> y.academicYearId().equals(academicYearId));
        boolean semExists = getSemesters().stream().anyMatch(s -> s.semesterId().equals(semesterId));
        return coeExists && labTypeExists && ayExists && semExists;
    }
}
