package com.assessment.waitlist.model;

/**
 * Explicit outcomes for enrollment and drop operations.
 */
public enum OperationStatus {
    ENROLLED,
    WAITLISTED,
    ALREADY_ENROLLED,
    ALREADY_WAITLISTED,
    PREREQUISITE_NOT_MET,
    DROPPED,
    DROPPED_AND_PROMOTED,
    NOT_ENROLLED,
    INVALID_REQUEST
}
