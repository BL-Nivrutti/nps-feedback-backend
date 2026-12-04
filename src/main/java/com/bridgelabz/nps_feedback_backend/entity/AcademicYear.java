package com.bridgelabz.nps_feedback_backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "academic_year")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcademicYear {

    @Id
    @Column(name = "academic_year_id", nullable = false)
    private Long academicYearId;

    @Column(name = "label", nullable = false, unique = true, length = 20)
    private String label;

    @Column(name = "enrolment_year")
    private Short enrolmentYear;
}
