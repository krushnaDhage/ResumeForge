import React, { useCallback, useEffect, useState } from 'react';
import {
  BarChart3,
  BookOpen,
  Briefcase,
  FileCheck2,
  Moon,
  Sparkles,
  Sun,
  Terminal,
  UserCheck,
} from 'lucide-react';
import { api } from './api';
import { ApplicationTrackerTab } from './components/ApplicationTrackerTab';
import { MasterProfileTab } from './components/MasterProfileTab';
import { OptimizeTab } from './components/OptimizeTab';
import { OverviewAnalytics } from './components/OverviewAnalytics';
import { ResumeStudioTab } from './components/ResumeStudioTab';
import { SkillGapTab } from './components/SkillGapTab';
import type {
  AnalyticsSummary,
  JobApplication,
  MasterProfileResponse,
  ResumeVersionDetails,
  ResumeVersionSummary,
  StoredJobDescription,
} from './types';

const TABS = [
  { id: 'overview', label: 'Overview', icon: BarChart3 },
  { id: 'profile', label: 'Master Profile', icon: UserCheck },
  { id: 'optimize', label: 'Analyze & Optimize', icon: Sparkles },
  { id: 'studio', label: 'Resume Studio & Validator', icon: FileCheck2 },
  { id: 'gaps', label: 'Skill Gaps', icon: BookOpen },
  { id: 'tracker', label: 'Application Tracker', icon: Briefcase },
] as const;

export function App() {
  const [activeTab, setActiveTab] = useState<string>('overview');
  const [dark, setDark] = useState<boolean>(() => localStorage.getItem('rf-theme') !== 'light');
  const [profile, setProfile] = useState<MasterProfileResponse | null>(null);
  const [jobs, setJobs] = useState<StoredJobDescription[]>([]);
  const [selectedJob, setSelectedJob] = useState<StoredJobDescription | null>(null);
  const [resumes, setResumes] = useState<ResumeVersionSummary[]>([]);
  const [selectedResume, setSelectedResume] = useState<ResumeVersionDetails | null>(null);
  const [applications, setApplications] = useState<JobApplication[]>([]);
  const [analytics, setAnalytics] = useState<AnalyticsSummary | null>(null);
  const [toast, setToast] = useState<{ msg: string; isError: boolean } | null>(null);

  useEffect(() => {
    document.documentElement.classList.toggle('dark', dark);
    localStorage.setItem('rf-theme', dark ? 'dark' : 'light');
  }, [dark]);

  const notify = useCallback((msg: string, isError = false) => {
    setToast({ msg, isError });
    window.setTimeout(() => setToast(null), 5000);
  }, []);

  const refreshAll = useCallback(async () => {
    try {
      const [p, j, r, a, an] = await Promise.all([
        api.getCurrentProfile(),
        api.listJobs(),
        api.listResumes(),
        api.listApplications(),
        api.getAnalytics(),
      ]);
      setProfile(p);
      setJobs(j);
      setResumes(r);
      setApplications(a);
      setAnalytics(an);
      if (r.length > 0 && !selectedResume) {
        const details = await api.getResume(r[0].id);
        setSelectedResume(details);
      }
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Backend connection error', true);
    }
  }, [notify, selectedResume]);

  useEffect(() => {
    void refreshAll();
  }, [refreshAll]);

  const handleSelectResume = async (id: number) => {
    try {
      const details = await api.getResume(id);
      setSelectedResume(details);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to load resume', true);
    }
  };

  return (
    <div className="min-h-screen flex flex-col">
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/90 backdrop-blur dark:border-slate-800 dark:bg-slate-950/90">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-3 flex items-center justify-between gap-4">
          <div className="flex items-center gap-2.5">
            <div className="h-8 w-8 rounded-lg bg-indigo-600 flex items-center justify-center text-white">
              <Terminal className="h-4 w-4" />
            </div>
            <div>
              <span className="font-bold tracking-tight text-base">ResumeForge</span>
              <span className="ml-2 hidden sm:inline-block rounded-full bg-indigo-500/10 px-2 py-0.5 font-mono text-[10px] text-indigo-600 dark:text-indigo-400">
                ATS Optimization Engine
              </span>
            </div>
          </div>

          <button
            onClick={() => setDark(!dark)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium hover:bg-slate-100 dark:border-slate-800 dark:hover:bg-slate-900"
          >
            {dark ? <Sun className="h-3.5 w-3.5 text-amber-400" /> : <Moon className="h-3.5 w-3.5 text-slate-600" />}
            {dark ? 'Light' : 'Dark'}
          </button>
        </div>

        <nav className="mx-auto max-w-7xl px-4 sm:px-6 flex gap-1 overflow-x-auto pb-2">
          {TABS.map((tab) => {
            const Icon = tab.icon;
            const active = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium whitespace-nowrap transition ${
                  active
                    ? 'bg-indigo-600 text-white shadow-sm'
                    : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-900'
                }`}
              >
                <Icon className="h-3.5 w-3.5" />
                {tab.label}
              </button>
            );
          })}
        </nav>
      </header>

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 sm:px-6 py-6">
        {toast && (
          <div
            className={`mb-4 rounded-lg border px-4 py-2.5 text-xs font-medium ${
              toast.isError
                ? 'border-rose-500/40 bg-rose-50 text-rose-800 dark:bg-rose-950/40 dark:text-rose-200'
                : 'border-emerald-500/40 bg-emerald-50 text-emerald-800 dark:bg-emerald-950/40 dark:text-emerald-200'
            }`}
          >
            {toast.msg}
          </div>
        )}

        {activeTab === 'overview' && (
          <OverviewAnalytics
            analytics={analytics}
            profile={profile}
            resumes={resumes}
            onNavigate={setActiveTab}
          />
        )}

        {activeTab === 'profile' && (
          <MasterProfileTab
            profile={profile}
            onProfileUpdated={(updated) => {
              setProfile(updated);
              void refreshAll();
            }}
            onNotify={notify}
          />
        )}

        {activeTab === 'optimize' && (
          <OptimizeTab
            jobs={jobs}
            selectedJob={selectedJob}
            onJobAnalyzed={(job) => {
              setSelectedJob(job);
              void refreshAll();
            }}
            onResumeGenerated={(res) => {
              setSelectedResume(res);
              setActiveTab('studio');
              void refreshAll();
            }}
            onNotify={notify}
          />
        )}

        {activeTab === 'studio' && (
          <ResumeStudioTab
            resumes={resumes}
            selectedResume={selectedResume}
            onSelectResume={handleSelectResume}
            onResumeUpdated={(updated) => {
              setSelectedResume(updated);
              void refreshAll();
            }}
            onNotify={notify}
          />
        )}

        {activeTab === 'gaps' && (
          <SkillGapTab jobs={jobs} selectedJob={selectedJob} onNotify={notify} />
        )}

        {activeTab === 'tracker' && (
          <ApplicationTrackerTab
            applications={applications}
            resumes={resumes}
            jobs={jobs}
            onRefresh={refreshAll}
            onNotify={notify}
          />
        )}
      </main>
    </div>
  );
}

export default App;
