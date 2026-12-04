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
@Table(name = "lab_type")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabType {

    @Id
    @Column(name = "lab_type_id", nullable = false)
    private Long labTypeId;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;
}
