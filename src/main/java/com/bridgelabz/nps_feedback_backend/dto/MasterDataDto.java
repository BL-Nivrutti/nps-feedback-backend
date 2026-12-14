package com.bridgelabz.nps_feedback_backend.dto;

import java.util.List;

public final class MasterDataDto {

    private MasterDataDto() {
    }

    public record CoeDto(Long coeId, String code, String name, String headName, String headEmail) {
    }

    public record LabTypeDto(Long labTypeId, String name) {
    }

    public record AcademicYearDto(Long academicYearId, String label, Integer enrolmentYear) {
    }

    public record SemesterDto(Long semesterId, Integer semesterNo, String name) {
    }

    public record LabDto(
            Long labId,
            String code,
            Long coeId,
            Long labTypeId,
            Long academicYearId,
            Long semesterId,
            Integer learnerCount) {
    }

    public record MasterDataSnapshot(
            List<CoeDto> coes,
            List<LabTypeDto> labTypes,
            List<AcademicYearDto> academicYears,
            List<SemesterDto> semesters,
            List<LabDto> labs) {
    }
}
