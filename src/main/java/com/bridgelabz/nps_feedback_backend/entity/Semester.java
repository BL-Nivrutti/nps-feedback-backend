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
@Table(name = "semester")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Semester {

    @Id
    @Column(name = "semester_id", nullable = false)
    private Long semesterId;

    @Column(name = "semester_no", nullable = false, unique = true)
    private Short semesterNo;

    @Column(name = "name", nullable = false, length = 50)
    private String name;
}
