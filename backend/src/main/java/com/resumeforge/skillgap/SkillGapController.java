package com.resumeforge.skillgap;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/skill-gaps")
public class SkillGapController {

    private final SkillGapAnalyzerService service;

    public SkillGapController(SkillGapAnalyzerService service) {
        this.service = service;
    }

    @GetMapping("/{jobDescriptionId}")
    public SkillGapReport analyze(@PathVariable Long jobDescriptionId) {
        return service.analyze(jobDescriptionId);
    }
}
