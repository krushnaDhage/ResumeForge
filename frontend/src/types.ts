export type DeploymentStatus = 'NOT_DEPLOYED' | 'LOCAL_ONLY' | 'DEPLOYED' | 'UNKNOWN';
export type TargetTrack = 'JAVA_BACKEND' | 'SDE' | 'FULL_STACK' | 'INTERNSHIP';

export interface PersonalInfo {
  fullName: string;
  headline: string;
  email: string;
  phone: string;
  location: string;
  linkedinUrl: string;
  githubUrl: string;
  portfolioUrl: string;
  leetcodeUrl: string;
}

export interface EducationEntry {
  id: string;
  institution: string;
  degree: string;
  fieldOfStudy: string;
  scoreLabel: string;
  scoreValue: string;
  startYear: string;
  graduationYear: string;
  coursework: string[];
  verified: boolean;
}

export interface ExperienceEntry {
  id: string;
  company: string;
  role: string;
  location: string;
  startDate: string;
  endDate: string;
  current: boolean;
  bullets: string[];
  techStack: string[];
  verified: boolean;
}

export interface ProjectEntry {
  id: string;
  name: string;
  role: string;
  techStack: string[];
  deploymentStatus: DeploymentStatus;
  liveUrl: string;
  repoUrl: string;
  summary: string;
  bullets: string[];
  verified: boolean;
}

export interface SkillEntry {
  category: string;
  name: string;
  verified: boolean;
}

export interface AchievementEntry {
  id: string;
  title: string;
  description: string;
  verified: boolean;
}

export interface PositionEntry {
  id: string;
  title: string;
  organization: string;
  duration: string;
  bullets: string[];
  verified: boolean;
}

export interface CertificationEntry {
  id: string;
  name: string;
  issuer: string;
  date: string;
  credentialUrl: string;
  verified: boolean;
}

export interface CandidateProfileData {
  personalInfo: PersonalInfo;
  education: EducationEntry[];
  experience: ExperienceEntry[];
  projects: ProjectEntry[];
  skills: SkillEntry[];
  achievements: AchievementEntry[];
  positionsOfResponsibility: PositionEntry[];
  certifications: CertificationEntry[];
  rawNotes: string;
}

export interface SourceDocumentSummary {
  id: number;
  originalFilename: string;
  contentType: string;
  fileSize: number;
  sha256Checksum: string;
  extractedText: string;
  uploadedAt: string;
}

export interface MasterProfileResponse {
  id: number;
  profileName: string;
  data: CandidateProfileData;
  sourceDocuments: SourceDocumentSummary[];
  createdAt: string;
  updatedAt: string;
}

export interface JobAnalysisResult {
  companyName: string;
  jobTitle: string;
  requiredSkills: string[];
  preferredSkills: string[];
  allTechnicalKeywords: string[];
  detectedAbbreviations: Record<string, string>;
  educationRequirement: {
    acceptedDegrees: string[];
    acceptedBranches: string[];
    minimumCgpa: number | null;
    minimumPercentage: number | null;
  };
  targetGraduationYears: string[];
  experienceRequirement: {
    minYears: number;
    maxYears: number;
    internshipOrFresherFriendly: boolean;
    rawPhrase: string;
  };
  eligibilityCriteria: string[];
  inferredTrack: TargetTrack;
}

export interface StoredJobDescription {
  id: number;
  companyName: string;
  jobTitle: string;
  rawText: string;
  analysis: JobAnalysisResult;
  createdAt: string;
}

export interface MatchReport {
  internalEstimatedScore: number;
  scoreDisclaimer: string;
  semanticModeUsed: string;
  components: {
    name: string;
    weightPercent: number;
    rawScorePercent: number;
    weightedPoints: number;
    explanation: string;
  }[];
  matchedRequiredSkills: string[];
  missingRequiredSkills: string[];
  matchedPreferredSkills: string[];
  missingPreferredSkills: string[];
  synonymMatches: Record<string, string>;
  eligibilityConcerns: {
    severity: string;
    criterion: string;
    detail: string;
  }[];
}

export interface SectionDiff {
  section: string;
  itemName: string;
  originalContent: string;
  optimizedContent: string;
  rationale: string;
}

export interface OptimizationResult {
  targetTrack: TargetTrack;
  originalProfile: CandidateProfileData;
  optimizedProfile: CandidateProfileData;
  diffs: SectionDiff[];
  beforeMatch: MatchReport;
  afterMatch: MatchReport;
  hasUnapprovedClaims: boolean;
  pendingClaimApprovals: string[];
  optimizationNotes: string[];
}

export interface ValidationCheck {
  id: string;
  name: string;
  status: 'PASS' | 'WARN' | 'FAIL';
  summary: string;
  details: string[];
}

export interface PdfValidationReport {
  validatedAt: string;
  overallStatus: 'PASS' | 'WARN' | 'FAIL';
  passedCount: number;
  warningCount: number;
  failedCount: number;
  pageCount: number;
  pageWidthPt: number;
  pageHeightPt: number;
  extractedCharCount: number;
  extractedLinks: string[];
  fontNames: string[];
  metadataKeysFound: string[];
  checks: ValidationCheck[];
}

export interface ResumeVersionSummary {
  id: number;
  versionLabel: string;
  targetTrack: TargetTrack;
  companyName: string;
  jobTitle: string;
  beforeScore: number;
  afterScore: number;
  compilerUsed: string;
  pageCount: number;
  overflowDetected: boolean;
  metadataCleaned: boolean;
  createdAt: string;
}

export interface ResumeVersionDetails extends ResumeVersionSummary {
  jobDescriptionId: number | null;
  optimizedProfile: CandidateProfileData;
  diffs: SectionDiff[];
  latexSource: string;
  validationReport: PdfValidationReport;
  cleanedValidationReport: PdfValidationReport | null;
}

export interface SkillGapReport {
  companyName: string;
  jobTitle: string;
  learningPriorities: {
    skill: string;
    category: string;
    priority: string;
    rationale: string;
    suggestedAction: string;
  }[];
  projectSuggestions: {
    projectName: string;
    currentDeploymentStatus: string;
    targetSkillToDemonstrate: string;
    suggestion: string;
  }[];
  integrityNotice: string;
}

export interface JobApplication {
  id: number;
  company: string;
  jobRole: string;
  jobDescriptionId: number | null;
  jobDescriptionText: string | null;
  applicationDate: string;
  resumeVersionId: number | null;
  resumeVersionLabel: string | null;
  internalMatchScore: number | null;
  referralStatus: string;
  applicationStatus: string;
  interviewStatus: string;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AnalyticsSummary {
  totalApplications: number;
  totalResumeVersions: number;
  averageInternalMatchScore: number;
  byApplicationStatus: Record<string, number>;
  byInterviewStatus: Record<string, number>;
  byReferralStatus: Record<string, number>;
  topMissingRequiredSkills: { skill: string; count: number }[];
}
