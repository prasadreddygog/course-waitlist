package com.assessment.waitlist.service;

import com.assessment.waitlist.config.OfferingProperties;
import com.assessment.waitlist.model.CourseOfferingSnapshot;
import com.assessment.waitlist.model.EnrollRequest;
import com.assessment.waitlist.model.EnrollmentResult;
import com.assessment.waitlist.model.OperationStatus;
import org.springframework.stereotype.Service;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Thread-safe in-memory implementation for the single course offering.
 */
@Service
public class InMemoryCourseRegistrationService implements CourseRegistrationService {

    private final OfferingProperties properties;
    private final PrerequisiteEvaluator prerequisiteEvaluator;
    private final ReentrantLock lock = new ReentrantLock();
    private final Set<String> enrolledLearners = new LinkedHashSet<>();
    private final Set<String> waitlistedLearners = new LinkedHashSet<>();

    public InMemoryCourseRegistrationService(
            OfferingProperties properties,
            PrerequisiteEvaluator prerequisiteEvaluator
    ) {
        this.properties = properties;
        this.prerequisiteEvaluator = prerequisiteEvaluator;
    }

    @Override
    public EnrollmentResult enroll(EnrollRequest request) {
        if (request == null || request.learnerId() == null || request.learnerId().isBlank()) {
            return EnrollmentResult.of(
                    OperationStatus.INVALID_REQUEST,
                    null,
                    "Learner ID must not be blank."
            );
        }

        String learnerId = request.learnerId().trim();

        lock.lock();
        try {
            if (enrolledLearners.contains(learnerId)) {
                return EnrollmentResult.of(
                        OperationStatus.ALREADY_ENROLLED,
                        learnerId,
                        "Learner is already enrolled in " + properties.id() + "."
                );
            }

            if (waitlistedLearners.contains(learnerId)) {
                return EnrollmentResult.of(
                        OperationStatus.ALREADY_WAITLISTED,
                        learnerId,
                        "Learner is already on the waitlist for " + properties.id() + "."
                );
            }

            prerequisiteEvaluator.updateCompletedCourses(learnerId, request.completedPrerequisites());
            if (!prerequisiteEvaluator.meetsPrerequisites(learnerId, properties.requiredPrerequisites())) {
                return EnrollmentResult.of(
                        OperationStatus.PREREQUISITE_NOT_MET,
                        learnerId,
                        "Learner does not satisfy required prerequisites for " + properties.id() + "."
                );
            }

            if (enrolledLearners.size() < properties.capacity()) {
                enrolledLearners.add(learnerId);
                return EnrollmentResult.of(
                        OperationStatus.ENROLLED,
                        learnerId,
                        "Enrolled in " + properties.id() + "."
                );
            }

            waitlistedLearners.add(learnerId);
            return EnrollmentResult.of(
                    OperationStatus.WAITLISTED,
                    learnerId,
                    "Course is full; added to waitlist for " + properties.id() + "."
            );
        } finally {
            lock.unlock();
        }
    }

    @Override
    public EnrollmentResult drop(String learnerId) {
        if (learnerId == null || learnerId.isBlank()) {
            return EnrollmentResult.of(
                    OperationStatus.INVALID_REQUEST,
                    null,
                    "Learner ID must not be blank."
            );
        }

        String normalizedLearnerId = learnerId.trim();

        lock.lock();
        try {
            if (!enrolledLearners.remove(normalizedLearnerId)) {
                return EnrollmentResult.of(
                        OperationStatus.NOT_ENROLLED,
                        normalizedLearnerId,
                        "Learner is not currently enrolled in " + properties.id() + "."
                );
            }

            String promotedLearnerId = promoteNextEligibleLearner();
            if (promotedLearnerId != null) {
                return EnrollmentResult.promoted(
                        normalizedLearnerId,
                        promotedLearnerId,
                        "Dropped " + normalizedLearnerId + " and promoted " + promotedLearnerId + " from waitlist."
                );
            }

            return EnrollmentResult.of(
                    OperationStatus.DROPPED,
                    normalizedLearnerId,
                    "Dropped " + normalizedLearnerId + " from " + properties.id() + "."
            );
        } finally {
            lock.unlock();
        }
    }

    private String promoteNextEligibleLearner() {
        if (enrolledLearners.size() >= properties.capacity()) {
            return null;
        }

        Iterator<String> iterator = waitlistedLearners.iterator();
        while (iterator.hasNext()) {
            String candidate = iterator.next();
            if (prerequisiteEvaluator.meetsPrerequisites(candidate, properties.requiredPrerequisites())) {
                iterator.remove();
                enrolledLearners.add(candidate);
                return candidate;
            }
            // Skip & Retain: leave ineligible candidate in current FIFO position and check next learner.
        }
        return null;
    }

    @Override
    public CourseOfferingSnapshot getSnapshot() {
        lock.lock();
        try {
            return new CourseOfferingSnapshot(
                    properties.id(),
                    properties.capacity(),
                    properties.requiredPrerequisites(),
                    List.copyOf(enrolledLearners),
                    List.copyOf(waitlistedLearners)
            );
        } finally {
            lock.unlock();
        }
    }
}
