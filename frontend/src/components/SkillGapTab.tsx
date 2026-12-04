import React, { useEffect, useState } from 'react';
import { BookOpen, Hammer, ShieldAlert } from 'lucide-react';
import { api } from '../api';
import type { SkillGapReport, StoredJobDescription } from '../types';

interface Props {
  jobs: StoredJobDescription[];
  selectedJob: StoredJobDescription | null;
  onNotify: (msg: string, isError?: boolean) => void;
}

export const SkillGapTab: React.FC<Props> = ({ jobs, selectedJob, onNotify }) => {
  const [jobId, setJobId] = useState<number | null>(selectedJob?.id ?? jobs[0]?.id ?? null);
  const [report, setReport] = useState<SkillGapReport | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (selectedJob) setJobId(selectedJob.id);
    else if (!jobId && jobs.length > 0) setJobId(jobs[0].id);
  }, [selectedJob, jobs, jobId]);

  useEffect(() => {
    if (!jobId) return;
    setLoading(true);
    api
      .getSkillGaps(jobId)
      .then(setReport)
      .catch((err) => onNotify(err instanceof Error ? err.message : 'Failed to load skill gaps', true))
      .finally(() => setLoading(false));
  }, [jobId, onNotify]);

  return (
    <div className="space-y-6">
      <div className="rounded-xl border border-slate-200 bg-white p-5 flex flex-wrap items-center justify-between gap-4 dark:border-slate-800 dark:bg-slate-900">
        <div>
          <h2 className="font-semibold text-base flex items-center gap-2">
            <BookOpen className="h-5 w-5 text-indigo-500" /> Skill Gap Analyzer & Learning Roadmap
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">
            Identifies missing required/preferred skills and concrete upgrades to existing verified projects without ever fabricating resume claims.
          </p>
        </div>
        {jobs.length > 0 && (
          <select
            value={jobId ?? ''}
            onChange={(e) => setJobId(Number(e.target.value))}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
          >
            {jobs.map((j) => (
              <option key={j.id} value={j.id}>
                {j.companyName} — {j.jobTitle}
              </option>
            ))}
          </select>
        )}
      </div>

      {loading && <div className="text-sm text-slate-500">Analyzing skill gaps...</div>}

      {report ? (
        <>
          <div className="rounded-xl border border-indigo-500/30 bg-indigo-50/70 p-4 text-xs text-indigo-900 dark:bg-indigo-950/30 dark:text-indigo-200 flex items-start gap-2.5">
            <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" />
            <span>{report.integrityNotice}</span>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3 dark:border-slate-800 dark:bg-slate-900">
              <h3 className="font-semibold text-sm">Learning Priorities ({report.learningPriorities.length})</h3>
              {report.learningPriorities.length > 0 ? (
                <div className="space-y-3">
                  {report.learningPriorities.map((lp, idx) => (
                    <div key={idx} className="rounded-lg border border-slate-200 p-3 text-xs dark:border-slate-800">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold text-sm">{lp.skill}</span>
                        <span
                          className={`rounded-full px-2 py-0.5 font-mono text-[10px] ${
                            lp.priority === 'CRITICAL_REQUIRED'
                              ? 'bg-rose-500/15 text-rose-600 dark:text-rose-400'
                              : 'bg-amber-500/15 text-amber-600 dark:text-amber-400'
                          }`}
                        >
                          {lp.priority}
                        </span>
                      </div>
                      <div className="text-slate-500 dark:text-slate-400 mt-1">{lp.rationale}</div>
                      <div className="mt-2 rounded bg-slate-50 p-2 text-slate-700 dark:bg-slate-950 dark:text-slate-300">
                        <span className="font-semibold">Action:</span> {lp.suggestedAction}
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-emerald-600 dark:text-emerald-400">
                  No missing required or preferred skills detected for this JD!
                </p>
              )}
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3 dark:border-slate-800 dark:bg-slate-900">
              <h3 className="font-semibold text-sm flex items-center gap-2">
                <Hammer className="h-4 w-4 text-indigo-500" /> Existing Project Improvement Ideas ({report.projectSuggestions.length})
              </h3>
              {report.projectSuggestions.length > 0 ? (
                <div className="space-y-3">
                  {report.projectSuggestions.map((ps, idx) => (
                    <div key={idx} className="rounded-lg border border-slate-200 p-3 text-xs dark:border-slate-800">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold">{ps.projectName}</span>
                        <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-[10px] dark:bg-slate-800">
                          {ps.currentDeploymentStatus}
                        </span>
                      </div>
                      <div className="text-indigo-600 dark:text-indigo-400 text-[11px] font-medium mt-1">
                        Target Area: {ps.targetSkillToDemonstrate}
                      </div>
                      <p className="text-slate-600 dark:text-slate-300 mt-1">{ps.suggestion}</p>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-slate-500">All verified projects already cover the JD skills.</p>
              )}
            </div>
          </div>
        </>
      ) : (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
          Analyze a Job Description first in the Analyze & Optimize tab to generate a Skill Gap Roadmap.
        </div>
      )}
    </div>
  );
};
