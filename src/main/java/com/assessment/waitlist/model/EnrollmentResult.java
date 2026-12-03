package com.assessment.waitlist.model;

/**
 * Result of an enroll or drop attempt, including any waitlisted learner promoted on drop.
 */
public record EnrollmentResult(
        OperationStatus status,
        String learnerId,
        String promotedLearnerId,
        String message
) {
    public static EnrollmentResult of(OperationStatus status, String learnerId, String message) {
        return new EnrollmentResult(status, learnerId, null, message);
    }

    public static EnrollmentResult promoted(String droppedLearnerId, String promotedLearnerId, String message) {
        return new EnrollmentResult(OperationStatus.DROPPED_AND_PROMOTED, droppedLearnerId, promotedLearnerId, message);
    }
}
