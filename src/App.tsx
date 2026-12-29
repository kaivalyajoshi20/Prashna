import { useEffect, useState } from 'react';
import { Moon, Sun, Wifi, WifiOff } from 'lucide-react';
import { AndroidScreenPreview } from './components/AndroidScreenPreview';
import { DocumentAnalyzer } from './components/DocumentAnalyzer';
import { ReadinessInspector } from './components/ReadinessInspector';
import type { PreviewSessionState, ScreenId, WorkbenchTab } from './types/prashna';

const SCREEN_LIST: Array<{ id: ScreenId; label: string; group: string }> = [
  { id: 'splash', label: '01. Splash Screen', group: 'Entry' },
  { id: 'welcome', label: '02. Welcome & Onboarding', group: 'Entry' },
  { id: 'login', label: '03. Login Screen', group: 'Auth' },
  { id: 'google-auth', label: '04. Google Auth & Switch', group: 'Auth' },
  { id: 'registration', label: '05. Registration', group: 'Auth' },
  { id: 'email-verification', label: '06. College Email Verification', group: 'Verify' },
  { id: 'verification-status', label: '07. Verification Status', group: 'Verify' },
  { id: 'account-type', label: '08. Account Type Selection', group: 'Ecosystem' },
  { id: 'college-selection', label: '09. College Selection', group: 'Ecosystem' },
  { id: 'department-selection', label: '10. Department Selection', group: 'Ecosystem' },
  { id: 'course-selection', label: '11. Course Selection', group: 'Ecosystem' },
  { id: 'academic-year', label: '12. Academic Year', group: 'Ecosystem' },
  { id: 'student-onboarding', label: '13. Student Onboarding', group: 'Role' },
  { id: 'faculty-onboarding', label: '14. Faculty Onboarding', group: 'Role' },
  { id: 'profile-creation', label: '15. Profile Creation', group: 'Profile' },
  { id: 'dashboard', label: '16. Dashboard Placeholder', group: 'Core' },
  { id: 'profile', label: '17. User Profile & Edit', group: 'Core' },
  { id: 'settings', label: '18. Account Settings', group: 'Core' },
  { id: 'qa-feed', label: '19. Main Question Feed', group: 'Q&A' },
  { id: 'ask-question', label: '20. Ask a Question', group: 'Q&A' },
  { id: 'question-detail', label: '21. Question Detail & Answers', group: 'Q&A' },
  { id: 'submit-answer', label: '22. Answer Submission', group: 'Q&A' },
  { id: 'comments-thread', label: '23. Comments & Replies', group: 'Q&A' },
  { id: 'search-questions', label: '24. Search Questions', group: 'Discover' },
  { id: 'filter-questions', label: '25. Filter Feed', group: 'Discover' },
  { id: 'bookmarks', label: '26. Bookmarks', group: 'Discover' },
  { id: 'subject-feed', label: '27. Subject-Based Feed', group: 'Discover' },
  { id: 'department-feed', label: '28. Department-Based Feed', group: 'Discover' },
  { id: 'notifications', label: '29. Notifications & Prefs', group: 'Engage' },
  { id: 'report-content', label: '30. Report Content', group: 'Safety' },
  { id: 'project-dashboard', label: '31. Project Dashboard', group: 'Projects' },
  { id: 'create-project', label: '32. Create Project', group: 'Projects' },
  { id: 'project-details', label: '33. Project Details', group: 'Projects' },
  { id: 'team-management', label: '34. Team Management', group: 'Projects' },
  { id: 'project-milestones', label: '35. Project Milestones', group: 'Projects' },
  { id: 'evidence-submission', label: '36. Evidence Submission', group: 'Evidence' },
  { id: 'submission-history', label: '37. Submission History', group: 'Evidence' },
  { id: 'faculty-approval-dashboard', label: '38. Faculty Approval Queue', group: 'Approval' },
  { id: 'evidence-review', label: '39. Evidence Review', group: 'Approval' },
  { id: 'approval-decision', label: '40. Approval / Rejection', group: 'Approval' },
  { id: 'peer-assessment-dashboard', label: '41. Peer Assessment Hub', group: 'Peer' },
  { id: 'peer-evaluation-form', label: '42. Peer Evaluation Form', group: 'Peer' },
  { id: 'assessment-results', label: '43. Assessment Results', group: 'Peer' },
  { id: 'faculty-evaluation-dashboard', label: '44. Faculty Evaluation View', group: 'Peer' },
  { id: 'project-progress-timeline', label: '45. Progress Timeline', group: 'Audit' },
  { id: 'admin-dashboard', label: '46. Admin Dashboard', group: 'Admin' },
  { id: 'admin-colleges', label: '47. Colleges & Domains', group: 'Admin' },
  { id: 'admin-faculty-approvals', label: '48. Faculty Approvals', group: 'Admin' },
  { id: 'admin-user-moderation', label: '49. User Moderation', group: 'Admin' },
  { id: 'admin-content-moderation', label: '50. Content Moderation', group: 'Admin' },
  { id: 'admin-moderation-history', label: '51. Moderation History', group: 'Admin' },
  { id: 'admin-security-logs', label: '52. Security Audit Logs', group: 'Admin' },
  { id: 'admin-platform-settings', label: '53. Platform Settings', group: 'Admin' },
  { id: 'global-search', label: '54. Global Campus Search', group: 'Platform' },
  { id: 'unified-notifications', label: '55. Unified Notifications', group: 'Platform' },
];

