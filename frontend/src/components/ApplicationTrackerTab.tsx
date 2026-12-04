import React, { useState } from 'react';
import { Briefcase, Plus, Trash2 } from 'lucide-react';
import { api } from '../api';
import type { JobApplication, ResumeVersionSummary, StoredJobDescription } from '../types';

interface Props {
  applications: JobApplication[];
  resumes: ResumeVersionSummary[];
  jobs: StoredJobDescription[];
  onRefresh: () => Promise<void>;
  onNotify: (msg: string, isError?: boolean) => void;
}

const APP_STATUSES = ['DRAFT', 'APPLIED', 'OA_RECEIVED', 'SHORTLISTED', 'INTERVIEWING', 'OFFER', 'REJECTED', 'WITHDRAWN'];
const INTERVIEW_STATUSES = ['NOT_STARTED', 'SCREENING', 'TECHNICAL_1', 'TECHNICAL_2', 'HR_FINAL', 'COMPLETED'];
const REFERRAL_STATUSES = ['NONE', 'REQUESTED', 'REFERRED'];

export const ApplicationTrackerTab: React.FC<Props> = ({
  applications,
  resumes,
  jobs,
  onRefresh,
  onNotify,
}) => {
  const [filterStatus, setFilterStatus] = useState('ALL');
  const [company, setCompany] = useState('');
  const [jobRole, setJobRole] = useState('');
  const [applicationDate, setApplicationDate] = useState(new Date().toISOString().slice(0, 10));
  const [resumeVersionId, setResumeVersionId] = useState<string>('');
  const [jobDescriptionId, setJobDescriptionId] = useState<string>('');
  const [internalMatchScore, setInternalMatchScore] = useState<string>('');
  const [referralStatus, setReferralStatus] = useState('NONE');
  const [applicationStatus, setApplicationStatus] = useState('APPLIED');
  const [interviewStatus, setInterviewStatus] = useState('NOT_STARTED');
  const [notes, setNotes] = useState('');
  const [busy, setBusy] = useState(false);

  const handleLinkResume = (idStr: string) => {
    setResumeVersionId(idStr);
    const rv = resumes.find((r) => String(r.id) === idStr);
    if (rv) {
      if (!company) setCompany(rv.companyName || '');
      if (!jobRole) setJobRole(rv.jobTitle || '');
      setInternalMatchScore(String(rv.afterScore));
    }
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!company.trim() || !jobRole.trim()) {
      onNotify('Company and job role are required.', true);
      return;
    }
    setBusy(true);
    try {
      const jd = jobs.find((j) => String(j.id) === jobDescriptionId);
      await api.createApplication({
        company,
        jobRole,
        jobDescriptionId: jobDescriptionId ? Number(jobDescriptionId) : null,
        jobDescriptionText: jd?.rawText ?? null,
        applicationDate,
        resumeVersionId: resumeVersionId ? Number(resumeVersionId) : null,
        internalMatchScore: internalMatchScore ? Number(internalMatchScore) : null,
        referralStatus,
        applicationStatus,
        interviewStatus,
        notes,
      });
      setCompany('');
      setJobRole('');
      setNotes('');
      await onRefresh();
      onNotify('Application logged successfully.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to log application', true);
    } finally {
      setBusy(false);
    }
  };

  const handleStatusChange = async (app: JobApplication, patch: Partial<JobApplication>) => {
    try {
      await api.updateApplication(app.id, { ...app, ...patch });
      await onRefresh();
      onNotify('Application updated.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Update failed', true);
    }
  };

  const handleDelete = async (id: number) => {
    try {
      await api.deleteApplication(id);
      await onRefresh();
      onNotify('Application deleted.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Delete failed', true);
    }
  };

  const visible = applications.filter((a) => filterStatus === 'ALL' || a.applicationStatus === filterStatus);

  return (
    <div className="space-y-6">
      <form
        onSubmit={handleCreate}
        className="rounded-xl border border-slate-200 bg-white p-5 space-y-4 dark:border-slate-800 dark:bg-slate-900"
      >
        <h2 className="font-semibold text-base flex items-center gap-2">
          <Briefcase className="h-5 w-5 text-indigo-500" /> Log Off-Campus Application
        </h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 text-xs">
          <input
            value={company}
            onChange={(e) => setCompany(e.target.value)}
            placeholder="Company *"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          />
          <input
            value={jobRole}
            onChange={(e) => setJobRole(e.target.value)}
            placeholder="Job Role *"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          />
          <input
            type="date"
            value={applicationDate}
            onChange={(e) => setApplicationDate(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          />
          <select
            value={resumeVersionId}
            onChange={(e) => handleLinkResume(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">Link Resume Version (Optional)</option>
            {resumes.map((r) => (
              <option key={r.id} value={r.id}>
                {r.versionLabel} ({r.afterScore}%)
              </option>
            ))}
          </select>

          <select
            value={jobDescriptionId}
            onChange={(e) => setJobDescriptionId(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">Link Saved JD (Optional)</option>
            {jobs.map((j) => (
              <option key={j.id} value={j.id}>
                {j.companyName} — {j.jobTitle}
              </option>
            ))}
          </select>
          <input
            type="number"
            step="0.1"
            value={internalMatchScore}
            onChange={(e) => setInternalMatchScore(e.target.value)}
            placeholder="Internal Match Score (%)"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          />
          <select
            value={referralStatus}
            onChange={(e) => setReferralStatus(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          >
            {REFERRAL_STATUSES.map((s) => (
              <option key={s} value={s}>Referral: {s}</option>
            ))}
          </select>
          <select
            value={applicationStatus}
            onChange={(e) => setApplicationStatus(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950"
          >
            {APP_STATUSES.map((s) => (
              <option key={s} value={s}>Status: {s}</option>
            ))}
          </select>
        </div>
        <div className="flex flex-wrap gap-3">
          <input
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Notes (OA link, recruiter contact, interview feedback...)"
            className="flex-1 min-w-[240px] rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
          />
          <button
            type="submit"
            disabled={busy}
            className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-500"
          >
            <Plus className="h-4 w-4" /> Log Application
          </button>
        </div>
      </form>

      <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
          <h3 className="font-semibold text-sm">Tracked Applications ({visible.length})</h3>
          <select
            value={filterStatus}
            onChange={(e) => setFilterStatus(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="ALL">All Statuses</option>
            {APP_STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
        </div>
        {visible.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead className="uppercase text-slate-500 border-b border-slate-200 dark:border-slate-800">
                <tr>
                  <th className="py-2 pr-3">Company & Role</th>
                  <th className="py-2 pr-3">Date</th>
                  <th className="py-2 pr-3">Resume & Est. Match</th>
                  <th className="py-2 pr-3">Referral</th>
                  <th className="py-2 pr-3">Application</th>
                  <th className="py-2 pr-3">Interview</th>
                  <th className="py-2 pr-3">Notes</th>
                  <th className="py-2"></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {visible.map((app) => (
                  <tr key={app.id}>
                    <td className="py-2.5 pr-3">
                      <div className="font-semibold">{app.company}</div>
                      <div className="text-slate-500">{app.jobRole}</div>
                    </td>
                    <td className="py-2.5 pr-3 font-mono">{app.applicationDate}</td>
                    <td className="py-2.5 pr-3">
                      <div>{app.resumeVersionLabel || '—'}</div>
                      {app.internalMatchScore != null && (
                        <div className="font-mono text-indigo-600 dark:text-indigo-400">{app.internalMatchScore}% est.</div>
                      )}
                    </td>
                    <td className="py-2.5 pr-3">
                      <select
                        value={app.referralStatus}
                        onChange={(e) => void handleStatusChange(app, { referralStatus: e.target.value })}
                        className="rounded border border-slate-300 bg-transparent px-1.5 py-1 dark:border-slate-700"
                      >
                        {REFERRAL_STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
                      </select>
                    </td>
                    <td className="py-2.5 pr-3">
                      <select
                        value={app.applicationStatus}
                        onChange={(e) => void handleStatusChange(app, { applicationStatus: e.target.value })}
                        className="rounded border border-slate-300 bg-transparent px-1.5 py-1 dark:border-slate-700"
                      >
                        {APP_STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
                      </select>
                    </td>
                    <td className="py-2.5 pr-3">
                      <select
                        value={app.interviewStatus}
                        onChange={(e) => void handleStatusChange(app, { interviewStatus: e.target.value })}
                        className="rounded border border-slate-300 bg-transparent px-1.5 py-1 dark:border-slate-700"
                      >
                        {INTERVIEW_STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
                      </select>
                    </td>
                    <td className="py-2.5 pr-3 max-w-[200px] truncate text-slate-500" title={app.notes ?? ''}>
                      {app.notes || '—'}
                    </td>
                    <td className="py-2.5 text-right">
                      <button
                        onClick={() => void handleDelete(app.id)}
                        className="text-slate-400 hover:text-rose-500 p-1"
                        title="Delete"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p className="text-xs text-slate-500">No applications matching filter.</p>
        )}
      </div>
    </div>
  );
};
