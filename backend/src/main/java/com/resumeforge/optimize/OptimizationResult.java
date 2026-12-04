package com.resumeforge.optimize;

import com.resumeforge.match.MatchReport;
import com.resumeforge.profile.CandidateProfileData;

import java.util.List;

public record OptimizationResult(
        TargetTrack targetTrack,
        CandidateProfileData originalProfile,
        CandidateProfileData optimizedProfile,
        List<SectionDiff> diffs,
        MatchReport beforeMatch,
        MatchReport afterMatch,
        boolean hasUnapprovedClaims,
        List<String> pendingClaimApprovals,
        List<String> optimizationNotes
) {
    public record SectionDiff(
            String section,
            String itemName,
            String originalContent,
            String optimizedContent,
            String rationale
    ) {}
}
