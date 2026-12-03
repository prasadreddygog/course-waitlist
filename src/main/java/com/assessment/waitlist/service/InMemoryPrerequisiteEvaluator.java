package com.assessment.waitlist.service;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Thread-safe in-memory implementation of {@link PrerequisiteEvaluator}.
 */
@Component
public class InMemoryPrerequisiteEvaluator implements PrerequisiteEvaluator {

    private final Map<String, Set<String>> completedCoursesByLearner = new ConcurrentHashMap<>();

    @Override
    public void updateCompletedCourses(String learnerId, Set<String> completedCourses) {
        if (learnerId == null || learnerId.isBlank()) {
            return;
        }
        String normalizedLearnerId = learnerId.trim();
        completedCoursesByLearner.put(normalizedLearnerId, normalizeCourses(completedCourses));
    }

    @Override
    public boolean meetsPrerequisites(String learnerId, Set<String> requiredPrerequisites) {
        Set<String> normalizedRequired = normalizeCourses(requiredPrerequisites);
        if (normalizedRequired.isEmpty()) {
            return true;
        }
        if (learnerId == null || learnerId.isBlank()) {
            return false;
        }
        Set<String> completed = completedCoursesByLearner.getOrDefault(learnerId.trim(), Set.of());
        return completed.containsAll(normalizedRequired);
    }

    private Set<String> normalizeCourses(Set<String> courses) {
        if (courses == null || courses.isEmpty()) {
            return Set.of();
        }
        return courses.stream()
                .filter(course -> course != null && !course.isBlank())
                .map(String::trim)
                .collect(Collectors.toUnmodifiableSet());
    }
}
