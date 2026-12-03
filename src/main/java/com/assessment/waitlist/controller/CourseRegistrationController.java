package com.assessment.waitlist.controller;

import com.assessment.waitlist.model.CourseOfferingSnapshot;
import com.assessment.waitlist.model.EnrollRequest;
import com.assessment.waitlist.model.EnrollmentResult;
import com.assessment.waitlist.model.OperationStatus;
import com.assessment.waitlist.service.CourseRegistrationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Thin HTTP boundary delegating to {@link CourseRegistrationService}.
 */
@RestController
@RequestMapping("/api/offering")
public class CourseRegistrationController {

    private final CourseRegistrationService registrationService;

    public CourseRegistrationController(CourseRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping
    public CourseOfferingSnapshot getOfferingState() {
        return registrationService.getSnapshot();
    }

    @PostMapping("/enroll")
    public ResponseEntity<EnrollmentResult> enroll(@RequestBody EnrollRequest request) {
        EnrollmentResult result = registrationService.enroll(request);
        HttpStatus status = switch (result.status()) {
            case ENROLLED, WAITLISTED -> HttpStatus.OK;
            case ALREADY_ENROLLED, ALREADY_WAITLISTED -> HttpStatus.CONFLICT;
            case PREREQUISITE_NOT_MET -> HttpStatus.UNPROCESSABLE_ENTITY;
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.OK;
        };
        return ResponseEntity.status(status).body(result);
    }

    @PostMapping("/drop/{learnerId}")
    public ResponseEntity<EnrollmentResult> drop(@PathVariable String learnerId) {
        EnrollmentResult result = registrationService.drop(learnerId);
        HttpStatus status = switch (result.status()) {
            case DROPPED, DROPPED_AND_PROMOTED -> HttpStatus.OK;
            case NOT_ENROLLED -> HttpStatus.NOT_FOUND;
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.OK;
        };
        return ResponseEntity.status(status).body(result);
    }
}
