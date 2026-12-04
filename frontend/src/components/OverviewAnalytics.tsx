import React from 'react';
import { BarChart3, Briefcase, CheckCircle2, FileCheck2, ShieldAlert, TrendingUp } from 'lucide-react';
import type { AnalyticsSummary, MasterProfileResponse, ResumeVersionSummary } from '../types';

interface Props {
  analytics: AnalyticsSummary | null;
  profile: MasterProfileResponse | null;
  resumes: ResumeVersionSummary[];
  onNavigate: (tab: string) => void;
}

export const OverviewAnalytics: React.FC<Props> = ({ analytics, profile, resumes, onNavigate }) => {
  const verifiedSkills = profile?.data.skills.filter((s) => s.verified).length ?? 0;
  const verifiedProjects = profile?.data.projects.filter((p) => p.verified).length ?? 0;

  return (
    <div className="space-y-6">
      <div className="rounded-xl border border-amber-500/30 bg-amber-50/70 p-4 text-sm text-amber-900 dark:bg-amber-950/30 dark:text-amber-200 flex items-start gap-3">
        <ShieldAlert className="h-5 w-5 shrink-0 mt-0.5 text-amber-600 dark:text-amber-400" />
        <div>
          <p className="font-semibold">Integrity & ATS Transparency Notice</p>
          <p className="opacity-90">
            All match scores are internal heuristic/semantic estimates only. ResumeForge does not claim access to proprietary company ATS algorithms, never guarantees shortlisting, and never fabricates metrics, deployment status, or unverified skills.
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          icon={<CheckCircle2 className="h-5 w-5 text-emerald-500" />}
          label="Verified Profile Assets"
          value={`${verifiedSkills} skills · ${verifiedProjects} projects`}
          sub={profile?.data.education[0]?.institution ? `${profile.data.education[0].institution} (${profile.data.education[0].scoreValue || 'Verified'})` : 'Master Profile'}
          onClick={() => onNavigate('profile')}
        />
        <StatCard
          icon={<FileCheck2 className="h-5 w-5 text-indigo-500" />}
          label="Generated Resumes"
          value={String(analytics?.totalResumeVersions ?? resumes.length)}
          sub="Single-page A4 ATS LaTeX/PDF"
          onClick={() => onNavigate('studio')}
        />
        <StatCard
          icon={<Briefcase className="h-5 w-5 text-sky-500" />}
          label="Tracked Applications"
          value={String(analytics?.totalApplications ?? 0)}
          sub="Off-campus SDE / Backend / Intern"
          onClick={() => onNavigate('tracker')}
        />
        <StatCard
          icon={<TrendingUp className="h-5 w-5 text-violet-500" />}
          label="Avg Internal Match"
          value={`${analytics?.averageInternalMatchScore ?? 0}%`}
          sub="Heuristic estimate across apps"
          onClick={() => onNavigate('optimize')}
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between mb-4">
            <h3 className="font-semibold flex items-center gap-2">
              <BarChart3 className="h-4 w-4 text-indigo-500" /> Application Pipeline Breakdown
            </h3>
            <button
              onClick={() => onNavigate('tracker')}
              className="text-xs font-medium text-indigo-600 hover:underline dark:text-indigo-400"
            >
              Open Tracker →
            </button>
          </div>
          {analytics && Object.keys(analytics.byApplicationStatus).length > 0 ? (
            <div className="space-y-3">
              {Object.entries(analytics.byApplicationStatus).map(([status, count]) => {
                const pct = analytics.totalApplications > 0 ? Math.round((count / analytics.totalApplications) * 100) : 0;
                return (
                  <div key={status}>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="font-mono font-medium">{status}</span>
                      <span className="text-slate-500 dark:text-slate-400">{count} ({pct}%)</span>
                    </div>
                    <div className="h-2 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                      <div className="h-full bg-indigo-500 rounded-full" style={{ width: `${pct}%` }} />
                    </div>
                  </div>
                );
              })}
            </div>
          ) : (
            <p className="text-sm text-slate-500 dark:text-slate-400">
              No applications logged yet. Analyze a JD, generate a resume, and log an application in the Tracker tab.
            </p>
          )}
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between mb-4">
            <h3 className="font-semibold">Top Missing Required Skills (Across Saved JDs)</h3>
            <button
              onClick={() => onNavigate('gaps')}
              className="text-xs font-medium text-indigo-600 hover:underline dark:text-indigo-400"
            >
              Skill Gap Roadmap →
            </button>
          </div>
          {analytics && analytics.topMissingRequiredSkills.length > 0 ? (
            <div className="flex flex-wrap gap-2">
              {analytics.topMissingRequiredSkills.map((item) => (
                <span
                  key={item.skill}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/30 bg-rose-50 px-3 py-1.5 text-xs font-medium text-rose-700 dark:bg-rose-950/30 dark:text-rose-300"
                >
                  {item.skill}
                  <span className="rounded bg-rose-200/70 px-1.5 py-0.5 font-mono text-[10px] dark:bg-rose-900/60">
                    {item.count} JD{item.count > 1 ? 's' : ''}
                  </span>
                </span>
              ))}
            </div>
          ) : (
            <p className="text-sm text-slate-500 dark:text-slate-400">
              Analyze job descriptions to aggregate recurring missing required skills and prioritize learning.
            </p>
          )}
        </div>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-semibold mb-3">Recent Resume Versions</h3>
        {resumes.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="text-xs uppercase text-slate-500 border-b border-slate-200 dark:border-slate-800">
                <tr>
                  <th className="py-2 pr-4">Version</th>
                  <th className="py-2 pr-4">Track</th>
                  <th className="py-2 pr-4">Before → After (Internal Est.)</th>
                  <th className="py-2 pr-4">Pages</th>
                  <th className="py-2">Metadata</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800/70">
                {resumes.slice(0, 5).map((r) => (
                  <tr key={r.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 cursor-pointer" onClick={() => onNavigate('studio')}>
                    <td className="py-2.5 pr-4 font-medium">{r.versionLabel}</td>
                    <td className="py-2.5 pr-4 font-mono text-xs">{r.targetTrack}</td>
                    <td className="py-2.5 pr-4 font-mono text-xs">
                      {r.beforeScore}% → <span className="text-emerald-600 dark:text-emerald-400 font-semibold">{r.afterScore}%</span>
                    </td>
                    <td className="py-2.5 pr-4">{r.pageCount} A4</td>
                    <td className="py-2.5">
                      {r.metadataCleaned ? (
                        <span className="text-xs rounded-full bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 px-2 py-0.5">Cleaned</span>
                      ) : (
                        <span className="text-xs rounded-full bg-amber-500/15 text-amber-600 dark:text-amber-400 px-2 py-0.5">Raw</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p className="text-sm text-slate-500 dark:text-slate-400">No resumes generated yet. Go to Analyze & Optimize to create your first company-specific A4 resume.</p>
        )}
      </div>
    </div>
  );
};

const StatCard: React.FC<{
  icon: React.ReactNode;
  label: string;
  value: string;
  sub: string;
  onClick: () => void;
}> = ({ icon, label, value, sub, onClick }) => (
  <button
    onClick={onClick}
    className="text-left rounded-xl border border-slate-200 bg-white p-4 hover:border-indigo-400 transition dark:border-slate-800 dark:bg-slate-900 dark:hover:border-indigo-500"
  >
    <div className="flex items-center justify-between mb-2">
      <span className="text-xs font-medium text-slate-500 dark:text-slate-400">{label}</span>
      {icon}
    </div>
    <div className="text-lg font-bold tracking-tight">{value}</div>
    <div className="text-xs text-slate-500 dark:text-slate-400 mt-1 truncate">{sub}</div>
  </button>
);
