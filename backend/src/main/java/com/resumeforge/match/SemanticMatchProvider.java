package com.resumeforge.match;

import com.resumeforge.jd.JobAnalysisResult;
import com.resumeforge.profile.CandidateProfileData;

public interface SemanticMatchProvider {

    SemanticScore computeSemanticAlignment(CandidateProfileData profile, JobAnalysisResult job);

    record SemanticScore(double scorePercent, String modeName, String explanation) {}
}