export default function App() {
  const [darkMode, setDarkMode] = useState<boolean>(() => {
    try {
      return localStorage.getItem('prashna_theme') === 'dark';
    } catch {
      return false;
    }
  });
  const [activeTab, setActiveTab] = useState<WorkbenchTab>('preview');
  const [activeScreen, setActiveScreen] = useState<ScreenId>('admin-dashboard');
  const [toast, setToast] = useState<string | null>(null);

  const [session, setSession] = useState<PreviewSessionState>({
    isOnline: true,
    simulateLoading: false,
    role: 'STUDENT',
    facultyApproved: false,
    emailVerified: false,
    verificationState: 'UNVERIFIED',
    displayName: 'Aarav Kulkarni',
    bio: 'Systems & ML undergraduate',
    collegeId: 'iitb',
    collegeName: 'Indian Institute of Technology Bombay',
    departmentId: 'iitb_cse',
    department: 'Computer Science & Engineering',
    courseId: 'iitb_btech_cs',
    courseName: 'B.Tech Computer Science',
    academicYear: '3rd Year',
    collegeEmail: 'aarav.kulkarni@iitb.ac.in',
    googleEmail: 'aarav.k@gmail.com',
    designation: 'Assistant Professor',
    employeeId: 'FAC-2026-109',
    notificationsOptIn: true,
    securityAlertsOptIn: true,
  });

  useEffect(() => {
    document.documentElement.classList.toggle('dark', darkMode);
    try {
      localStorage.setItem('prashna_theme', darkMode ? 'dark' : 'light');
    } catch {
      // Ignore storage failures
    }
  }, [darkMode]);

  function showToast(message: string) {
    setToast(message);
    window.setTimeout(() => {
      setToast((current) => (current === message ? null : current));
    }, 3200);
  }

  function updateSession(patch: Partial<PreviewSessionState>) {
    setSession((prev) => ({ ...prev, ...patch }));
  }

  return (
    <div className="min-h-screen bg-[#F7F8FC] dark:bg-[#0B1020] text-[#111827] dark:text-[#F1F5F9] transition-colors">
      <header className="sticky top-0 z-30 border-b border-[#D9DFEC] dark:border-[#283352] bg-[#F7F8FC]/95 dark:bg-[#0B1020]/95 backdrop-blur-md">
        <div className="max-w-7xl mx-auto px-6 h-16 flex items-center justify-between gap-8">
          <button
            type="button"
            onClick={() => setActiveTab('preview')}
            className="text-lg font-bold tracking-tight whitespace-nowrap shrink-0"
          >
            PRASHNA
          </button>

          <nav className="flex items-center gap-6 text-sm font-medium">
            {[
              { id: 'preview' as const, label: 'Screen Preview' },
              { id: 'docs' as const, label: 'Doc Analyzer' },
              { id: 'readiness' as const, label: 'Readiness' },
            ].map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => setActiveTab(item.id)}
                className={`py-1 whitespace-nowrap shrink-0 border-b-2 transition-colors ${
                  activeTab === item.id
                    ? 'border-[#273B7A] dark:border-[#9EB2FF] text-[#111827] dark:text-[#F1F5F9]'
                    : 'border-transparent text-[#475569] dark:text-[#94A3B8] hover:text-[#111827] dark:hover:text-[#F1F5F9]'
                }`}
              >
                {item.label}
              </button>
            ))}
          </nav>

          <button
            type="button"
            onClick={() => setDarkMode((prev) => !prev)}
            className="px-4 py-2 rounded-lg text-xs font-semibold border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] text-[#111827] dark:text-[#F1F5F9] hover:bg-[#EEF1F8] dark:hover:bg-[#1B2440] transition-colors inline-flex items-center gap-2 whitespace-nowrap shrink-0"
          >
            {darkMode ? <Sun className="w-3.5 h-3.5" /> : <Moon className="w-3.5 h-3.5" />}
            <span>{darkMode ? 'Light theme' : 'Dark theme'}</span>
          </button>
        </div>
      </header>

      <main className="max-w-7xl mx-auto px-6 py-10">
        {activeTab === 'preview' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-10 items-start">
            <div className="lg:col-span-5 space-y-6">
              <div>
                <h1 className="text-3xl font-bold tracking-tight text-balance leading-tight">
                  PRASHNA Complete — Administration, Security &amp; Release Readiness
                </h1>
                <p className="mt-2.5 text-sm leading-relaxed text-[#475569] dark:text-[#CBD5E1]">
                  All five parts integrated inside <span className="font-mono text-xs">/android</span>: Google Auth &amp; OTP verification, anonymous Q&amp;A, project evidence &amp; k-anonymous peer evaluation, single super-admin governance, immediate read-only restriction enforcement, R8 release configuration, and full documentation.
                </p>
                <p className="mt-3 text-xs text-[#64748B] dark:text-[#94A3B8]">
                  Parts 1–5 unified · 55 Compose screens · Hardened Firestore &amp; Storage rules · Cloud Functions v2
                </p>
              </div>

              <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] overflow-hidden">
                <div className="px-4 py-3 border-b border-[#E2E8F0] dark:border-[#283352] text-xs font-semibold text-[#64748B] dark:text-[#94A3B8]">
                  Screens (55 Parts 1–5 routes)
                </div>
                <div className="max-h-[380px] overflow-y-auto divide-y divide-[#E2E8F0] dark:divide-[#283352]">
                  {SCREEN_LIST.map((item) => {
                    const selected = activeScreen === item.id;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => setActiveScreen(item.id)}
                        className={`w-full px-4 py-2.5 flex items-center justify-between text-left text-xs transition-colors ${
                          selected
                            ? 'bg-[#EEF1F8] dark:bg-[#1B2440] text-[#273B7A] dark:text-[#9EB2FF] font-semibold'
                            : 'text-[#111827] dark:text-[#E2E8F0] hover:bg-[#F7F8FC] dark:hover:bg-[#1B2440]/50'
                        }`}
                      >
                        <span className="truncate">{item.label}</span>
                        <span className="text-[11px] font-normal text-[#64748B] dark:text-[#94A3B8] shrink-0">{item.group}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-4 space-y-3">
                <p className="text-xs font-semibold text-[#64748B] dark:text-[#94A3B8]">Preview state toggles</p>
                <div className="grid grid-cols-2 gap-2.5">
                  <button
                    type="button"
                    onClick={() => updateSession({ isOnline: !session.isOnline })}
                    className={`h-10 rounded-xl border text-xs font-semibold flex items-center justify-center gap-2 ${
                      session.isOnline ? 'border-[#D9DFEC] dark:border-[#283352]' : 'border-[#B45309] bg-[#FFE6C2] text-[#3E1C00]'
                    }`}
                  >
                    {session.isOnline ? <Wifi className="w-3.5 h-3.5" /> : <WifiOff className="w-3.5 h-3.5" />}
                    <span>{session.isOnline ? 'Online' : 'Offline'}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => updateSession({ simulateLoading: !session.simulateLoading })}
                    className={`h-10 rounded-xl border text-xs font-semibold ${
                      session.simulateLoading ? 'border-[#273B7A] bg-[#273B7A] text-white dark:border-[#9EB2FF] dark:bg-[#9EB2FF] dark:text-[#0B1020]' : 'border-[#D9DFEC] dark:border-[#283352]'
                    }`}
                  >
                    {session.simulateLoading ? 'Loading on' : 'Simulate loading'}
                  </button>
                </div>
                <div className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-[#EEF1F8] dark:bg-[#1B2440]">
                  {(['STUDENT', 'FACULTY'] as const).map((r) => (
                    <button key={r} type="button" onClick={() => updateSession({ role: r })} className={`py-2 text-xs font-semibold rounded-lg ${session.role === r ? 'bg-white dark:bg-[#131A2E] text-[#111827] dark:text-[#F1F5F9] shadow-sm' : 'text-[#64748B] dark:text-[#94A3B8]'}`}>
                      {r === 'STUDENT' ? 'Student role' : 'Faculty role'}
                    </button>
                  ))}
                </div>
              </div>
            </div>

            <div className="lg:col-span-7 flex justify-center">
              <AndroidScreenPreview
                activeScreen={activeScreen}
                onSelectScreen={setActiveScreen}
                session={session}
                onUpdateSession={updateSession}
                phoneDark={darkMode}
                onTogglePhoneDark={() => setDarkMode((prev) => !prev)}
                onToast={showToast}
              />
            </div>
          </div>
        )}

        {activeTab === 'docs' && <DocumentAnalyzer />}
        {activeTab === 'readiness' && <ReadinessInspector />}
      </main>

      {toast && (
        <div role="status" className="fixed bottom-5 right-5 z-50 rounded-xl border border-[#D9DFEC] dark:border-[#283352] bg-[#111827] dark:bg-[#F1F5F9] text-white dark:text-[#0B1020] px-4 py-2.5 text-xs font-medium shadow-lg">
          {toast}
        </div>
      )}
    </div>
  );
}
