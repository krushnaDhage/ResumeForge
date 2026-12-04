package com.resumeforge.jd;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobDescriptionController {

    private final JobDescriptionAnalyzerService analyzerService;

    public JobDescriptionController(JobDescriptionAnalyzerService analyzerService) {
        this.analyzerService = analyzerService;
    }

    @PostMapping("/analyze")
    public JobDescriptionAnalyzerService.StoredJobDescription analyze(@Valid @RequestBody AnalyzeJobRequest request) {
        return analyzerService.analyzeAndSave(request.companyName(), request.jobTitle(), request.rawText());
    }

    @GetMapping
    public List<JobDescriptionAnalyzerService.StoredJobDescription> listAll() {
        return analyzerService.listAll();
    }

    @GetMapping("/{id}")
    public JobDescriptionAnalyzerService.StoredJobDescription getById(@PathVariable Long id) {
        return analyzerService.getById(id);
    }

    public record AnalyzeJobRequest(
            @NotBlank(message = "Company name is required") String companyName,
            @NotBlank(message = "Job title is required") String jobTitle,
            @NotBlank(message = "Job description text is required") String rawText
    ) {}
}
