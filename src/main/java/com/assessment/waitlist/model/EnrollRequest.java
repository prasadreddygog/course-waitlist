package com.assessment.waitlist.model;

import java.util.Set;

/**
 * Request payload to enroll a learner into the course offering.
 */
public record EnrollRequest(
        String learnerId,
        Set<String> completedPrerequisites
) {
}
