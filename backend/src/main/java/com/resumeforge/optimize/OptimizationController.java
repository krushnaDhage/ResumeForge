package com.resumeforge.optimize;

import com.resumeforge.jd.JobDescriptionAnalyzerService;
import com.resumeforge.profile.CandidateProfileData;
import com.resumeforge.profile.MasterProfileService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/optimize")
public class OptimizationController {

    private final MasterProfileService profileService;
    private final JobDescriptionAnalyzerService jobService;
    private final ResumeOptimizationService optimizationService;

    public OptimizationController(
            MasterProfileService profileService,
            JobDescriptionAnalyzerService jobService,
            ResumeOptimizationService optimizationService
    ) {
        this.profileService = profileService;
        this.jobService = jobService;
        this.optimizationService = optimizationService;
    }

    @PostMapping("/preview")
    public OptimizationResult previewOptimization(@RequestBody OptimizeRequest request) {
        CandidateProfileData profile = profileService.getActiveProfileData();
        var jd = jobService.getById(request.jobDescriptionId());
        TargetTrack track = TargetTrack.fromStringOrDefault(request.targetTrack(), null);
        return optimizationService.optimize(
                profile,
                jd.analysis(),
                track,
                request.proposedNewClaims(),
                request.approvedClaims(),
                false
        );
    }

    public record OptimizeRequest(
            Long jobDescriptionId,
            String targetTrack,
            List<String> proposedNewClaims,
            List<String> approvedClaims
    ) {}
}
