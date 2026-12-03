package com.assessment.waitlist.service;

import com.assessment.waitlist.config.OfferingProperties;
import com.assessment.waitlist.model.CourseOfferingSnapshot;
import com.assessment.waitlist.model.EnrollRequest;
import com.assessment.waitlist.model.EnrollmentResult;
import com.assessment.waitlist.model.OperationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryCourseRegistrationServiceTest {

    private static final Set<String> REQUIRED_PREREQ = Set.of("CS-101");

    private InMemoryPrerequisiteEvaluator prerequisiteEvaluator;
    private InMemoryCourseRegistrationService service;

    @BeforeEach
    void setUp() {
        prerequisiteEvaluator = new InMemoryPrerequisiteEvaluator();
        OfferingProperties properties = new OfferingProperties("CS-201", 2, REQUIRED_PREREQ);
        service = new InMemoryCourseRegistrationService(properties, prerequisiteEvaluator);
    }

    @Test
    void enrollSucceedsWhenCapacityRemainsAndPrerequisitesAreMet() {
        EnrollmentResult alice = service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        EnrollmentResult bob = service.enroll(new EnrollRequest("bob", Set.of("CS-101", "MATH-101")));

        assertThat(alice.status()).isEqualTo(OperationStatus.ENROLLED);
        assertThat(bob.status()).isEqualTo(OperationStatus.ENROLLED);

        CourseOfferingSnapshot snapshot = service.getSnapshot();
        assertThat(snapshot.enrolledLearners()).containsExactly("alice", "bob");
        assertThat(snapshot.waitlistedLearners()).isEmpty();
    }

    @Test
    void enrollAddsEligibleLearnersToWaitlistInFifoOrderWhenFull() {
        service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("bob", REQUIRED_PREREQ));

        EnrollmentResult carol = service.enroll(new EnrollRequest("carol", REQUIRED_PREREQ));
        EnrollmentResult dave = service.enroll(new EnrollRequest("dave", REQUIRED_PREREQ));

        assertThat(carol.status()).isEqualTo(OperationStatus.WAITLISTED);
        assertThat(dave.status()).isEqualTo(OperationStatus.WAITLISTED);

        CourseOfferingSnapshot snapshot = service.getSnapshot();
        assertThat(snapshot.enrolledLearners()).containsExactly("alice", "bob");
        assertThat(snapshot.waitlistedLearners()).containsExactly("carol", "dave");
    }

    @Test
    void duplicateEnrollDoesNotCreateDuplicateRecords() {
        service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("bob", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("carol", REQUIRED_PREREQ));

        EnrollmentResult duplicateEnrolled = service.enroll(new EnrollRequest(" alice ", Set.of()));
        EnrollmentResult duplicateWaitlisted = service.enroll(new EnrollRequest("carol", REQUIRED_PREREQ));

        assertThat(duplicateEnrolled.status()).isEqualTo(OperationStatus.ALREADY_ENROLLED);
        assertThat(duplicateWaitlisted.status()).isEqualTo(OperationStatus.ALREADY_WAITLISTED);

        CourseOfferingSnapshot snapshot = service.getSnapshot();
        assertThat(snapshot.enrolledLearners()).containsExactly("alice", "bob");
        assertThat(snapshot.waitlistedLearners()).containsExactly("carol");
    }

    @Test
    void ineligibleLearnerIsNotEnrolledOrWaitlisted() {
        EnrollmentResult openSeatAttempt = service.enroll(new EnrollRequest("eve", Set.of()));
        assertThat(openSeatAttempt.status()).isEqualTo(OperationStatus.PREREQUISITE_NOT_MET);

        service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("bob", REQUIRED_PREREQ));

        EnrollmentResult fullOfferingAttempt = service.enroll(new EnrollRequest("frank", Set.of("BIO-101")));
        assertThat(fullOfferingAttempt.status()).isEqualTo(OperationStatus.PREREQUISITE_NOT_MET);

        CourseOfferingSnapshot snapshot = service.getSnapshot();
        assertThat(snapshot.enrolledLearners()).containsExactly("alice", "bob");
        assertThat(snapshot.waitlistedLearners()).isEmpty();
    }

    @Test
    void invalidRequestsReturnInvalidRequestWithoutChangingState() {
        service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));

        assertThat(service.enroll(null).status()).isEqualTo(OperationStatus.INVALID_REQUEST);
        assertThat(service.enroll(new EnrollRequest("   ", REQUIRED_PREREQ)).status())
                .isEqualTo(OperationStatus.INVALID_REQUEST);
        assertThat(service.drop(null).status()).isEqualTo(OperationStatus.INVALID_REQUEST);
        assertThat(service.drop("   ").status()).isEqualTo(OperationStatus.INVALID_REQUEST);

        CourseOfferingSnapshot snapshot = service.getSnapshot();
        assertThat(snapshot.enrolledLearners()).containsExactly("alice");
        assertThat(snapshot.waitlistedLearners()).isEmpty();
    }

    @Test
    void dropPromotesEarliestEligibleWaitlistedLearnerInFifoOrder() {
        service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("bob", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("carol", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("dave", REQUIRED_PREREQ));

        EnrollmentResult firstDrop = service.drop("alice");
        assertThat(firstDrop.status()).isEqualTo(OperationStatus.DROPPED_AND_PROMOTED);
        assertThat(firstDrop.learnerId()).isEqualTo("alice");
        assertThat(firstDrop.promotedLearnerId()).isEqualTo("carol");

        CourseOfferingSnapshot afterFirstDrop = service.getSnapshot();
        assertThat(afterFirstDrop.enrolledLearners()).containsExactly("bob", "carol");
        assertThat(afterFirstDrop.waitlistedLearners()).containsExactly("dave");

        EnrollmentResult secondDrop = service.drop("bob");
        assertThat(secondDrop.status()).isEqualTo(OperationStatus.DROPPED_AND_PROMOTED);
        assertThat(secondDrop.promotedLearnerId()).isEqualTo("dave");

        CourseOfferingSnapshot afterSecondDrop = service.getSnapshot();
        assertThat(afterSecondDrop.enrolledLearners()).containsExactly("carol", "dave");
        assertThat(afterSecondDrop.waitlistedLearners()).isEmpty();
    }

    @Test
    void dropSkipsAndRetainsIneligibleHeadOfWaitlistAndPromotesLaterWhenEligible() {
        service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("bob", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("carol", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("dave", REQUIRED_PREREQ));

        // Carol loses eligibility before a seat opens.
        prerequisiteEvaluator.updateCompletedCourses("carol", Set.of());

        EnrollmentResult firstDrop = service.drop("alice");
        assertThat(firstDrop.status()).isEqualTo(OperationStatus.DROPPED_AND_PROMOTED);
        assertThat(firstDrop.promotedLearnerId()).isEqualTo("dave");

        CourseOfferingSnapshot afterFirstDrop = service.getSnapshot();
        assertThat(afterFirstDrop.enrolledLearners()).containsExactly("bob", "dave");
        assertThat(afterFirstDrop.waitlistedLearners()).containsExactly("carol");

        // Carol regains eligibility and remains at the front of the queue.
        prerequisiteEvaluator.updateCompletedCourses("carol", REQUIRED_PREREQ);

        EnrollmentResult secondDrop = service.drop("bob");
        assertThat(secondDrop.status()).isEqualTo(OperationStatus.DROPPED_AND_PROMOTED);
        assertThat(secondDrop.promotedLearnerId()).isEqualTo("carol");

        CourseOfferingSnapshot afterSecondDrop = service.getSnapshot();
        assertThat(afterSecondDrop.enrolledLearners()).containsExactly("dave", "carol");
        assertThat(afterSecondDrop.waitlistedLearners()).isEmpty();
    }

    @Test
    void dropLeavesSeatOpenAndRetainsWaitlistWhenNoWaitlistedLearnerIsEligible() {
        InMemoryCourseRegistrationService singleSeatService = new InMemoryCourseRegistrationService(
                new OfferingProperties("CS-201", 1, REQUIRED_PREREQ),
                prerequisiteEvaluator
        );

        singleSeatService.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        singleSeatService.enroll(new EnrollRequest("carol", REQUIRED_PREREQ));
        prerequisiteEvaluator.updateCompletedCourses("carol", Set.of());

        EnrollmentResult dropResult = singleSeatService.drop("alice");
        assertThat(dropResult.status()).isEqualTo(OperationStatus.DROPPED);
        assertThat(dropResult.promotedLearnerId()).isNull();

        CourseOfferingSnapshot snapshot = singleSeatService.getSnapshot();
        assertThat(snapshot.enrolledLearners()).isEmpty();
        assertThat(snapshot.waitlistedLearners()).containsExactly("carol");
    }

    @Test
    void invalidWaitlistedAndRepeatedDropsReturnNotEnrolledWithoutCorruptingState() {
        service.enroll(new EnrollRequest("alice", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("bob", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("carol", REQUIRED_PREREQ));

        // Unknown learner drop
        assertThat(service.drop("unknown").status()).isEqualTo(OperationStatus.NOT_ENROLLED);

        // Enrolled-only Drop: waitlisted learner cannot be dropped via drop()
        assertThat(service.drop("carol").status()).isEqualTo(OperationStatus.NOT_ENROLLED);

        CourseOfferingSnapshot beforeValidDrop = service.getSnapshot();
        assertThat(beforeValidDrop.enrolledLearners()).containsExactly("alice", "bob");
        assertThat(beforeValidDrop.waitlistedLearners()).containsExactly("carol");

        // Valid drop promotes Carol
        EnrollmentResult validDrop = service.drop("alice");
        assertThat(validDrop.status()).isEqualTo(OperationStatus.DROPPED_AND_PROMOTED);
        assertThat(validDrop.promotedLearnerId()).isEqualTo("carol");

        // Repeated drop for Alice must not re-open a seat or corrupt state
        EnrollmentResult repeatedDrop = service.drop("alice");
        assertThat(repeatedDrop.status()).isEqualTo(OperationStatus.NOT_ENROLLED);

        CourseOfferingSnapshot afterRepeatedDrop = service.getSnapshot();
        assertThat(afterRepeatedDrop.enrolledLearners()).containsExactly("bob", "carol");
        assertThat(afterRepeatedDrop.waitlistedLearners()).isEmpty();
    }

    @Test
    void zeroCapacityWaitlistsEligibleLearnersAndRejectsIneligible() {
        InMemoryCourseRegistrationService zeroCapService = new InMemoryCourseRegistrationService(
                new OfferingProperties("CS-201", 0, REQUIRED_PREREQ),
                prerequisiteEvaluator
        );

        assertThat(zeroCapService.enroll(new EnrollRequest("eve", Set.of())).status())
                .isEqualTo(OperationStatus.PREREQUISITE_NOT_MET);
        assertThat(zeroCapService.enroll(new EnrollRequest("alice", REQUIRED_PREREQ)).status())
                .isEqualTo(OperationStatus.WAITLISTED);
        assertThat(zeroCapService.enroll(new EnrollRequest("alice", REQUIRED_PREREQ)).status())
                .isEqualTo(OperationStatus.ALREADY_WAITLISTED);

        CourseOfferingSnapshot snapshot = zeroCapService.getSnapshot();
        assertThat(snapshot.enrolledLearners()).isEmpty();
        assertThat(snapshot.waitlistedLearners()).containsExactly("alice");
    }

    @Test
    void whitespaceInLearnerIdAndPrerequisitesIsNormalized() {
        EnrollmentResult enrollResult = service.enroll(new EnrollRequest(" alice ", Set.of(" CS-101 ")));
        assertThat(enrollResult.status()).isEqualTo(OperationStatus.ENROLLED);
        assertThat(enrollResult.learnerId()).isEqualTo("alice");

        EnrollmentResult dropResult = service.drop(" alice ");
        assertThat(dropResult.status()).isEqualTo(OperationStatus.DROPPED);
        assertThat(dropResult.learnerId()).isEqualTo("alice");
        assertThat(service.getSnapshot().enrolledLearners()).isEmpty();
    }
}
