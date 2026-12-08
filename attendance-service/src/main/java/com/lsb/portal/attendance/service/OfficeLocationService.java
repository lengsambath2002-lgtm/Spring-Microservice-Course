package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.OfficeLocationRequest;
import com.lsb.portal.attendance.entity.OfficeLocation;
import com.lsb.portal.attendance.exception.ConflictException;
import com.lsb.portal.attendance.exception.NotFoundException;
import com.lsb.portal.attendance.repository.OfficeLocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class OfficeLocationService {

    private final OfficeLocationRepository repository;

    // The nearest active office and how far away it is
    public record Nearest(OfficeLocation location, double distanceMeters) {
    }

    @Transactional(readOnly = true)
    public List<OfficeLocation> list() {
        return repository.findAllByOrderByName();
    }

    @Transactional
    public OfficeLocation create(OfficeLocationRequest r) {
        if (repository.existsByNameIgnoreCase(r.name().trim())) {
            throw new ConflictException("A location named '" + r.name().trim() + "' already exists");
        }
        OfficeLocation l = new OfficeLocation();
        apply(l, r);
        return repository.save(l);
    }

    @Transactional
    public OfficeLocation update(Long id, OfficeLocationRequest r) {
        OfficeLocation l = get(id);
        if (!l.getName().equalsIgnoreCase(r.name().trim()) && repository.existsByNameIgnoreCase(r.name().trim())) {
            throw new ConflictException("A location named '" + r.name().trim() + "' already exists");
        }
        apply(l, r);
        return l;
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id));
    }

    private OfficeLocation get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Location " + id + " not found"));
    }

    private static void apply(OfficeLocation l, OfficeLocationRequest r) {
        l.setName(r.name().trim());
        l.setLatitude(r.latitude());
        l.setLongitude(r.longitude());
        l.setRadiusMeters(r.radiusMeters());
        l.setActive(r.active() == null || r.active());
    }

    @Transactional(readOnly = true)
    public Optional<Nearest> nearest(double latitude, double longitude) {
        return repository.findByActiveTrue().stream()
                .map(l -> new Nearest(l, Geo.distanceMeters(l.getLatitude(), l.getLongitude(), latitude, longitude)))
                .min(Comparator.comparingDouble(Nearest::distanceMeters));
    }
}
