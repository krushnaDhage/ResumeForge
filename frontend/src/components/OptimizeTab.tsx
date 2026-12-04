import React, { useState } from 'react';
import { AlertTriangle, Check, FilePlus2, Sparkles, Target, Wand2 } from 'lucide-react';
import { api } from '../api';
import type {
  MatchReport,
  OptimizationResult,
  ResumeVersionDetails,
  StoredJobDescription,
  TargetTrack,
} from '../types';

interface Props {
  jobs: StoredJobDescription[];
  selectedJob: StoredJobDescription | null;
  onJobAnalyzed: (job: StoredJobDescription) => void;
  onResumeGenerated: (resume: ResumeVersionDetails) => void;
  onNotify: (msg: string, isError?: boolean) => void;
}

const SAMPLE_JD = `Company: Razorpay / FinTech Platform Engineering
Role: Software Development Engineer - Java Backend (2028 / Intern / Entry Level)

Required Qualifications:
- Pursuing B.Tech / B.E. in Computer Science or Information Technology (CGPA >= 8.0)
- Strong proficiency in Java, Object-Oriented Programming (OOP), and Data Structures & Algorithms (DSA)
- Experience building RESTful APIs with Spring Boot and relational databases like PostgreSQL or MySQL
- Familiarity with Redis caching, Docker containerization, and unit testing with JUnit
- Solid understanding of DBMS, Operating Systems, and Computer Networks

Preferred Qualifications:
- Exposure to AWS cloud services and CI/CD pipelines (GitHub Actions)
- Knowledge of Apache Kafka, Microservices architecture, and System Design`;

