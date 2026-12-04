import React, { useEffect, useState } from 'react';
import { Code2, Download, FileUp, RotateCcw, Save, ShieldCheck } from 'lucide-react';
import { api } from '../api';
import type { CandidateProfileData, MasterProfileResponse } from '../types';

interface Props {
  profile: MasterProfileResponse | null;
  onProfileUpdated: (updated: MasterProfileResponse) => void;
  onNotify: (msg: string, isError?: boolean) => void;
}

export const MasterProfileTab: React.FC<Props> = ({ profile, onProfileUpdated, onNotify }) => {
  const [jsonMode, setJsonMode] = useState(false);
  const [draft, setDraft] = useState<CandidateProfileData | null>(profile?.data ?? null);
  const [jsonText, setJsonText] = useState('');
  const [replaceOnImport, setReplaceOnImport] = useState(false);
  const [busy, setBusy] = useState(false);
  const [newSkillName, setNewSkillName] = useState('');
  const [newSkillCategory, setNewSkillCategory] = useState('Backend');

  useEffect(() => {
    if (profile) {
      setDraft(profile.data);
      setJsonText(JSON.stringify(profile.data, null, 2));
    }
  }, [profile]);

  const handleUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setBusy(true);
    try {
      const res = await api.importResume(file, replaceOnImport);
      onProfileUpdated(res.profile);
      onNotify(`Imported "${file.name}" and preserved original source document.`);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Import failed', true);
    } finally {
      setBusy(false);
      e.target.value = '';
    }
  };

  const handleSave = async () => {
    if (!draft) return;
    setBusy(true);
    try {
      const payload = jsonMode ? (JSON.parse(jsonText) as CandidateProfileData) : draft;
      const updated = await api.updateCurrentProfile(profile?.profileName ?? 'Verified Master Profile', payload);
      onProfileUpdated(updated);
      onNotify('Master profile saved cleanly.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Invalid JSON or save error', true);
    } finally {
      setBusy(false);
    }
  };

  const handleSeedVerified = async () => {
    setBusy(true);
    try {
      const seeded = await api.seedVerifiedProfile();
      onProfileUpdated(seeded);
      onNotify('Restored strictly verified candidate baseline.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Seed failed', true);
    } finally {
      setBusy(false);
    }
  };

  if (!draft) return null;

  const updateInfo = (field: keyof CandidateProfileData['personalInfo'], value: string) => {
    const next = { ...draft, personalInfo: { ...draft.personalInfo, [field]: value } };
    setDraft(next);
    setJsonText(JSON.stringify(next, null, 2));
  };

  const addSkill = () => {
    if (!newSkillName.trim()) return;
    const next = {
      ...draft,
      skills: [...draft.skills, { category: newSkillCategory, name: newSkillName.trim(), verified: true }],
    };
    setDraft(next);
    setJsonText(JSON.stringify(next, null, 2));
    setNewSkillName('');
  };

  const removeSkill = (idx: number) => {
    const next = { ...draft, skills: draft.skills.filter((_, i) => i !== idx) };
    setDraft(next);
    setJsonText(JSON.stringify(next, null, 2));
  };

  return (
    <div className="space-y-6">
      {/* Import & Source Preservation Bar */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-semibold flex items-center gap-2">
              <ShieldCheck className="h-5 w-5 text-emerald-500" /> Master Profile Manager
            </h2>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">
              Import PDF or DOCX resumes via Apache Tika/PDFBox/POI. Original source files are preserved with SHA-256 checksums.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <label className="flex items-center gap-1.5 text-xs text-slate-600 dark:text-slate-300 mr-2">
              <input
                type="checkbox"
                checked={replaceOnImport}
                onChange={(e) => setReplaceOnImport(e.target.checked)}
                className="rounded border-slate-300"
              />
              Replace existing on import
            </label>
            <label className="cursor-pointer inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-3.5 py-2 text-xs font-medium text-white hover:bg-indigo-500">
              <FileUp className="h-4 w-4" />
              Import PDF / DOCX
              <input type="file" accept=".pdf,.docx" className="hidden" onChange={handleUpload} disabled={busy} />
            </label>
            <button
              onClick={handleSeedVerified}
              disabled={busy}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-2 text-xs font-medium hover:bg-slate-100 dark:border-slate-700 dark:hover:bg-slate-800"
            >
              <RotateCcw className="h-3.5 w-3.5" /> Restore Verified Baseline
            </button>
            <button
              onClick={() => setJsonMode(!jsonMode)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-2 text-xs font-medium hover:bg-slate-100 dark:border-slate-700 dark:hover:bg-slate-800"
            >
              <Code2 className="h-3.5 w-3.5" /> {jsonMode ? 'Structured Editor' : 'Raw JSON Editor'}
            </button>
            <button
              onClick={handleSave}
              disabled={busy}
              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3.5 py-2 text-xs font-medium text-white hover:bg-emerald-500"
            >
              <Save className="h-3.5 w-3.5" /> Save Profile
            </button>
          </div>
        </div>
      </div>

      {jsonMode ? (
        <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <label className="block text-xs font-semibold uppercase tracking-wider text-slate-500 mb-2">
            Editable Verified JSON Profile
          </label>
          <textarea
            value={jsonText}
            onChange={(e) => setJsonText(e.target.value)}
            rows={26}
            className="w-full rounded-lg border border-slate-300 bg-slate-50 p-3 font-mono text-xs dark:border-slate-700 dark:bg-slate-950"
          />
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Personal Info */}
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="font-semibold text-sm">Personal & Links</h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              {(
                [
                  ['fullName', 'Full Name'],
                  ['headline', 'Headline'],
                  ['email', 'Email'],
                  ['phone', 'Phone'],
                  ['location', 'Location'],
                  ['linkedinUrl', 'LinkedIn URL'],
                  ['githubUrl', 'GitHub URL'],
                  ['leetcodeUrl', 'LeetCode URL'],
                  ['portfolioUrl', 'Portfolio URL'],
                ] as const
              ).map(([key, label]) => (
                <div key={key} className={key === 'headline' ? 'sm:col-span-2' : ''}>
                  <label className="block text-slate-500 dark:text-slate-400 mb-1">{label}</label>
                  <input
                    value={draft.personalInfo[key] ?? ''}
                    onChange={(e) => updateInfo(key, e.target.value)}
                    placeholder={`Enter ${label.toLowerCase()}`}
                    className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
                  />
                </div>
              ))}
            </div>
          </div>

          {/* Skills */}
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="font-semibold text-sm">Verified Skills ({draft.skills.length})</h3>
            <div className="flex gap-2">
              <input
                value={newSkillCategory}
                onChange={(e) => setNewSkillCategory(e.target.value)}
                placeholder="Category"
                className="w-32 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <input
                value={newSkillName}
                onChange={(e) => setNewSkillName(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && addSkill()}
                placeholder="Add verified skill (e.g., Spring Security)"
                className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <button onClick={addSkill} className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-medium text-white">
                Add
              </button>
            </div>
            <div className="flex flex-wrap gap-2 max-h-60 overflow-y-auto pt-1">
              {draft.skills.map((s, idx) => (
                <span
                  key={`${s.name}-${idx}`}
                  className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs dark:border-slate-700 dark:bg-slate-800"
                >
                  <span className="text-[10px] text-slate-400">{s.category}:</span>
                  <span className="font-medium">{s.name}</span>
                  <button onClick={() => removeSkill(idx)} className="text-slate-400 hover:text-rose-500 ml-0.5">×</button>
                </span>
              ))}
            </div>
          </div>

          {/* Education & Achievements */}
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="font-semibold text-sm">Verified Education, Achievements & Leadership</h3>
            <div className="space-y-2 text-xs">
              {draft.education.map((ed) => (
                <div key={ed.id} className="rounded-lg border border-slate-200 p-2.5 dark:border-slate-800">
                  <div className="font-semibold">{ed.institution} — {ed.degree} {ed.fieldOfStudy}</div>
                  <div className="text-slate-500 dark:text-slate-400">
                    {ed.scoreLabel}: {ed.scoreValue} {ed.graduationYear ? `· Graduation: ${ed.graduationYear}` : ''}
                  </div>
                </div>
              ))}
              {draft.achievements.map((a) => (
                <div key={a.id} className="rounded-lg border border-emerald-500/20 bg-emerald-50/40 p-2.5 dark:bg-emerald-950/20">
                  <span className="font-medium">Achievement:</span> {a.title}
                </div>
              ))}
              {draft.positionsOfResponsibility.map((p) => (
                <div key={p.id} className="rounded-lg border border-indigo-500/20 bg-indigo-50/40 p-2.5 dark:bg-indigo-950/20">
                  <span className="font-medium">Position:</span> {p.title} {p.organization ? `(${p.organization})` : ''}
                </div>
              ))}
            </div>
          </div>

          {/* Projects */}
          <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="font-semibold text-sm">Verified Projects ({draft.projects.length})</h3>
            <div className="space-y-3 text-xs">
              {draft.projects.map((p, idx) => (
                <div key={p.id || idx} className="rounded-lg border border-slate-200 p-3 dark:border-slate-800">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold">{p.name}</span>
                    <span
                      className={`rounded-full px-2 py-0.5 text-[10px] font-mono ${
                        p.deploymentStatus === 'NOT_DEPLOYED'
                          ? 'bg-amber-500/15 text-amber-600 dark:text-amber-400'
                          : 'bg-slate-200 text-slate-700 dark:bg-slate-800 dark:text-slate-300'
                      }`}
                    >
                      {p.deploymentStatus}
                    </span>
                  </div>
                  <div className="text-slate-500 dark:text-slate-400 mt-1">{p.techStack.join(', ')}</div>
                  <ul className="list-disc pl-4 mt-1.5 space-y-0.5 text-slate-600 dark:text-slate-300">
                    {p.bullets.map((b, bi) => <li key={bi}>{b}</li>)}
                  </ul>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Preserved Source Documents */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-semibold text-sm mb-3">Preserved Original Source Files ({profile?.sourceDocuments.length ?? 0})</h3>
        {profile && profile.sourceDocuments.length > 0 ? (
          <div className="space-y-3">
            {profile.sourceDocuments.map((doc) => (
              <div key={doc.id} className="rounded-lg border border-slate-200 p-3 text-xs dark:border-slate-800">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="font-semibold">{doc.originalFilename}</span>
                    <span className="ml-2 text-slate-500 font-mono">SHA-256: {doc.sha256Checksum.slice(0, 14)}…</span>
                  </div>
                  <a
                    href={api.downloadSourceFileUrl(doc.id)}
                    className="inline-flex items-center gap-1 text-indigo-600 hover:underline dark:text-indigo-400"
                  >
                    <Download className="h-3.5 w-3.5" /> Download Original
                  </a>
                </div>
                <pre className="mt-2 max-h-28 overflow-y-auto whitespace-pre-wrap rounded bg-slate-50 p-2 font-mono text-[11px] text-slate-600 dark:bg-slate-950 dark:text-slate-400">
                  {doc.extractedText}
                </pre>
              </div>
            ))}
          </div>
        ) : (
          <p className="text-xs text-slate-500 dark:text-slate-400">No source PDF/DOCX uploaded yet. Upload your master resume above to preserve it.</p>
        )}
      </div>
    </div>
  );
};
