package com.resumeforge.generator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeforge.exception.ResourceNotFoundException;
import com.resumeforge.jd.JobAnalysisResult;
import com.resumeforge.jd.JobDescriptionAnalyzerService;
import com.resumeforge.optimize.OptimizationResult;
import com.resumeforge.optimize.ResumeOptimizationService;
import com.resumeforge.optimize.TargetTrack;
import com.resumeforge.profile.CandidateProfileData;
import com.resumeforge.profile.MasterProfile;
import com.resumeforge.profile.MasterProfileService;
import com.resumeforge.validation.AdvancedPdfValidationService;
import com.resumeforge.validation.PdfMetadataCleanerService;
import com.resumeforge.validation.PdfValidationReport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ResumeGenerationService {

    private final MasterProfileService profileService;
    private final JobDescriptionAnalyzerService jobService;
    private final ResumeOptimizationService optimizationService;
    private final ResumeCompilerService compilerService;
    private final AdvancedPdfValidationService validationService;
    private final PdfMetadataCleanerService metadataCleanerService;
    private final ResumeVersionRepository repository;
    private final ObjectMapper objectMapper;

    public ResumeGenerationService(
            MasterProfileService profileService,
            JobDescriptionAnalyzerService jobService,
            ResumeOptimizationService optimizationService,
            ResumeCompilerService compilerService,
            AdvancedPdfValidationService validationService,
            PdfMetadataCleanerService metadataCleanerService,
            ResumeVersionRepository repository,
            ObjectMapper objectMapper
    ) {
        this.profileService = profileService;
        this.jobService = jobService;
        this.optimizationService = optimizationService;
        this.compilerService = compilerService;
        this.validationService = validationService;
        this.metadataCleanerService = metadataCleanerService;
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ResumeVersionDetails generate(
            Long jobDescriptionId,
            String targetTrackStr,
            String versionLabel,
            List<String> proposedNewClaims,
            List<String> approvedClaims
    ) {
        MasterProfile masterEntity = profileService.getActiveProfileEntity();
        CandidateProfileData masterData = profileService.getActiveProfileData();

        String companyName = "General";
        String jobTitle = "Software Engineer";
        JobAnalysisResult jdAnalysis;

        if (jobDescriptionId != null) {
            var storedJd = jobService.getById(jobDescriptionId);
            companyName = storedJd.companyName();
            jobTitle = storedJd.jobTitle();
            jdAnalysis = storedJd.analysis();
        } else {
            jdAnalysis = new JobAnalysisResult(
                    companyName, jobTitle, List.of(), List.of(), List.of(), java.util.Map.of(),
                    new JobAnalysisResult.EducationRequirement(List.of(), List.of(), null, null),
                    List.of(),
                    new JobAnalysisResult.ExperienceRequirement(0, 1, true, "General"),
                    List.of(),
                    targetTrackStr != null ? targetTrackStr : "SDE"
            );
        }

        TargetTrack track = TargetTrack.fromStringOrDefault(targetTrackStr, TargetTrack.SDE);
        OptimizationResult opt = optimizationService.optimize(
                masterData, jdAnalysis, track, proposedNewClaims, approvedClaims, true
        );

        ResumeCompilerService.CompileResult compiled = compilerService.compile(opt.optimizedProfile());
        PdfValidationReport initialReport = validationService.validate(compiled.pdfBytes());

        String effectiveLabel = (versionLabel != null && !versionLabel.isBlank())
                ? versionLabel.trim()
                : companyName + " - " + track.name() + " v" + (repository.count() + 1);

        ResumeVersion entity = new ResumeVersion();
        entity.setProfileId(masterEntity.getId());
        entity.setJobDescriptionId(jobDescriptionId);
        entity.setVersionLabel(effectiveLabel);
        entity.setTargetTrack(track.name());
        entity.setCompanyName(companyName);
        entity.setJobTitle(jobTitle);
        entity.setOptimizedProfileJson(writeJson(opt.optimizedProfile()));
        entity.setDiffJson(writeJson(opt.diffs()));
        entity.setBeforeScore(opt.beforeMatch().internalEstimatedScore());
        entity.setAfterScore(opt.afterMatch().internalEstimatedScore());
        entity.setLatexSource(compiled.latexSource());
        entity.setCompilerUsed(compiled.compilerUsed());
        entity.setPageCount(compiled.pageCount());
        entity.setOverflowDetected(compiled.overflowDetected());
        entity.setPdfBytes(compiled.pdfBytes());
        entity.setValidationReportJson(writeJson(initialReport));

        ResumeVersion saved = repository.save(entity);
        return toDetails(saved, opt.optimizedProfile(), opt.diffs(), initialReport, null);
    }

    @Transactional
    public ResumeVersionDetails cleanMetadata(Long versionId) {
        ResumeVersion entity = getEntity(versionId);
        String cleanTitle = entity.getCompanyName() != null
                ? "Resume - " + entity.getCompanyName()
                : "Candidate Resume";

        PdfMetadataCleanerService.CleanedPdfResult cleaned =
                metadataCleanerService.cleanAndRevalidate(entity.getPdfBytes(), cleanTitle);

        entity.setCleanedPdfBytes(cleaned.cleanedPdfBytes());
        entity.setCleanedValidationReportJson(writeJson(cleaned.afterReport()));
        ResumeVersion saved = repository.save(entity);

        return toDetails(
                saved,
                readJson(saved.getOptimizedProfileJson(), CandidateProfileData.class),
                readDiffs(saved.getDiffJson()),
                cleaned.beforeReport(),
                cleaned.afterReport()
        );
    }

    @Transactional(readOnly = true)
    public List<ResumeVersionSummary> listVersions() {
        return repository.findAllByOrderByCreatedAtDesc().stream()
                .map(v -> new ResumeVersionSummary(
                        v.getId(),
                        v.getVersionLabel(),
                        v.getTargetTrack(),
                        v.getCompanyName(),
                        v.getJobTitle(),
                        v.getBeforeScore(),
                        v.getAfterScore(),
                        v.getCompilerUsed(),
                        v.getPageCount(),
                        v.isOverflowDetected(),
                        v.getCleanedPdfBytes() != null,
                        v.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeVersionDetails getVersion(Long id) {
        ResumeVersion entity = getEntity(id);
        PdfValidationReport initial = readJson(entity.getValidationReportJson(), PdfValidationReport.class);
        PdfValidationReport cleaned = entity.getCleanedValidationReportJson() != null
                ? readJson(entity.getCleanedValidationReportJson(), PdfValidationReport.class)
                : null;
        return toDetails(
                entity,
                readJson(entity.getOptimizedProfileJson(), CandidateProfileData.class),
                readDiffs(entity.getDiffJson()),
                initial,
                cleaned
        );
    }

    @Transactional(readOnly = true)
    public ResumeVersion getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version not found: " + id));
    }

    private ResumeVersionDetails toDetails(
            ResumeVersion v,
            CandidateProfileData optProfile,
            List<OptimizationResult.SectionDiff> diffs,
            PdfValidationReport initialReport,
            PdfValidationReport cleanedReport
    ) {
        return new ResumeVersionDetails(
                v.getId(),
                v.getJobDescriptionId(),
                v.getVersionLabel(),
                v.getTargetTrack(),
                v.getCompanyName(),
                v.getJobTitle(),
                v.getBeforeScore(),
                v.getAfterScore(),
                v.getCompilerUsed(),
                v.getPageCount(),
                v.isOverflowDetected(),
                v.getCleanedPdfBytes() != null,
                optProfile,
                diffs,
                v.getLatexSource(),
                initialReport,
                cleanedReport,
                v.getCreatedAt()
        );
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Serialization error", ex);
        }
    }

    private <T> T readJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Deserialization error", ex);
        }
    }

    private List<OptimizationResult.SectionDiff> readDiffs(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }

    public record ResumeVersionSummary(
            Long id,
            String versionLabel,
            String targetTrack,
            String companyName,
            String jobTitle,
            double beforeScore,
            double afterScore,
            String compilerUsed,
            int pageCount,
            boolean overflowDetected,
            boolean metadataCleaned,
            Instant createdAt
    ) {}

    public record ResumeVersionDetails(
            Long id,
            Long jobDescriptionId,
            String versionLabel,
            String targetTrack,
            String companyName,
            String jobTitle,
            double beforeScore,
            double afterScore,
            String compilerUsed,
            int pageCount,
            boolean overflowDetected,
            boolean metadataCleaned,
            CandidateProfileData optimizedProfile,
            List<OptimizationResult.SectionDiff> diffs,
            String latexSource,
            PdfValidationReport validationReport,
            PdfValidationReport cleanedValidationReport,
            Instant createdAt
    ) {}
}
