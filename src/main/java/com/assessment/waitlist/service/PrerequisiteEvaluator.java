package com.assessment.waitlist.service;

import java.util.Set;

/**
 * Evaluates whether a learner satisfies an offering's required prerequisites.
 */
public interface PrerequisiteEvaluator {

    /**
     * Records or replaces the learner's known completed prerequisite courses.
     */
    void updateCompletedCourses(String learnerId, Set<String> completedCourses);

    /**
     * Returns true when the learner has completed all required prerequisites.
     */
    boolean meetsPrerequisites(String learnerId, Set<String> requiredPrerequisites);
}
