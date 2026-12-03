package com.assessment.waitlist;

import com.assessment.waitlist.config.OfferingProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(OfferingProperties.class)
public class CourseWaitlistApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseWaitlistApplication.class, args);
    }
}
