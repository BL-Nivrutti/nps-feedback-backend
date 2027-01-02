package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.AcademicYearDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.CoeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabTypeDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LearnerDto;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.SemesterDto;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/master-data")
@RequiredArgsConstructor
@Tag(name = "Master Data", description = "Read-only master data endpoints (backed by mock JSON or external API)")
public class MasterDataController {

    private final MasterDataClient masterDataClient;
    private final CoeScopeGuard coeScopeGuard;

    @GetMapping("/coes")
    @Operation(summary = "List CoEs", description = "Returns all CoEs for SUPER_ADMIN and SURVEY_ADMIN, or only own CoE for COE_ADMIN.")
    public ResponseEntity<CommonDto<List<CoeDto>>> getCoes() {
        // Super Admin needs the CoE list to assign administrator accounts.
        Long effectiveCoeId = coeScopeGuard.isSuperAdmin() ? null : coeScopeGuard.resolveEffectiveCoeId(null);
        List<CoeDto> coes = masterDataClient.getCoes().stream()
                .filter(c -> effectiveCoeId == null || c.coeId().equals(effectiveCoeId))
                .toList();
        return ResponseEntity.ok(CommonDto.success("CoEs fetched successfully", coes));
    }

    @GetMapping("/lab-types")
    @Operation(summary = "List lab types", description = "Returns common lab types shared across all CoEs (SURVEY_ADMIN or COE_ADMIN).")
    public ResponseEntity<CommonDto<List<LabTypeDto>>> getLabTypes() {
        coeScopeGuard.resolveEffectiveCoeId(null);
        return ResponseEntity.ok(CommonDto.success("Lab types fetched successfully", masterDataClient.getLabTypes()));
    }

    @GetMapping("/academic-years")
    @Operation(summary = "List academic years", description = "Returns common academic years shared across all CoEs (SURVEY_ADMIN or COE_ADMIN).")
    public ResponseEntity<CommonDto<List<AcademicYearDto>>> getAcademicYears() {
        coeScopeGuard.resolveEffectiveCoeId(null);
        return ResponseEntity.ok(CommonDto.success("Academic years fetched successfully", masterDataClient.getAcademicYears()));
    }

    @GetMapping("/semesters")
    @Operation(summary = "List semesters", description = "Returns common semesters shared across all CoEs (SURVEY_ADMIN or COE_ADMIN).")
    public ResponseEntity<CommonDto<List<SemesterDto>>> getSemesters() {
        coeScopeGuard.resolveEffectiveCoeId(null);
        return ResponseEntity.ok(CommonDto.success("Semesters fetched successfully", masterDataClient.getSemesters()));
    }

    @GetMapping("/labs")
    @Operation(summary = "List labs by scope", description = "Filters labs by CoE, lab type, academic year, and semester (CoE-scoped for COE_ADMIN; global for SURVEY_ADMIN; SUPER_ADMIN is denied).")
    public ResponseEntity<CommonDto<List<LabDto>>> getLabs(
            @RequestParam(required = false) Long coeId,
            @RequestParam(required = false) Long labTypeId,
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(required = false) Long semesterId) {
        Long effectiveCoeId = coeScopeGuard.resolveEffectiveCoeId(coeId);
        List<LabDto> labs = masterDataClient.getLabsByScope(effectiveCoeId, labTypeId, academicYearId, semesterId);
        return ResponseEntity.ok(CommonDto.success("Labs fetched successfully", labs));
    }

    @GetMapping("/labs/{labId}/learners")
    @Operation(
            summary = "List learners by lab",
            description = "Returns individual student roster (learnerId, name, email) for a lab (CoE-scoped for COE_ADMIN; global for SURVEY_ADMIN; SUPER_ADMIN is denied).")
    public ResponseEntity<CommonDto<List<LearnerDto>>> getLearnersByLab(@PathVariable Long labId) {
        coeScopeGuard.resolveEffectiveCoeId(null);
        LabDto lab = masterDataClient.getLabById(labId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab not found with id: " + labId));
        coeScopeGuard.assertCanAccessCoe(lab.coeId());
        return ResponseEntity.ok(CommonDto.success(
                "Learners fetched successfully",
                masterDataClient.getLearnersByLab(labId)));
    }
}
