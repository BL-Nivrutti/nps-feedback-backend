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
@Table(name = "coe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Coe {

    @Id
    @Column(name = "coe_id", nullable = false)
    private Long coeId;

    @Column(name = "code", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "head_name", length = 150)
    private String headName;

    @Column(name = "head_email", length = 255)
    private String headEmail;
}
