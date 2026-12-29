import { useEffect, useState } from 'react';
import { CheckCircle2, Loader2, Play } from 'lucide-react';
import type { AndroidManifestSummary, SecurityTestResult } from '../types/prashna';

export function ReadinessInspector() {
  const [manifest, setManifest] = useState<AndroidManifestSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [activeCategory, setActiveCategory] = useState<string>('All');
  const [testsRunning, setTestsRunning] = useState(false);
  const [testResults, setTestResults] = useState<SecurityTestResult[] | null>(null);
  const [part3Running, setPart3Running] = useState(false);
  const [part3Results, setPart3Results] = useState<SecurityTestResult[] | null>(null);
  const [part4Running, setPart4Running] = useState(false);
  const [part4Results, setPart4Results] = useState<SecurityTestResult[] | null>(null);
  const [part5Running, setPart5Running] = useState(false);
  const [part5Results, setPart5Results] = useState<SecurityTestResult[] | null>(null);

  useEffect(() => {
    let active = true;
    fetch('/api/android/manifest')
      .then((res) => {
        if (!res.ok) throw new Error('Unable to inspect Android project manifest.');
        return res.json();
      })
      .then((data) => {
        if (active) setManifest(data);
      })
      .catch((err) => {
        if (active) setError(err instanceof Error ? err.message : 'Load error.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  async function runPart2Tests() {
    setTestsRunning(true);
    try {
      const res = await fetch('/api/security/run-part2-tests', { method: 'POST' });
      const data = await res.json();
      setTestResults(data.results || []);
    } catch {
      setError('Unable to run Part 2 security verification suite.');
    } finally {
      setTestsRunning(false);
    }
  }

  async function runPart3Tests() {
    setPart3Running(true);
    try {
      const res = await fetch('/api/security/run-part3-tests', { method: 'POST' });
      const data = await res.json();
      setPart3Results(data.results || []);
    } catch {
      setError('Unable to run Part 3 community & privacy verification suite.');
    } finally {
      setPart3Running(false);
    }
  }

  async function runPart4Tests() {
    setPart4Running(true);
    try {
      const res = await fetch('/api/security/run-part4-tests', { method: 'POST' });
      const data = await res.json();
      setPart4Results(data.results || []);
    } catch {
      setError('Unable to run Part 4 project assessment verification suite.');
    } finally {
      setPart4Running(false);
    }
  }

  async function runPart5Tests() {
    setPart5Running(true);
    try {
      const res = await fetch('/api/security/run-part5-tests', { method: 'POST' });
      const data = await res.json();
      setPart5Results(data.results || []);
    } catch {
      setError('Unable to run Part 5 administration & security readiness suite.');
    } finally {
      setPart5Running(false);
    }
  }

  if (loading) {
    return (
      <div className="py-16 flex flex-col items-center gap-3 text-[#64748B] dark:text-[#94A3B8]">
        <Loader2 className="w-5 h-5 animate-spin" />
        <span className="text-sm">Scanning native Android module structure…</span>
      </div>
    );
  }

  if (error || !manifest) {
    return (
      <div className="rounded-2xl border border-red-500/30 bg-red-500/10 p-5 text-sm text-red-700 dark:text-red-300">
        {error || 'Android manifest unavailable.'}
      </div>
    );
  }

  const categories = ['All', ...Object.keys(manifest.categoryCounts).sort()];
  const visibleFiles =
    activeCategory === 'All'
      ? manifest.files
      : manifest.files.filter((f) => f.category === activeCategory);

  return (
    <div className="space-y-8">
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        {[
          { label: 'Package ID', value: manifest.packageId },
          { label: 'Android Project Files', value: String(manifest.totalFiles) },
          { label: 'Kotlin Source Files', value: String(manifest.kotlinFiles) },
          { label: 'Source Size', value: `${(manifest.totalBytes / 1024).toFixed(1)} KB` },
        ].map((stat) => (
          <div key={stat.label} className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-4">
            <p className="text-xs text-[#64748B] dark:text-[#94A3B8]">{stat.label}</p>
            <p className="mt-1.5 text-lg font-bold font-mono tabular-nums text-[#111827] dark:text-[#F1F5F9]">{stat.value}</p>
          </div>
        ))}
      </div>

      {/* Live 12-Case Part 2 Test Runner */}
      <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h3 className="text-base font-bold text-[#111827] dark:text-[#F1F5F9]">Part 2 Security &amp; Flow Verification Suite (12 Tests)</h3>
            <p className="text-xs text-[#64748B] dark:text-[#94A3B8] mt-1">Runs live backend checks mirroring Kotlin AuthSessionState, salted SHA-256 OTP verification, faculty approval locks, and cross-college isolation.</p>
          </div>
          <button
            type="button"
            disabled={testsRunning}
            onClick={runPart2Tests}
            className="px-4 py-2 rounded-lg bg-[#273B7A] dark:bg-[#9EB2FF] text-white dark:text-[#0B1020] text-xs font-semibold inline-flex items-center gap-2 disabled:opacity-50"
          >
            {testsRunning ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
            <span>Run 12 verification tests</span>
          </button>
        </div>

        {testResults && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5 pt-2">
            {testResults.map((t) => (
              <div key={t.id} className="rounded-xl border border-[#E2E8F0] dark:border-[#283352] p-3 flex items-start gap-2.5 text-xs">
                <CheckCircle2 className={`w-4 h-4 shrink-0 mt-0.5 ${t.passed ? 'text-[#047857] dark:text-[#34D399]' : 'text-red-500'}`} />
                <div>
                  <p className="font-semibold text-[#111827] dark:text-[#F1F5F9]">{String(t.id).padStart(2, '0')}. {t.name}</p>
                  <p className="text-[#64748B] dark:text-[#94A3B8] mt-0.5">{t.detail}</p>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Live 15-Case Part 3 Test Runner */}
      <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h3 className="text-base font-bold text-[#111827] dark:text-[#F1F5F9]">Part 3 Anonymous Q&amp;A &amp; Privacy Suite (15 Tests)</h3>
            <p className="text-xs text-[#64748B] dark:text-[#94A3B8] mt-1">Verifies HMAC alias consistency, zero PII leakage, faculty disclosure audit gates, vote deduplication, upload safety, and cross-college isolation.</p>
          </div>
          <button
            type="button"
            disabled={part3Running}
            onClick={runPart3Tests}
            className="px-4 py-2 rounded-lg bg-[#273B7A] dark:bg-[#9EB2FF] text-white dark:text-[#0B1020] text-xs font-semibold inline-flex items-center gap-2 disabled:opacity-50"
          >
            {part3Running ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
            <span>Run 15 Q&amp;A tests</span>
          </button>
        </div>

        {part3Results && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5 pt-2">
            {part3Results.map((t) => (
              <div key={t.id} className="rounded-xl border border-[#E2E8F0] dark:border-[#283352] p-3 flex items-start gap-2.5 text-xs">
                <CheckCircle2 className={`w-4 h-4 shrink-0 mt-0.5 ${t.passed ? 'text-[#047857] dark:text-[#34D399]' : 'text-red-500'}`} />
                <div>
                  <p className="font-semibold text-[#111827] dark:text-[#F1F5F9]">{String(t.id).padStart(2, '0')}. {t.name}</p>
                  <p className="text-[#64748B] dark:text-[#94A3B8] mt-0.5">{t.detail}</p>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Live 17-Case Part 4 Test Runner */}
      <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h3 className="text-base font-bold text-[#111827] dark:text-[#F1F5F9]">Part 4 Project Assessment &amp; Confidential Peer Suite (17 Tests)</h3>
            <p className="text-xs text-[#64748B] dark:text-[#94A3B8] mt-1">Checks project lifecycle, evidence versioning &amp; SHA-256 integrity, assigned-faculty approvals, self-eval &amp; duplicate blocking, evaluator anonymity, k-anonymity threshold, and audit logs.</p>
          </div>
          <button
            type="button"
            disabled={part4Running}
            onClick={runPart4Tests}
            className="px-4 py-2 rounded-lg bg-[#273B7A] dark:bg-[#9EB2FF] text-white dark:text-[#0B1020] text-xs font-semibold inline-flex items-center gap-2 disabled:opacity-50"
          >
            {part4Running ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
            <span>Run 17 assessment tests</span>
          </button>
        </div>

        {part4Results && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5 pt-2">
            {part4Results.map((t) => (
              <div key={t.id} className="rounded-xl border border-[#E2E8F0] dark:border-[#283352] p-3 flex items-start gap-2.5 text-xs">
                <CheckCircle2 className={`w-4 h-4 shrink-0 mt-0.5 ${t.passed ? 'text-[#047857] dark:text-[#34D399]' : 'text-red-500'}`} />
                <div>
                  <p className="font-semibold text-[#111827] dark:text-[#F1F5F9]">{String(t.id).padStart(2, '0')}. {t.name}</p>
                  <p className="text-[#64748B] dark:text-[#94A3B8] mt-0.5">{t.detail}</p>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Live 12-Case Part 5 Test Runner */}
      <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h3 className="text-base font-bold text-[#111827] dark:text-[#F1F5F9]">Part 5 Administration, Security &amp; Release Suite (12 Tests)</h3>
            <p className="text-xs text-[#64748B] dark:text-[#94A3B8] mt-1">Verifies single super-admin claim RBAC, read-only restriction enforcement, moderation audits, notification deduplication, cross-college search isolation, hardened rules on disk, and release/R8 hygiene.</p>
          </div>
          <button
            type="button"
            disabled={part5Running}
            onClick={runPart5Tests}
            className="px-4 py-2 rounded-lg bg-[#273B7A] dark:bg-[#9EB2FF] text-white dark:text-[#0B1020] text-xs font-semibold inline-flex items-center gap-2 disabled:opacity-50"
          >
            {part5Running ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
            <span>Run 12 release tests</span>
          </button>
        </div>

        {part5Results && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5 pt-2">
            {part5Results.map((t) => (
              <div key={t.id} className="rounded-xl border border-[#E2E8F0] dark:border-[#283352] p-3 flex items-start gap-2.5 text-xs">
                <CheckCircle2 className={`w-4 h-4 shrink-0 mt-0.5 ${t.passed ? 'text-[#047857] dark:text-[#34D399]' : 'text-red-500'}`} />
                <div>
                  <p className="font-semibold text-[#111827] dark:text-[#F1F5F9]">{String(t.id).padStart(2, '0')}. {t.name}</p>
                  <p className="text-[#64748B] dark:text-[#94A3B8] mt-0.5">{t.detail}</p>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Collections & Security Rules Summary */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-6 space-y-3">
          <h3 className="text-base font-bold text-[#111827] dark:text-[#F1F5F9]">Firestore Collections (Parts 1–5)</h3>
          <div className="flex flex-wrap gap-2 text-xs font-mono text-[#475569] dark:text-[#CBD5E1]">
            {[
              'users', 'users/private/info', 'users/authored_items', 'admins', 'colleges', 'departments', 'courses',
              'college_domains', 'memberships', 'verification_requests', 'faculty_approvals',
              'questions', 'question_drafts', 'answers', 'comments', 'votes', 'bookmarks',
              'reports', 'anonymous_identities', 'confidential_author_mappings',
              'identity_access_logs', 'notifications', 'user_notification_preferences',
              'projects', 'project_members', 'project_milestones', 'project_submissions',
              'submission_evidence', 'faculty_assignments', 'submission_approvals',
              'assessment_criteria', 'peer_assessment_campaigns', 'peer_assessment_assignments',
              'peer_assessments', 'confidential_evaluator_mappings', 'assessment_results',
              'project_activity_logs', 'moderation_actions', 'security_audit_logs', 'platform_settings',
            ].map((col) => (
              <span key={col} className="border-b border-[#D9DFEC] dark:border-[#283352] pb-0.5">{col}</span>
            ))}
          </div>
        </div>
        <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-6 space-y-2.5">
          <h3 className="text-base font-bold text-[#111827] dark:text-[#F1F5F9]">Security Enforcement</h3>
          <p className="text-xs text-[#475569] dark:text-[#CBD5E1] leading-relaxed">
            Single <span className="font-mono">platformAdmin</span> super-admin claim governs <span className="font-mono">moderation_actions</span>, <span className="font-mono">security_audit_logs</span>, and <span className="font-mono">platform_settings</span>. Immediate <span className="font-mono">RESTRICTED_READ_ONLY</span> blocks Firestore writes (<span className="font-mono">isNotRestricted()</span>) and Storage uploads (<span className="font-mono">isNotRestrictedClaim()</span>) while preserving read access. Zero <span className="font-mono">authorUid</span> / <span className="font-mono">evaluatorUid</span> leak to public collections, and Part 2 <span className="font-mono">faculty_approvals</span> stays separate from Part 4 <span className="font-mono">submission_approvals</span>.
          </p>
        </div>
      </div>

      {/* Filterable File Inventory */}
      <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] overflow-hidden">
        <div className="p-4 border-b border-[#E2E8F0] dark:border-[#283352] flex flex-wrap items-center justify-between gap-3">
          <h3 className="text-sm font-bold text-[#111827] dark:text-[#F1F5F9]">Native Android Project Inventory</h3>
          <div className="flex flex-wrap gap-1.5">
            {categories.map((cat) => (
              <button key={cat} type="button" onClick={() => setActiveCategory(cat)} className={`px-2.5 py-1 text-xs font-medium rounded-lg whitespace-nowrap ${activeCategory === cat ? 'bg-[#273B7A] dark:bg-[#9EB2FF] text-white dark:text-[#0B1020]' : 'bg-[#EEF1F8] dark:bg-[#1B2440] text-[#475569] dark:text-[#CBD5E1]'}`}>
                {cat}
              </button>
            ))}
          </div>
        </div>
        <div className="max-h-[380px] overflow-y-auto divide-y divide-[#E2E8F0] dark:divide-[#283352]">
          {visibleFiles.map((file) => (
            <div key={file.path} className="px-4 py-2.5 flex items-center justify-between gap-4 text-xs">
              <span className="font-mono text-[#111827] dark:text-[#F1F5F9] truncate">{file.path}</span>
              <span className="text-[#64748B] dark:text-[#94A3B8] tabular-nums shrink-0">{file.category} · {(file.bytes / 1024).toFixed(1)} KB</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
