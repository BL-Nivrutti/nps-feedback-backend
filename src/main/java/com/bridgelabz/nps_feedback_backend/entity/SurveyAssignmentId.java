package com.bridgelabz.nps_feedback_backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class SurveyAssignmentId implements Serializable {

    @Column(name = "form_id", nullable = false)
    private Long formId;

    @Column(name = "lab_id", nullable = false)
    private Long labId;
}
