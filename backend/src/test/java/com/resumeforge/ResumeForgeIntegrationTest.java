package com.resumeforge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class ResumeForgeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullEndToEndWorkflowWorks() throws Exception {
        // 1. Seeded baseline profile available
        mockMvc.perform(get("/api/profiles/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.education[0].institution").value("WCE Sangli"))
                .andExpect(jsonPath("$.data.education[0].scoreValue").value("9.00/10"));

        // 2. Analyze JD
        String jdBody = objectMapper.writeValueAsString(Map.of(
                "companyName", "FinTech Engineering",
                "jobTitle", "Java Backend Developer",
                "rawText", "Required: Java, Spring Boot, PostgreSQL, Redis, Docker, JUnit, DSA. Preferred: AWS, Kubernetes. Batch 2028, CGPA >= 8.0."
        ));
        MvcResult jdResult = mockMvc.perform(post("/api/jobs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jdBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysis.requiredSkills").isArray())
                .andReturn();
        long jdId = objectMapper.readTree(jdResult.getResponse().getContentAsString()).get("id").asLong();

        // 3. Evaluate match
        mockMvc.perform(post("/api/match/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobDescriptionId\":" + jdId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.internalEstimatedScore").isNumber())
                .andExpect(jsonPath("$.scoreDisclaimer").isNotEmpty());

        // 4. Generate resume PDF + validation
        MvcResult genResult = mockMvc.perform(post("/api/resumes/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobDescriptionId\":" + jdId + ",\"targetTrack\":\"JAVA_BACKEND\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pageCount").value(1))
                .andExpect(jsonPath("$.validationReport.failedCount").value(0))
                .andReturn();
        long resumeId = objectMapper.readTree(genResult.getResponse().getContentAsString()).get("id").asLong();

        // 5. Clean metadata & verify post-clean validation
        mockMvc.perform(post("/api/resumes/" + resumeId + "/clean-metadata"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metadataCleaned").value(true))
                .andExpect(jsonPath("$.cleanedValidationReport.failedCount").value(0));

        // 6. Download PDF and .tex
        MvcResult pdfDownload = mockMvc.perform(get("/api/resumes/" + resumeId + "/pdf?cleaned=true"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertThat(pdfDownload.getResponse().getContentAsByteArray()).startsWith("%PDF-".getBytes(StandardCharsets.US_ASCII));

        mockMvc.perform(get("/api/resumes/" + resumeId + "/tex"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\\documentclass")));

        // 7. Skill gaps
        mockMvc.perform(get("/api/skill-gaps/" + jdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.learningPriorities").isArray());

        // 8. Application tracker + analytics
        String appBody = objectMapper.writeValueAsString(Map.of(
                "company", "FinTech Engineering",
                "jobRole", "Java Backend Developer",
                "jobDescriptionId", jdId,
                "resumeVersionId", resumeId,
                "internalMatchScore", 84.5,
                "referralStatus", "REQUESTED",
                "applicationStatus", "APPLIED",
                "interviewStatus", "NOT_STARTED",
                "notes", "Applied off-campus"
        ));
        mockMvc.perform(post("/api/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.company").value("FinTech Engineering"));

        MvcResult analyticsRes = mockMvc.perform(get("/api/applications/analytics"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode analyticsJson = objectMapper.readTree(analyticsRes.getResponse().getContentAsString());
        assertThat(analyticsJson.get("totalApplications").asLong()).isGreaterThanOrEqualTo(1L);

        // 9. Malformed file upload returns 400
        MockMultipartFile corrupt = new MockMultipartFile("file", "bad.pdf", "application/pdf", "corrupt".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/profiles/import").file(corrupt))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid Resume File"));
    }
}
