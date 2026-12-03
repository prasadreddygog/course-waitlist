package com.assessment.waitlist.service;

import com.assessment.waitlist.config.OfferingProperties;
import com.assessment.waitlist.model.CourseOfferingSnapshot;
import com.assessment.waitlist.model.EnrollRequest;
import com.assessment.waitlist.model.EnrollmentResult;
import com.assessment.waitlist.model.OperationStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class CourseRegistrationConcurrencyTest {

    private static final Set<String> REQUIRED_PREREQ = Set.of("CS-101");

    @Test
    void concurrentEnrollmentsRespectCapacityAndCreateNoDuplicates() throws Exception {
        InMemoryCourseRegistrationService service = new InMemoryCourseRegistrationService(
                new OfferingProperties("CS-201", 5, REQUIRED_PREREQ),
                new InMemoryPrerequisiteEvaluator()
        );

        int totalLearners = 25;
        ExecutorService executor = Executors.newFixedThreadPool(totalLearners);
        CountDownLatch readyLatch = new CountDownLatch(totalLearners);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<EnrollmentResult>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < totalLearners; i++) {
                String learnerId = "learner-" + i;
                Callable<EnrollmentResult> task = () -> {
                    readyLatch.countDown();
                    startLatch.await();
                    return service.enroll(new EnrollRequest(learnerId, REQUIRED_PREREQ));
                };
                futures.add(executor.submit(task));
            }

            assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            List<EnrollmentResult> results = new ArrayList<>();
            for (Future<EnrollmentResult> future : futures) {
                results.add(future.get(5, TimeUnit.SECONDS));
            }

            long enrolledResponses = results.stream()
                    .filter(r -> r.status() == OperationStatus.ENROLLED)
                    .count();
            long waitlistedResponses = results.stream()
                    .filter(r -> r.status() == OperationStatus.WAITLISTED)
                    .count();

            assertThat(enrolledResponses).isEqualTo(5);
            assertThat(waitlistedResponses).isEqualTo(20);

            CourseOfferingSnapshot snapshot = service.getSnapshot();
            assertThat(snapshot.enrolledLearners()).hasSize(5);
            assertThat(snapshot.waitlistedLearners()).hasSize(20);
            assertThat(Collections.disjoint(snapshot.enrolledLearners(), snapshot.waitlistedLearners())).isTrue();

            Set<String> allRecorded = new HashSet<>(snapshot.enrolledLearners());
            allRecorded.addAll(snapshot.waitlistedLearners());
            assertThat(allRecorded).hasSize(totalLearners);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentEnrollsAndDropsPreserveCapacityAndDisjointInvariants() throws Exception {
        InMemoryCourseRegistrationService service = new InMemoryCourseRegistrationService(
                new OfferingProperties("CS-201", 3, REQUIRED_PREREQ),
                new InMemoryPrerequisiteEvaluator()
        );

        // Pre-fill all 3 seats
        service.enroll(new EnrollRequest("seed-1", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("seed-2", REQUIRED_PREREQ));
        service.enroll(new EnrollRequest("seed-3", REQUIRED_PREREQ));

        int newLearners = 15;
        int dropTasks = 5; // 3 valid drops + 2 duplicate/unknown drops
        int totalTasks = newLearners + dropTasks;

        ExecutorService executor = Executors.newFixedThreadPool(totalTasks);
        CountDownLatch readyLatch = new CountDownLatch(totalTasks);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<EnrollmentResult>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < newLearners; i++) {
                String learnerId = "new-" + i;
                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await();
                    return service.enroll(new EnrollRequest(learnerId, REQUIRED_PREREQ));
                }));
            }

            List<String> dropTargets = List.of("seed-1", "seed-2", "seed-3", "seed-1", "unknown");
            for (String target : dropTargets) {
                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await();
                    return service.drop(target);
                }));
            }

            assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            for (Future<EnrollmentResult> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }

            CourseOfferingSnapshot snapshot = service.getSnapshot();
            assertThat(snapshot.enrolledLearners()).hasSize(3);
            assertThat(snapshot.enrolledLearners()).doesNotContain("seed-1", "seed-2", "seed-3");
            assertThat(snapshot.waitlistedLearners()).doesNotContain("seed-1", "seed-2", "seed-3");
            assertThat(Collections.disjoint(snapshot.enrolledLearners(), snapshot.waitlistedLearners())).isTrue();

            Set<String> allRecorded = new HashSet<>(snapshot.enrolledLearners());
            allRecorded.addAll(snapshot.waitlistedLearners());
            assertThat(allRecorded).hasSize(newLearners);
        } finally {
            executor.shutdownNow();
        }
    }
}
