package com.resumeforge.match;

import com.resumeforge.jd.JobDescriptionAnalyzerService;
import com.resumeforge.profile.CandidateProfileData;
import com.resumeforge.profile.MasterProfileService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/match")
public class MatchController {

    private final MasterProfileService profileService;
    private final JobDescriptionAnalyzerService jobService;
    private final ResumeMatchService matchService;

    public MatchController(
            MasterProfileService profileService,
            JobDescriptionAnalyzerService jobService,
            ResumeMatchService matchService
    ) {
        this.profileService = profileService;
        this.jobService = jobService;
        this.matchService = matchService;
    }

    @PostMapping("/evaluate")
    public MatchReport evaluate(@RequestBody MatchRequest request) {
        CandidateProfileData profile = profileService.getActiveProfileData();
        var jd = jobService.getById(request.jobDescriptionId());
        return matchService.evaluate(profile, jd.analysis());
    }

    public record MatchRequest(Long jobDescriptionId) {}
}
