package com.assessment.waitlist.service;

import com.assessment.waitlist.model.CourseOfferingSnapshot;
import com.assessment.waitlist.model.EnrollRequest;
import com.assessment.waitlist.model.EnrollmentResult;

/**
 * Core service boundary for single-offering enrollment, drop, and waitlist promotion.
 */
public interface CourseRegistrationService {

    EnrollmentResult enroll(EnrollRequest request);

    EnrollmentResult drop(String learnerId);

    CourseOfferingSnapshot getSnapshot();
}
