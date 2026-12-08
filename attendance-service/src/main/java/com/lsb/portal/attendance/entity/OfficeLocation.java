package com.lsb.portal.attendance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// An office where people may scan: a point and a radius in metres (bizweb Organization lat/lng/range).
// A scan is accepted inside ANY active location.
@Entity
@Table(name = "office_location")
@Getter
@Setter
@NoArgsConstructor
public class OfficeLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    private double latitude;
    private double longitude;
    private double radiusMeters;

    private boolean active = true;
}
