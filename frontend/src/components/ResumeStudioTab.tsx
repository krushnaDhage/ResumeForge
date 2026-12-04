import React, { useEffect, useState } from 'react';
import { CheckCircle2, Code, Download, FileSearch, ShieldCheck, Sparkles, XCircle, AlertTriangle } from 'lucide-react';
import { api } from '../api';
import type { PdfValidationReport, ResumeVersionDetails, ResumeVersionSummary } from '../types';

interface Props {
  resumes: ResumeVersionSummary[];
  selectedResume: ResumeVersionDetails | null;
  onSelectResume: (id: number) => void;
  onResumeUpdated: (updated: ResumeVersionDetails) => void;
  onNotify: (msg: string, isError?: boolean) => void;
}

export const ResumeStudioTab: React.FC<Props> = ({
  resumes,
  selectedResume,
  onSelectResume,
  onResumeUpdated,
  onNotify,
}) => {
  const [viewCleaned, setViewCleaned] = useState(false);
  const [showTex, setShowTex] = useState(false);
  const [standaloneReport, setStandaloneReport] = useState<PdfValidationReport | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (selectedResume?.metadataCleaned) {
      setViewCleaned(true);
    } else {
      setViewCleaned(false);
    }
  }, [selectedResume?.id, selectedResume?.metadataCleaned]);

  const handleCleanMetadata = async () => {
    if (!selectedResume) return;
    setBusy(true);
    try {
      const updated = await api.cleanMetadata(selectedResume.id);
      onResumeUpdated(updated);
      setViewCleaned(true);
      onNotify('PDF metadata cleaned and re-validated cleanly.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Metadata cleaning failed', true);
    } finally {
      setBusy(false);
    }
  };

  const handleInspectExternalPdf = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setBusy(true);
    try {
      const report = await api.inspectUploadedPdf(file);
      setStandaloneReport(report);
      onNotify(`Inspected "${file.name}" (${report.passedCount} passed, ${report.warningCount} warn, ${report.failedCount} failed).`);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'PDF inspection failed', true);
    } finally {
      setBusy(false);
      e.target.value = '';
    }
  };

  const activeReport =
    viewCleaned && selectedResume?.cleanedValidationReport
      ? selectedResume.cleanedValidationReport
      : selectedResume?.validationReport;

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 lg:grid-cols-4 gap-6">
        {/* Version History Sidebar */}
        <div className="rounded-xl border border-slate-200 bg-white p-4 space-y-3 dark:border-slate-800 dark:bg-slate-900">
          <h3 className="font-semibold text-sm">Resume Version History ({resumes.length})</h3>
          <div className="space-y-2 max-h-[520px] overflow-y-auto">
            {resumes.map((r) => (
              <button
                key={r.id}
                onClick={() => onSelectResume(r.id)}
                className={`w-full text-left rounded-lg border p-2.5 text-xs transition ${
                  selectedResume?.id === r.id
                    ? 'border-indigo-500 bg-indigo-50/60 dark:bg-indigo-950/30'
                    : 'border-slate-200 hover:bg-slate-50 dark:border-slate-800 dark:hover:bg-slate-800/40'
                }`}
              >
                <div className="font-semibold truncate">{r.versionLabel}</div>
                <div className="text-slate-500 dark:text-slate-400 font-mono text-[11px] mt-0.5">
                  {r.targetTrack} · {r.beforeScore}% → {r.afterScore}%
                </div>
                <div className="flex items-center justify-between mt-1 text-[10px] text-slate-400">
                  <span>{r.pageCount} page A4</span>
                  <span>{r.metadataCleaned ? 'Cleaned' : 'Raw'}</span>
                </div>
              </button>
            ))}
            {resumes.length === 0 && (
              <p className="text-xs text-slate-500">Generate a resume in Analyze & Optimize first.</p>
            )}
          </div>

          {/* Standalone PDF Validator */}
          <div className="border-t border-slate-200 pt-3 dark:border-slate-800">
            <h4 className="text-xs font-semibold mb-1.5 flex items-center gap-1.5">
              <FileSearch className="h-3.5 w-3.5 text-indigo-500" /> Inspect Any External PDF
            </h4>
            <label className="block cursor-pointer text-center rounded-lg border border-dashed border-slate-300 px-3 py-2 text-xs hover:border-indigo-500 dark:border-slate-700">
              Upload PDF to Validate
              <input type="file" accept=".pdf" className="hidden" onChange={handleInspectExternalPdf} disabled={busy} />
            </label>
          </div>
        </div>

        {/* Preview + Validation Panel */}
        <div className="lg:col-span-3 space-y-6">
          {selectedResume ? (
            <>
              <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
                <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
                  <div>
                    <h2 className="font-semibold text-base">{selectedResume.versionLabel}</h2>
                    <p className="text-xs text-slate-500 dark:text-slate-400">
                      Compiler: <span className="font-mono">{selectedResume.compilerUsed}</span> · Pages: {selectedResume.pageCount} A4 · Overflow: {selectedResume.overflowDetected ? 'Detected' : 'None'}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    {selectedResume.metadataCleaned && (
                      <button
                        onClick={() => setViewCleaned(!viewCleaned)}
                        className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium dark:border-slate-700"
                      >
                        Showing: {viewCleaned ? 'Cleaned PDF' : 'Original PDF'}
                      </button>
                    )}
                    <button
                      onClick={handleCleanMetadata}
                      disabled={busy}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-indigo-500"
                    >
                      <Sparkles className="h-3.5 w-3.5" /> Clean Metadata & Re-Validate
                    </button>
                    <button
                      onClick={() => setShowTex(!showTex)}
                      className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium dark:border-slate-700"
                    >
                      <Code className="h-3.5 w-3.5" /> {showTex ? 'Preview PDF' : 'View .tex Source'}
                    </button>
                    <a
                      href={api.resumePdfUrl(selectedResume.id, viewCleaned && selectedResume.metadataCleaned, false)}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-emerald-500"
                    >
                      <Download className="h-3.5 w-3.5" /> Download PDF
                    </a>
                    <a
                      href={api.resumeTexUrl(selectedResume.id)}
                      className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium dark:border-slate-700"
                    >
                      <Download className="h-3.5 w-3.5" /> .tex
                    </a>
                  </div>
                </div>

                {showTex ? (
                  <pre className="max-h-[540px] overflow-auto rounded-lg border border-slate-200 bg-slate-950 p-4 font-mono text-xs text-slate-100 dark:border-slate-800">
                    {selectedResume.latexSource}
                  </pre>
                ) : (
                  <iframe
                    title="Resume PDF Preview"
                    src={api.resumePdfUrl(selectedResume.id, viewCleaned && selectedResume.metadataCleaned, true)}
                    className="w-full h-[560px] rounded-lg border border-slate-200 bg-slate-100 dark:border-slate-800"
                  />
                )}
              </div>

              {activeReport && (
                <ValidationReportCard
                  title={
                    viewCleaned && selectedResume.cleanedValidationReport
                      ? 'Technical Validation Report (Post-Metadata Cleaning)'
                      : 'Technical Validation Report (Initial Generated PDF)'
                  }
                  report={activeReport}
                />
              )}
            </>
          ) : (
            <div className="rounded-xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
              Select or generate a resume version to preview the single-page A4 PDF, inspect LaTeX source, clean metadata, and view the 13-point validation report.
            </div>
          )}

          {standaloneReport && (
            <ValidationReportCard title="External Uploaded PDF Validation Report" report={standaloneReport} />
          )}
        </div>
      </div>
    </div>
  );
};

