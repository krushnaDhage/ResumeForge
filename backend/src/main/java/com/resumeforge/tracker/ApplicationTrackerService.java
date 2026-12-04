package com.resumeforge.tracker;

import com.resumeforge.exception.ResourceNotFoundException;
import com.resumeforge.generator.ResumeVersionRepository;
import com.resumeforge.jd.JobDescriptionAnalyzerService;
import com.resumeforge.match.MatchReport;
import com.resumeforge.match.ResumeMatchService;
import com.resumeforge.profile.CandidateProfileData;
import com.resumeforge.profile.MasterProfileService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ApplicationTrackerService {

    private final JobApplicationRepository repository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final JobDescriptionAnalyzerService jobService;
    private final MasterProfileService profileService;
    private final ResumeMatchService matchService;

    public ApplicationTrackerService(
            JobApplicationRepository repository,
            ResumeVersionRepository resumeVersionRepository,
            JobDescriptionAnalyzerService jobService,
            MasterProfileService profileService,
            ResumeMatchService matchService
    ) {
        this.repository = repository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.jobService = jobService;
        this.profileService = profileService;
        this.matchService = matchService;
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listAll() {
        return repository.findAllByOrderByApplicationDateDescCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ApplicationResponse create(ApplicationUpsertRequest req) {
        JobApplication entity = new JobApplication();
        applyFields(entity, req);
        return toResponse(repository.save(entity));
    }

    @Transactional
    public ApplicationResponse update(Long id, ApplicationUpsertRequest req) {
        JobApplication entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
        applyFields(entity, req);
        return toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Application not found: " + id);
        }
        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public AnalyticsSummary getAnalytics() {
        List<JobApplication> apps = repository.findAll();
        Map<String, Long> byApplicationStatus = apps.stream()
                .collect(Collectors.groupingBy(JobApplication::getApplicationStatus, TreeMap::new, Collectors.counting()));
        Map<String, Long> byInterviewStatus = apps.stream()
                .collect(Collectors.groupingBy(JobApplication::getInterviewStatus, TreeMap::new, Collectors.counting()));
        Map<String, Long> byReferralStatus = apps.stream()
                .collect(Collectors.groupingBy(JobApplication::getReferralStatus, TreeMap::new, Collectors.counting()));

        double avgScore = apps.stream()
                .map(JobApplication::getInternalMatchScore)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);

        long totalResumes = resumeVersionRepository.count();

        // Aggregate top missing skills across saved JDs
        Map<String, Long> missingSkillFreq = new HashMap<>();
        CandidateProfileData profile = profileService.getActiveProfileData();
        for (var jd : jobService.listAll()) {
            MatchReport report = matchService.evaluate(profile, jd.analysis());
            for (String missing : report.missingRequiredSkills()) {
                missingSkillFreq.merge(missing, 1L, Long::sum);
            }
        }
        List<SkillFrequency> topMissingSkills = missingSkillFreq.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(8)
                .map(e -> new SkillFrequency(e.getKey(), e.getValue()))
                .toList();

        return new AnalyticsSummary(
                apps.size(),
                totalResumes,
                Math.round(avgScore * 10.0) / 10.0,
                byApplicationStatus,
                byInterviewStatus,
                byReferralStatus,
                topMissingSkills
        );
    }

    private void applyFields(JobApplication entity, ApplicationUpsertRequest req) {
        entity.setCompany(req.company().trim());
        entity.setJobRole(req.jobRole().trim());
        entity.setJobDescriptionId(req.jobDescriptionId());
        entity.setJobDescriptionText(req.jobDescriptionText());
        entity.setApplicationDate(req.applicationDate() != null ? req.applicationDate() : LocalDate.now());
        entity.setResumeVersionId(req.resumeVersionId());
        entity.setInternalMatchScore(req.internalMatchScore());
        entity.setReferralStatus(nonBlank(req.referralStatus(), "NONE"));
        entity.setApplicationStatus(nonBlank(req.applicationStatus(), "DRAFT"));
        entity.setInterviewStatus(nonBlank(req.interviewStatus(), "NOT_STARTED"));
        entity.setNotes(req.notes());
    }

    private String nonBlank(String s, String fallback) {
        return (s != null && !s.isBlank()) ? s.trim().toUpperCase(Locale.ROOT) : fallback;
    }

    private ApplicationResponse toResponse(JobApplication e) {
        String resumeLabel = null;
        if (e.getResumeVersionId() != null) {
            resumeLabel = resumeVersionRepository.findById(e.getResumeVersionId())
                    .map(v -> v.getVersionLabel())
                    .orElse(null);
        }
        return new ApplicationResponse(
                e.getId(),
                e.getCompany(),
                e.getJobRole(),
                e.getJobDescriptionId(),
                e.getJobDescriptionText(),
                e.getApplicationDate(),
                e.getResumeVersionId(),
                resumeLabel,
                e.getInternalMatchScore(),
                e.getReferralStatus(),
                e.getApplicationStatus(),
                e.getInterviewStatus(),
                e.getNotes(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    public record ApplicationUpsertRequest(
            @jakarta.validation.constraints.NotBlank String company,
            @jakarta.validation.constraints.NotBlank String jobRole,
            Long jobDescriptionId,
            String jobDescriptionText,
            LocalDate applicationDate,
            Long resumeVersionId,
            Double internalMatchScore,
            String referralStatus,
            String applicationStatus,
            String interviewStatus,
            String notes
    ) {}

    public record ApplicationResponse(
            Long id,
            String company,
            String jobRole,
            Long jobDescriptionId,
            String jobDescriptionText,
            LocalDate applicationDate,
            Long resumeVersionId,
            String resumeVersionLabel,
            Double internalMatchScore,
            String referralStatus,
            String applicationStatus,
            String interviewStatus,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record SkillFrequency(String skill, long count) {}

    public record AnalyticsSummary(
            long totalApplications,
            long totalResumeVersions,
            double averageInternalMatchScore,
            Map<String, Long> byApplicationStatus,
            Map<String, Long> byInterviewStatus,
            Map<String, Long> byReferralStatus,
            List<SkillFrequency> topMissingRequiredSkills
    ) {}
}
