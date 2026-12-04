package com.resumeforge.generator;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "resume_versions")
public class ResumeVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false)
    private Long profileId;

    @Column(name = "job_description_id")
    private Long jobDescriptionId;

    @Column(name = "version_label", nullable = false, length = 120)
    private String versionLabel;

    @Column(name = "target_track", nullable = false, length = 40)
    private String targetTrack;

    @Column(name = "company_name", length = 150)
    private String companyName;

    @Column(name = "job_title", length = 180)
    private String jobTitle;

    @Column(name = "optimized_profile_json", nullable = false, columnDefinition = "TEXT")
    private String optimizedProfileJson;

    @Column(name = "diff_json", nullable = false, columnDefinition = "TEXT")
    private String diffJson;

    @Column(name = "before_score", nullable = false)
    private double beforeScore;

    @Column(name = "after_score", nullable = false)
    private double afterScore;

    @Column(name = "latex_source", nullable = false, columnDefinition = "TEXT")
    private String latexSource;

    @Column(name = "compiler_used", nullable = false, length = 40)
    private String compilerUsed;

    @Column(name = "page_count", nullable = false)
    private int pageCount;

    @Column(name = "overflow_detected", nullable = false)
    private boolean overflowDetected;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "pdf_bytes", nullable = false)
    private byte[] pdfBytes;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "cleaned_pdf_bytes")
    private byte[] cleanedPdfBytes;

    @Column(name = "validation_report_json", nullable = false, columnDefinition = "TEXT")
    private String validationReportJson;

    @Column(name = "cleaned_validation_report_json", columnDefinition = "TEXT")
    private String cleanedValidationReportJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getProfileId() { return profileId; }
    public void setProfileId(Long profileId) { this.profileId = profileId; }
    public Long getJobDescriptionId() { return jobDescriptionId; }
    public void setJobDescriptionId(Long jobDescriptionId) { this.jobDescriptionId = jobDescriptionId; }
    public String getVersionLabel() { return versionLabel; }
    public void setVersionLabel(String versionLabel) { this.versionLabel = versionLabel; }
    public String getTargetTrack() { return targetTrack; }
    public void setTargetTrack(String targetTrack) { this.targetTrack = targetTrack; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String jobTitle) { this.jobTitle = jobTitle; }
    public String getOptimizedProfileJson() { return optimizedProfileJson; }
    public void setOptimizedProfileJson(String optimizedProfileJson) { this.optimizedProfileJson = optimizedProfileJson; }
    public String getDiffJson() { return diffJson; }
    public void setDiffJson(String diffJson) { this.diffJson = diffJson; }
    public double getBeforeScore() { return beforeScore; }
    public void setBeforeScore(double beforeScore) { this.beforeScore = beforeScore; }
    public double getAfterScore() { return afterScore; }
    public void setAfterScore(double afterScore) { this.afterScore = afterScore; }
    public String getLatexSource() { return latexSource; }
    public void setLatexSource(String latexSource) { this.latexSource = latexSource; }
    public String getCompilerUsed() { return compilerUsed; }
    public void setCompilerUsed(String compilerUsed) { this.compilerUsed = compilerUsed; }
    public int getPageCount() { return pageCount; }
    public void setPageCount(int pageCount) { this.pageCount = pageCount; }
    public boolean isOverflowDetected() { return overflowDetected; }
    public void setOverflowDetected(boolean overflowDetected) { this.overflowDetected = overflowDetected; }
    public byte[] getPdfBytes() { return pdfBytes; }
    public void setPdfBytes(byte[] pdfBytes) { this.pdfBytes = pdfBytes; }
    public byte[] getCleanedPdfBytes() { return cleanedPdfBytes; }
    public void setCleanedPdfBytes(byte[] cleanedPdfBytes) { this.cleanedPdfBytes = cleanedPdfBytes; }
    public String getValidationReportJson() { return validationReportJson; }
    public void setValidationReportJson(String validationReportJson) { this.validationReportJson = validationReportJson; }
    public String getCleanedValidationReportJson() { return cleanedValidationReportJson; }
    public void setCleanedValidationReportJson(String cleanedValidationReportJson) { this.cleanedValidationReportJson = cleanedValidationReportJson; }
    public Instant getCreatedAt() { return createdAt; }
}