const ValidationReportCard: React.FC<{ title: string; report: PdfValidationReport }> = ({ title, report }) => (
  <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-4 dark:border-slate-800 dark:bg-slate-900">
    <div className="flex flex-wrap items-center justify-between gap-2">
      <div>
        <h3 className="font-semibold text-sm flex items-center gap-2">
          <ShieldCheck className="h-4 w-4 text-emerald-500" /> {title}
        </h3>
        <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
          Pages: {report.pageCount} ({report.pageWidthPt} × {report.pageHeightPt} pt) · Extracted chars: {report.extractedCharCount} · Links: {report.extractedLinks.length} · Fonts: {report.fontNames.join(', ') || 'None'}
        </p>
      </div>
      <div className="flex items-center gap-2 text-xs font-mono">
        <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-emerald-600 dark:text-emerald-400">
          PASS {report.passedCount}
        </span>
        <span className="rounded-full bg-amber-500/15 px-2.5 py-0.5 text-amber-600 dark:text-amber-400">
          WARN {report.warningCount}
        </span>
        <span className="rounded-full bg-rose-500/15 px-2.5 py-0.5 text-rose-600 dark:text-rose-400">
          FAIL {report.failedCount}
        </span>
      </div>
    </div>

    <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
      {report.checks.map((chk) => (
        <div key={chk.id} className="rounded-lg border border-slate-200 p-2.5 text-xs dark:border-slate-800">
          <div className="flex items-center justify-between gap-2 font-medium">
            <span>{chk.name}</span>
            {chk.status === 'PASS' && (
              <span className="inline-flex items-center gap-1 text-emerald-600 dark:text-emerald-400 font-mono text-[11px]">
                <CheckCircle2 className="h-3.5 w-3.5" /> PASS
              </span>
            )}
            {chk.status === 'WARN' && (
              <span className="inline-flex items-center gap-1 text-amber-600 dark:text-amber-400 font-mono text-[11px]">
                <AlertTriangle className="h-3.5 w-3.5" /> WARN
              </span>
            )}
            {chk.status === 'FAIL' && (
              <span className="inline-flex items-center gap-1 text-rose-600 dark:text-rose-400 font-mono text-[11px]">
                <XCircle className="h-3.5 w-3.5" /> FAIL
              </span>
            )}
          </div>
          <p className="text-slate-500 dark:text-slate-400 mt-1">{chk.summary}</p>
          {chk.details.length > 0 && (
            <div className="mt-1 font-mono text-[10px] text-slate-400 truncate">
              {chk.details.join(' · ')}
            </div>
          )}
        </div>
      ))}
    </div>
  </div>
);