export const OptimizeTab: React.FC<Props> = ({
  jobs,
  selectedJob,
  onJobAnalyzed,
  onResumeGenerated,
  onNotify,
}) => {
  const [company, setCompany] = useState(selectedJob?.companyName ?? '');
  const [jobTitle, setJobTitle] = useState(selectedJob?.jobTitle ?? '');
  const [rawText, setRawText] = useState(selectedJob?.rawText ?? '');
  const [activeJob, setActiveJob] = useState<StoredJobDescription | null>(selectedJob);
  const [matchReport, setMatchReport] = useState<MatchReport | null>(null);
  const [optimization, setOptimization] = useState<OptimizationResult | null>(null);
  const [track, setTrack] = useState<TargetTrack>('JAVA_BACKEND');
  const [proposedClaimInput, setProposedClaimInput] = useState('');
  const [proposedClaims, setProposedClaims] = useState<string[]>([]);
  const [approvedClaims, setApprovedClaims] = useState<string[]>([]);
  const [busy, setBusy] = useState(false);

  const loadSample = () => {
    setCompany('FinTech Backend Labs');
    setJobTitle('Java Backend SDE Intern');
    setRawText(SAMPLE_JD);
  };

  const handleAnalyzeAndMatch = async () => {
    if (!company.trim() || !jobTitle.trim() || !rawText.trim()) {
      onNotify('Enter company name, job title, and job description.', true);
      return;
    }
    setBusy(true);
    try {
      const saved = await api.analyzeJob(company, jobTitle, rawText);
      setActiveJob(saved);
      setTrack(saved.analysis.inferredTrack || 'JAVA_BACKEND');
      onJobAnalyzed(saved);

      const match = await api.evaluateMatch(saved.id);
      setMatchReport(match);

      const opt = await api.previewOptimization(saved.id, saved.analysis.inferredTrack || 'JAVA_BACKEND', proposedClaims, approvedClaims);
      setOptimization(opt);
      onNotify('Job description analyzed and deterministic match evaluated.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Analysis failed', true);
    } finally {
      setBusy(false);
    }
  };

  const handleSelectExistingJob = async (job: StoredJobDescription) => {
    setActiveJob(job);
    setCompany(job.companyName);
    setJobTitle(job.jobTitle);
    setRawText(job.rawText);
    setTrack(job.analysis.inferredTrack || 'JAVA_BACKEND');
    onJobAnalyzed(job);
    setBusy(true);
    try {
      const match = await api.evaluateMatch(job.id);
      setMatchReport(match);
      const opt = await api.previewOptimization(job.id, job.analysis.inferredTrack || 'JAVA_BACKEND', proposedClaims, approvedClaims);
      setOptimization(opt);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Match failed', true);
    } finally {
      setBusy(false);
    }
  };

  const handlePreviewTrack = async (nextTrack: TargetTrack, nextProposed = proposedClaims, nextApproved = approvedClaims) => {
    setTrack(nextTrack);
    if (!activeJob) return;
    setBusy(true);
    try {
      const opt = await api.previewOptimization(activeJob.id, nextTrack, nextProposed, nextApproved);
      setOptimization(opt);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Preview failed', true);
    } finally {
      setBusy(false);
    }
  };

  const handleAddProposedClaim = () => {
    const val = proposedClaimInput.trim();
    if (!val) return;
    const next = [...proposedClaims, val];
    setProposedClaims(next);
    setProposedClaimInput('');
    void handlePreviewTrack(track, next, approvedClaims);
  };

  const toggleApproveClaim = (claim: string) => {
    const exists = approvedClaims.includes(claim);
    const next = exists ? approvedClaims.filter((c) => c !== claim) : [...approvedClaims, claim];
    setApprovedClaims(next);
    void handlePreviewTrack(track, proposedClaims, next);
  };

  const handleGenerateResume = async () => {
    setBusy(true);
    try {
      const res = await api.generateResume({
        jobDescriptionId: activeJob?.id ?? null,
        targetTrack: track,
        proposedNewClaims: proposedClaims,
        approvedClaims,
      });
      onResumeGenerated(res);
      onNotify(`Generated single-page A4 resume (${res.versionLabel}) and ran 13-point PDF validation.`);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Generation failed', true);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* JD Input */}
        <div className="lg:col-span-2 rounded-xl border border-slate-200 bg-white p-5 space-y-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h2 className="font-semibold flex items-center gap-2">
              <Target className="h-5 w-5 text-indigo-500" /> Job Description Analyzer
            </h2>
            <button
              onClick={loadSample}
              className="text-xs font-medium text-indigo-600 hover:underline dark:text-indigo-400"
            >
              Load Sample Backend JD
            </button>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <input
              value={company}
              onChange={(e) => setCompany(e.target.value)}
              placeholder="Company Name (e.g., Razorpay, Amazon)"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
            <input
              value={jobTitle}
              onChange={(e) => setJobTitle(e.target.value)}
              placeholder="Job Role (e.g., Java Backend Engineer)"
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <textarea
            value={rawText}
            onChange={(e) => setRawText(e.target.value)}
            rows={9}
            placeholder="Paste complete job description here..."
            className="w-full rounded-lg border border-slate-300 bg-slate-50 p-3 text-xs font-mono dark:border-slate-700 dark:bg-slate-950"
          />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2 text-xs">
              <span className="text-slate-500">Target Track:</span>
              {(['JAVA_BACKEND', 'SDE', 'FULL_STACK', 'INTERNSHIP'] as TargetTrack[]).map((t) => (
                <button
                  key={t}
                  onClick={() => handlePreviewTrack(t)}
                  className={`rounded-md px-2.5 py-1 font-mono text-xs border ${
                    track === t
                      ? 'border-indigo-500 bg-indigo-500/15 text-indigo-600 dark:text-indigo-300 font-semibold'
                      : 'border-slate-200 dark:border-slate-700 text-slate-600 dark:text-slate-400'
                  }`}
                >
                  {t}
                </button>
              ))}
            </div>
            <div className="flex gap-2">
              <button
                onClick={handleAnalyzeAndMatch}
                disabled={busy}
                className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-500"
              >
                <Sparkles className="h-4 w-4" /> Analyze & Match
              </button>
              <button
                onClick={handleGenerateResume}
                disabled={busy}
                className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-500"
              >
                <FilePlus2 className="h-4 w-4" /> Generate A4 Resume
              </button>
            </div>
          </div>
        </div>

        {/* Saved JDs */}
        <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h3 className="font-semibold text-sm mb-3">Saved Job Descriptions ({jobs.length})</h3>
          <div className="space-y-2 max-h-80 overflow-y-auto">
            {jobs.map((j) => (
              <button
                key={j.id}
                onClick={() => handleSelectExistingJob(j)}
                className={`w-full text-left rounded-lg border p-2.5 text-xs transition ${
                  activeJob?.id === j.id
                    ? 'border-indigo-500 bg-indigo-50/50 dark:bg-indigo-950/30'
                    : 'border-slate-200 hover:bg-slate-50 dark:border-slate-800 dark:hover:bg-slate-800/40'
                }`}
              >
                <div className="font-semibold">{j.companyName}</div>
                <div className="text-slate-500 dark:text-slate-400">{j.jobTitle}</div>
              </button>
            ))}
            {jobs.length === 0 && (
              <p className="text-xs text-slate-500 dark:text-slate-400">Analyze a JD to save it here.</p>
            )}
          </div>
        </div>
      </div>

      {/* Match Breakdown & Keyword Comparison */}
      {activeJob && matchReport && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-4 dark:border-slate-800 dark:bg-slate-900">
            <div className="flex items-start justify-between gap-2">
              <div>
                <h3 className="font-semibold text-sm">Internal Heuristic Match Score</h3>
                <p className="text-[11px] text-amber-600 dark:text-amber-400 mt-0.5">{matchReport.scoreDisclaimer}</p>
              </div>
              <div className="text-right shrink-0">
                <div className="text-2xl font-bold text-indigo-600 dark:text-indigo-400">
                  {optimization ? `${optimization.beforeMatch.internalEstimatedScore}% → ${optimization.afterMatch.internalEstimatedScore}%` : `${matchReport.internalEstimatedScore}%`}
                </div>
                <div className="text-[10px] font-mono text-slate-400">{matchReport.semanticModeUsed}</div>
              </div>
            </div>

            <div className="space-y-2.5">
              {(optimization?.afterMatch ?? matchReport).components.map((c) => (
                <div key={c.name} className="rounded-lg border border-slate-100 bg-slate-50 p-2.5 text-xs dark:border-slate-800 dark:bg-slate-950">
                  <div className="flex justify-between font-medium">
                    <span>{c.name} ({c.weightPercent}% weight)</span>
                    <span className="font-mono">{c.weightedPoints} pts ({c.rawScorePercent}%)</span>
                  </div>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-1">{c.explanation}</p>
                </div>
              ))}
            </div>

            {/* Eligibility */}
            <div>
              <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-2">Eligibility & Criteria</h4>
              {matchReport.eligibilityConcerns.length > 0 ? (
                <div className="space-y-2">
                  {matchReport.eligibilityConcerns.map((ec, i) => (
                    <div key={i} className="flex items-start gap-2 rounded-lg border border-amber-500/30 bg-amber-50/60 p-2.5 text-xs text-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
                      <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5" />
                      <div>
                        <span className="font-semibold">[{ec.severity}] {ec.criterion}: </span>
                        {ec.detail}
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-emerald-600 dark:text-emerald-400">
                  No major graduation year, CGPA, or experience eligibility conflicts detected.
                </p>
              )}
              {activeJob.analysis.eligibilityCriteria.length > 0 && (
                <div className="mt-2 flex flex-wrap gap-1.5">
                  {activeJob.analysis.eligibilityCriteria.map((c, idx) => (
                    <span key={idx} className="rounded bg-slate-100 px-2 py-0.5 text-[11px] dark:bg-slate-800">{c}</span>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Keyword Comparison */}
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-4 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="font-semibold text-sm">Keyword & Skill Comparison</h3>
            <SkillChips label="Matched Required Skills" skills={matchReport.matchedRequiredSkills} tone="green" />
            <SkillChips label="Missing Required Skills" skills={matchReport.missingRequiredSkills} tone="red" />
            <SkillChips label="Matched Preferred Skills" skills={matchReport.matchedPreferredSkills} tone="blue" />
            <SkillChips label="Missing Preferred Skills" skills={matchReport.missingPreferredSkills} tone="amber" />

            {Object.keys(activeJob.analysis.detectedAbbreviations).length > 0 && (
              <div>
                <h4 className="text-xs font-semibold text-slate-500 mb-1.5">Normalized Abbreviations & Equivalents</h4>
                <div className="flex flex-wrap gap-1.5 text-[11px] font-mono">
                  {Object.entries(activeJob.analysis.detectedAbbreviations).map(([k, v]) => (
                    <span key={k} className="rounded bg-slate-100 px-2 py-0.5 dark:bg-slate-800">
                      {k} → {v}
                    </span>
                  ))}
                </div>
              </div>
            )}

            {/* Anti-Fabrication Claim Guard */}
            <div className="border-t border-slate-200 pt-3 dark:border-slate-800">
              <h4 className="text-xs font-semibold mb-1.5">Claim Verification Gate (Test Anti-Fabrication Guard)</h4>
              <p className="text-[11px] text-slate-500 dark:text-slate-400 mb-2">
                Any new claim not in your Master Profile is blocked from generation until explicitly approved.
              </p>
              <div className="flex gap-2">
                <input
                  value={proposedClaimInput}
                  onChange={(e) => setProposedClaimInput(e.target.value)}
                  placeholder="Propose new skill/claim (e.g., Kubernetes)"
                  className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
                />
                <button onClick={handleAddProposedClaim} className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium dark:border-slate-700">
                  Test Claim
                </button>
              </div>
              {proposedClaims.length > 0 && (
                <div className="mt-2 space-y-1.5">
                  {proposedClaims.map((claim) => {
                    const approved = approvedClaims.includes(claim);
                    return (
                      <div key={claim} className="flex items-center justify-between rounded bg-slate-50 px-2.5 py-1.5 text-xs dark:bg-slate-950">
                        <span>{claim}</span>
                        <button
                          onClick={() => toggleApproveClaim(claim)}
                          className={`inline-flex items-center gap-1 rounded px-2 py-0.5 text-[11px] font-medium ${
                            approved ? 'bg-emerald-600 text-white' : 'bg-amber-500/20 text-amber-700 dark:text-amber-300'
                          }`}
                        >
                          <Check className="h-3 w-3" /> {approved ? 'Approved' : 'Pending Approval'}
                        </button>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Original vs Optimized Diff */}
      {optimization && (
        <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3 dark:border-slate-800 dark:bg-slate-900">
          <h3 className="font-semibold text-sm flex items-center gap-2">
            <Wand2 className="h-4 w-4 text-indigo-500" /> Original vs Optimized Content Diff
          </h3>
          {optimization.diffs.length > 0 ? (
            <div className="space-y-3">
              {optimization.diffs.map((d, idx) => (
                <div key={idx} className="rounded-lg border border-slate-200 p-3 text-xs dark:border-slate-800">
                  <div className="font-semibold text-indigo-600 dark:text-indigo-400 mb-1.5">
                    {d.section} · {d.itemName}
                  </div>
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                    <div className="rounded bg-rose-50/70 p-2 dark:bg-rose-950/20">
                      <div className="text-[10px] font-mono uppercase text-rose-600 dark:text-rose-400 mb-1">Original</div>
                      <div>{d.originalContent || '—'}</div>
                    </div>
                    <div className="rounded bg-emerald-50/70 p-2 dark:bg-emerald-950/20">
                      <div className="text-[10px] font-mono uppercase text-emerald-600 dark:text-emerald-400 mb-1">Optimized</div>
                      <div>{d.optimizedContent}</div>
                    </div>
                  </div>
                  <div className="text-[11px] text-slate-500 dark:text-slate-400 mt-1.5">Rationale: {d.rationale}</div>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-xs text-slate-500">Profile content already matches target phrasing; project/skill ordering applied.</p>
          )}
        </div>
      )}
    </div>
  );
};

const SkillChips: React.FC<{ label: string; skills: string[]; tone: 'green' | 'red' | 'blue' | 'amber' }> = ({
  label,
  skills,
  tone,
}) => {
  const styles = {
    green: 'border-emerald-500/30 bg-emerald-50 text-emerald-700 dark:bg-emerald-950/30 dark:text-emerald-300',
    red: 'border-rose-500/30 bg-rose-50 text-rose-700 dark:bg-rose-950/30 dark:text-rose-300',
    blue: 'border-sky-500/30 bg-sky-50 text-sky-700 dark:bg-sky-950/30 dark:text-sky-300',
    amber: 'border-amber-500/30 bg-amber-50 text-amber-700 dark:bg-amber-950/30 dark:text-amber-300',
  }[tone];

  return (
    <div>
      <h4 className="text-xs font-semibold text-slate-500 mb-1.5">{label} ({skills.length})</h4>
      {skills.length > 0 ? (
        <div className="flex flex-wrap gap-1.5">
          {skills.map((s) => (
            <span key={s} className={`rounded-md border px-2 py-0.5 text-xs font-medium ${styles}`}>
              {s}
            </span>
          ))}
        </div>
      ) : (
        <span className="text-xs text-slate-400">None</span>
      )}
    </div>
  );
};
