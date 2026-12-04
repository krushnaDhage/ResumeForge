package com.resumeforge;

import com.resumeforge.config.ResumeForgeProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ResumeForgeProperties.class)
public class ResumeForgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResumeForgeApplication.class, args);
    }
}
