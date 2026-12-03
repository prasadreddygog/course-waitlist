package com.assessment.waitlist;

import com.assessment.waitlist.model.CourseOfferingSnapshot;
import com.assessment.waitlist.service.CourseRegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CourseWaitlistApplicationTests {

    @Autowired
    private CourseRegistrationService registrationService;

    @Test
    void contextLoadsAndOfferingIsInitialized() {
        CourseOfferingSnapshot snapshot = registrationService.getSnapshot();
        assertThat(snapshot.offeringId()).isEqualTo("CS-201");
        assertThat(snapshot.capacity()).isEqualTo(2);
        assertThat(snapshot.requiredPrerequisites()).containsExactly("CS-101");
        assertThat(snapshot.enrolledLearners()).isEmpty();
        assertThat(snapshot.waitlistedLearners()).isEmpty();
    }
}
