package com.bridgelabz.nps_feedback_backend.client;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LearnerDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.MentorDto;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.AcademicYearDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.CoeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabTypeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.SemesterDto;

import java.util.List;
import java.util.Optional;

public interface MasterDataClient {

    List<CoeDto> getCoes();

    List<LabTypeDto> getLabTypes();

    List<AcademicYearDto> getAcademicYears();

    List<SemesterDto> getSemesters();

    List<LabDto> getLabsByScope(Long coeId, Long labTypeId, Long academicYearId, Long semesterId);

    List<MentorDto> getMentorsByLab(Long labId);

    List<LearnerDto> getLearnersByLab(Long labId);

    Optional<LabDto> getLabById(Long labId);

    boolean existsScopeEntities(Long coeId, Long labTypeId, Long academicYearId, Long semesterId);
}
