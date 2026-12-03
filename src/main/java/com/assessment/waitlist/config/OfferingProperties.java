package com.assessment.waitlist.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Set;

/**
 * Configuration for the single bounded course offering.
 */
@ConfigurationProperties(prefix = "course.offering")
public record OfferingProperties(
        String id,
        int capacity,
        Set<String> requiredPrerequisites
) {
    public OfferingProperties {
        if (id == null || id.isBlank()) {
            id = "CS-201";
        }
        if (capacity < 0) {
            throw new IllegalArgumentException("Course capacity must be non-negative");
        }
        requiredPrerequisites = requiredPrerequisites == null ? Set.of() : Set.copyOf(requiredPrerequisites);
    }
}
