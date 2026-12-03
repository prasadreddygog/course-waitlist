package com.assessment.waitlist.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CourseRegistrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void getOfferingReturnsInitialConfiguredState() throws Exception {
        mockMvc.perform(get("/api/offering"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offeringId").value("CS-201"))
                .andExpect(jsonPath("$.capacity").value(2))
                .andExpect(jsonPath("$.enrolledLearners").isEmpty())
                .andExpect(jsonPath("$.waitlistedLearners").isEmpty());
    }

    @Test
    void enrollWaitlistDuplicatePrerequisiteAndDropFlowViaHttp() throws Exception {
        // First enroll succeeds
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId":"alice","completedPrerequisites":["CS-101"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENROLLED"))
                .andExpect(jsonPath("$.learnerId").value("alice"));

        // Duplicate enroll returns 409 Conflict
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId":"alice","completedPrerequisites":["CS-101"]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value("ALREADY_ENROLLED"));

        // Missing prerequisite returns 422 Unprocessable Entity
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId":"eve","completedPrerequisites":[]}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("PREREQUISITE_NOT_MET"));

        // Second seat filled, third learner waitlisted
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId":"bob","completedPrerequisites":["CS-101"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENROLLED"));

        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId":"carol","completedPrerequisites":["CS-101"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITLISTED"));

        // Duplicate waitlist enroll returns 409 Conflict
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId":"carol","completedPrerequisites":["CS-101"]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value("ALREADY_WAITLISTED"));

        // Dropping a waitlisted learner returns 404 Not Found (Enrolled-only Drop)
        mockMvc.perform(post("/api/offering/drop/carol"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("NOT_ENROLLED"));

        // Dropping enrolled learner promotes Carol
        mockMvc.perform(post("/api/offering/drop/alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DROPPED_AND_PROMOTED"))
                .andExpect(jsonPath("$.learnerId").value("alice"))
                .andExpect(jsonPath("$.promotedLearnerId").value("carol"));

        // Repeated drop returns 404 Not Found
        mockMvc.perform(post("/api/offering/drop/alice"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("NOT_ENROLLED"));

        // Snapshot reflects final state
        mockMvc.perform(get("/api/offering"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolledLearners[0]").value("bob"))
                .andExpect(jsonPath("$.enrolledLearners[1]").value("carol"))
                .andExpect(jsonPath("$.waitlistedLearners").isEmpty());
    }

    @Test
    void invalidBlankLearnerIdReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/offering/enroll")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"learnerId":"   ","completedPrerequisites":["CS-101"]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("INVALID_REQUEST"));

        mockMvc.perform(post("/api/offering/drop/   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("INVALID_REQUEST"));
    }
}
