import type {
  AnalyticsSummary,
  CandidateProfileData,
  JobApplication,
  MasterProfileResponse,
  MatchReport,
  OptimizationResult,
  PdfValidationReport,
  ResumeVersionDetails,
  ResumeVersionSummary,
  SkillGapReport,
  StoredJobDescription,
  TargetTrack,
} from './types';

const API_BASE = import.meta.env.VITE_API_BASE || '/api';

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${API_BASE}${path}`, init);
  if (!res.ok) {
    let msg = `Request failed (${res.status})`;
    try {
      const err = await res.json();
      msg = err.message || msg;
      if (err.details?.length) {
        msg += ': ' + err.details.join(', ');
      }
    } catch {
      // ignore parse failure
    }
    throw new Error(msg);
  }
  if (res.status === 204) return undefined as T;
  return res.json() as Promise<T>;
}

export const api = {
  // Profile
  getCurrentProfile: () => request<MasterProfileResponse>('/profiles/current'),
  updateCurrentProfile: (profileName: string, data: CandidateProfileData) =>
    request<MasterProfileResponse>('/profiles/current', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ profileName, data }),
    }),
  seedVerifiedProfile: () =>
    request<MasterProfileResponse>('/profiles/seed-verified', { method: 'POST' }),
  importResume: (file: File, replace = false) => {
    const form = new FormData();
    form.append('file', file);
    return request<{ profile: MasterProfileResponse; extractedText: string }>(
      `/profiles/import?replace=${replace}`,
      { method: 'POST', body: form }
    );
  },
  downloadSourceFileUrl: (id: number) => `${API_BASE}/profiles/source-files/${id}/download`,

  // Job Descriptions
  listJobs: () => request<StoredJobDescription[]>('/jobs'),
  analyzeJob: (companyName: string, jobTitle: string, rawText: string) =>
    request<StoredJobDescription>('/jobs/analyze', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ companyName, jobTitle, rawText }),
    }),

  // Match & Optimize
  evaluateMatch: (jobDescriptionId: number) =>
    request<MatchReport>('/match/evaluate', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ jobDescriptionId }),
    }),
  previewOptimization: (
    jobDescriptionId: number | null,
    targetTrack: TargetTrack,
    proposedNewClaims: string[] = [],
    approvedClaims: string[] = []
  ) =>
    request<OptimizationResult>('/optimize/preview', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ jobDescriptionId, targetTrack, proposedNewClaims, approvedClaims }),
    }),

  // Resumes & Validation
  listResumes: () => request<ResumeVersionSummary[]>('/resumes'),
  getResume: (id: number) => request<ResumeVersionDetails>(`/resumes/${id}`),
  generateResume: (payload: {
    jobDescriptionId: number | null;
    targetTrack: TargetTrack;
    versionLabel?: string;
    proposedNewClaims?: string[];
    approvedClaims?: string[];
  }) =>
    request<ResumeVersionDetails>('/resumes/generate', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }),
  cleanMetadata: (id: number) =>
    request<ResumeVersionDetails>(`/resumes/${id}/clean-metadata`, { method: 'POST' }),
  inspectUploadedPdf: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return request<PdfValidationReport>('/validation/inspect', { method: 'POST', body: form });
  },
  resumePdfUrl: (id: number, cleaned = false, inline = false) =>
    `${API_BASE}/resumes/${id}/pdf?cleaned=${cleaned}&inline=${inline}`,
  resumeTexUrl: (id: number) => `${API_BASE}/resumes/${id}/tex`,

  // Skill Gaps
  getSkillGaps: (jobDescriptionId: number) =>
    request<SkillGapReport>(`/skill-gaps/${jobDescriptionId}`),

  // Tracker & Analytics
  listApplications: () => request<JobApplication[]>('/applications'),
  createApplication: (payload: Partial<JobApplication>) =>
    request<JobApplication>('/applications', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }),
  updateApplication: (id: number, payload: Partial<JobApplication>) =>
    request<JobApplication>(`/applications/${id}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }),
  deleteApplication: (id: number) =>
    request<void>(`/applications/${id}`, { method: 'DELETE' }),
  getAnalytics: () => request<AnalyticsSummary>('/applications/analytics'),
};
