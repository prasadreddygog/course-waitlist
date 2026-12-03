package com.assessment.waitlist.model;

import java.util.List;
import java.util.Set;

/**
 * Read-only snapshot of the current offering state for verification and inspection.
 */
public record CourseOfferingSnapshot(
        String offeringId,
        int capacity,
        Set<String> requiredPrerequisites,
        List<String> enrolledLearners,
        List<String> waitlistedLearners
) {
}
