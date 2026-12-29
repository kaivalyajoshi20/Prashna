import { useState } from 'react';
import {
  ArrowLeft,
  CheckCircle2,
  ChevronRight,
  CloudOff,
  FolderKanban,
  Hourglass,
  LayoutDashboard,
  Loader2,
  LogOut,
  MailCheck,
  MessageSquare,
  Settings as SettingsIcon,
  ShieldCheck,
  User,
  AlertTriangle,
} from 'lucide-react';
import { CommunityScreenPreview } from './CommunityScreenPreview';
import { ProjectScreenPreview } from './ProjectScreenPreview';
import { AdminPlatformPreview } from './AdminPlatformPreview';
import type { PreviewSessionState, ScreenId } from '../types/prashna';

interface Props {
  activeScreen: ScreenId;
  onSelectScreen: (screen: ScreenId) => void;
  session: PreviewSessionState;
  onUpdateSession: (patch: Partial<PreviewSessionState>) => void;
  phoneDark: boolean;
  onTogglePhoneDark: () => void;
  onToast: (message: string) => void;
}

const ONBOARDING_SLIDES = [
  {
    title: 'Verified campus identity',
    body: 'Sign in with Google and confirm your college email separately. Domain checks and role privileges are enforced on the server.',
  },
  {
    title: 'Multi-college ecosystem',
    body: 'Memberships bind strictly to verified colleges, departments, courses, and academic years to prevent cross-college access.',
  },
  {
    title: 'Role-based academic trust',
    body: 'Faculty permissions require trusted allowlist verification or administrator approval before privileged views unlock.',
  },
];

const COLLEGES = [
  {
    id: 'iitb',
    code: 'IITB',
    name: 'Indian Institute of Technology Bombay',
    city: 'Mumbai',
    departments: [
      { id: 'iitb_cse', code: 'CSE', name: 'Computer Science & Engineering' },
      { id: 'iitb_ee', code: 'EE', name: 'Electrical Engineering' },
    ],
    courses: [
      { id: 'iitb_btech_cs', deptId: 'iitb_cse', code: 'BTECH-CS', name: 'B.Tech Computer Science', years: 4 },
      { id: 'iitb_mtech_ai', deptId: 'iitb_cse', code: 'MTECH-AI', name: 'M.Tech Artificial Intelligence', years: 2 },
      { id: 'iitb_btech_ee', deptId: 'iitb_ee', code: 'BTECH-EE', name: 'B.Tech Electrical Engineering', years: 4 },
    ],
  },
  {
    id: 'mit_pune',
    code: 'MIT-WPU',
    name: 'MIT World Peace University',
    city: 'Pune',
    departments: [
      { id: 'mit_cse', code: 'CSE', name: 'School of Computer Engineering' },
      { id: 'mit_mech', code: 'ME', name: 'Mechanical Engineering' },
    ],
    courses: [
      { id: 'mit_btech_cs', deptId: 'mit_cse', code: 'BTECH-CS', name: 'B.Tech CSE', years: 4 },
      { id: 'mit_btech_me', deptId: 'mit_mech', code: 'BTECH-ME', name: 'B.Tech Mechanical', years: 4 },
    ],
  },
];

const ACADEMIC_YEARS = ['1st Year', '2nd Year', '3rd Year', '4th Year', 'Postgraduate', 'Doctoral'];

const EMBLEM_SRC = '/src/assets/images/prashna_emblem_mark_1798565402396.jpg';
const CAMPUS_HERO_SRC = '/src/assets/images/prashna_campus_hero_1798565403330.jpg';

export function AndroidScreenPreview({
  activeScreen,
  onSelectScreen,
  session,
  onUpdateSession,
  phoneDark,
  onTogglePhoneDark,
  onToast,
}: Props) {
  const [slideIndex, setSlideIndex] = useState(0);
  const [emailInput, setEmailInput] = useState(session.collegeEmail);
  const [emailFeedback, setEmailFeedback] = useState<{ ok: boolean; text: string } | null>(null);
  const [codeSent, setCodeSent] = useState(false);
  const [otpInput, setOtpInput] = useState('');
  const [checkingDomain, setCheckingDomain] = useState(false);
  const [showSignOutModal, setShowSignOutModal] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);
  const [authLoading, setAuthLoading] = useState(false);
  const [profileName, setProfileName] = useState(session.displayName);
  const [profileBio, setProfileBio] = useState(session.bio);
  const [emblemFailed, setEmblemFailed] = useState(false);
  const [heroFailed, setHeroFailed] = useState(false);

  const selectedCollege = COLLEGES.find((c) => c.id === session.collegeId) || COLLEGES[0];
  const deptCourses = selectedCollege.courses.filter((c) => c.deptId === session.departmentId);

  const bg = phoneDark ? 'bg-[#0B1020] text-[#F1F5F9]' : 'bg-[#F7F8FC] text-[#111827]';
  const card = phoneDark ? 'bg-[#131A2E] border-[#283352] text-[#F1F5F9]' : 'bg-white border-[#D9DFEC] text-[#111827]';
  const subtle = phoneDark ? 'text-[#CBD5E1]' : 'text-[#475569]';
  const muted = phoneDark ? 'text-[#94A3B8]' : 'text-[#64748B]';
  const primaryBtn = phoneDark
    ? 'bg-[#9EB2FF] text-[#0B1020] hover:bg-[#b5c4ff]'
    : 'bg-[#273B7A] text-white hover:bg-[#1e2e61]';
  const outlineBtn = phoneDark
    ? 'border-[#283352] text-[#F1F5F9] hover:bg-[#1B2440]'
    : 'border-[#D9DFEC] text-[#111827] hover:bg-[#EEF1F8]';
  const inputCls = phoneDark
    ? 'bg-[#0B1020] border-[#283352] text-[#F1F5F9] placeholder-[#64748B] focus:border-[#9EB2FF]'
    : 'bg-white border-[#D9DFEC] text-[#111827] placeholder-[#94A3B8] focus:border-[#273B7A]';

  async function handleCheckAndSendCode() {
    if (!session.isOnline) {
      setEmailFeedback({ ok: false, text: 'You are offline. Reconnect to verify your college email.' });
      return;
    }
    setCheckingDomain(true);
    setEmailFeedback(null);
    try {
      const response = await fetch('/api/verification/check-domain', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: emailInput, role: session.role }),
      });
      const data = await response.json();
      if (!response.ok || !data.validSyntax || !data.allowedDomain) {
        onUpdateSession({ emailVerified: false, verificationState: 'UNVERIFIED' });
        setEmailFeedback({ ok: false, text: data.message || 'Enter an approved institutional email.' });
      } else {
        setCodeSent(true);
        onUpdateSession({
          collegeEmail: emailInput.trim().toLowerCase(),
          verificationState: 'PENDING',
          emailVerified: false,
        });
        setEmailFeedback({ ok: true, text: `${data.message} (Domain: ${data.domain})` });
        onToast('OTP verification dispatched (preview simulation).');
      }
    } catch {
      setEmailFeedback({ ok: false, text: 'Could not reach verification endpoint.' });
    } finally {
      setCheckingDomain(false);
    }
  }

  function handleConfirmOtp() {
    if (otpInput.trim() === '000000') {
      onUpdateSession({ emailVerified: false, verificationState: 'EXPIRED' });
      setEmailFeedback({ ok: false, text: 'This verification code has expired. Request a new code.' });
      onToast('Simulated expired OTP rejection.');
      return;
    }
    if (!/^\d{6}$/.test(otpInput.trim())) {
      setEmailFeedback({ ok: false, text: 'Enter a 6-digit numeric code (use 000000 to test expired state).' });
      return;
    }
    onUpdateSession({
      emailVerified: true,
      verificationState: 'VERIFIED',
      collegeEmail: emailInput.trim().toLowerCase(),
    });
    setEmailFeedback({ ok: true, text: 'College email ownership verified.' });
    onToast('College email verified. Choose your campus role.');
    onSelectScreen('account-type');
  }

  function handleSimulateGoogleAuth(switchAccount = false) {
    if (!session.isOnline) {
      setAuthError('No internet connection. Reconnect and try again.');
      return;
    }
    setAuthError(null);
    setAuthLoading(true);
    window.setTimeout(() => {
      setAuthLoading(false);
      if (switchAccount) {
        onUpdateSession({ emailVerified: false, verificationState: 'UNVERIFIED' });
        onToast('Switched Google account — college email must be verified separately.');
        onSelectScreen('registration');
      } else {
        onToast('Google Credential Manager authenticated.');
        onSelectScreen(session.emailVerified ? 'dashboard' : 'registration');
      }
    }, 550);
  }

  function handleSaveProfile(finishSetup = false) {
    if (profileName.trim().length < 2) {
      onToast('Full name must be at least 2 characters.');
      return;
    }
    if (profileBio.length > 300) {
      onToast('Bio must be 300 characters or fewer.');
      return;
    }
    onUpdateSession({ displayName: profileName.trim(), bio: profileBio.trim() });
    onToast(finishSetup ? 'Profile created. Entering dashboard.' : 'Permitted profile fields saved.');
    if (finishSetup) onSelectScreen('dashboard');
  }

  const PART3_SCREENS = new Set<ScreenId>([
    'qa-feed', 'ask-question', 'question-detail', 'submit-answer',
    'comments-thread', 'search-questions', 'filter-questions',
    'bookmarks', 'subject-feed', 'department-feed', 'notifications', 'report-content',
  ]);
  const PART4_SCREENS = new Set<ScreenId>([
    'project-dashboard', 'create-project', 'project-details', 'team-management',
    'project-milestones', 'evidence-submission', 'submission-history',
    'faculty-approval-dashboard', 'evidence-review', 'approval-decision',
    'peer-assessment-dashboard', 'peer-evaluation-form', 'assessment-results',
    'faculty-evaluation-dashboard', 'project-progress-timeline',
  ]);
  const PART5_SCREENS = new Set<ScreenId>([
    'admin-dashboard', 'admin-colleges', 'admin-faculty-approvals',
    'admin-user-moderation', 'admin-content-moderation', 'admin-moderation-history',
    'admin-security-logs', 'admin-platform-settings', 'global-search', 'unified-notifications',
  ]);
  const isPart3Screen = PART3_SCREENS.has(activeScreen);
  const isPart4Screen = PART4_SCREENS.has(activeScreen);
  const isPart5Screen = PART5_SCREENS.has(activeScreen);
  const showBottomNav = activeScreen === 'dashboard' || activeScreen === 'qa-feed' || activeScreen === 'project-dashboard' || activeScreen === 'admin-dashboard' || activeScreen === 'profile' || activeScreen === 'settings';

  return (
    <div className="flex flex-col items-center">
      <div
        className={`relative w-full max-w-[392px] h-[760px] rounded-[36px] border-[8px] border-[#1E293B] ${
          phoneDark ? 'bg-[#0B1020]' : 'bg-[#F7F8FC]'
        } shadow-2xl overflow-hidden flex flex-col`}
      >
        <div
          className={`flex items-center justify-between px-6 pt-3 pb-2 text-[11px] font-medium tabular-nums shrink-0 ${
            phoneDark ? 'bg-[#0B1020] text-[#CBD5E1]' : 'bg-[#F7F8FC] text-[#334155]'
          }`}
        >
          <span>09:58</span>
          <div className="w-16 h-4 rounded-full bg-black/80" aria-hidden="true" />
          <span>{session.isOnline ? '5G · 94%' : 'Offline'}</span>
        </div>

        {!session.isOnline && (
          <div className="flex items-center gap-2 px-4 py-2 text-xs font-medium bg-[#FFE6C2] text-[#3E1C00] shrink-0">
            <CloudOff className="w-3.5 h-3.5 shrink-0" />
            <span>You are offline. Changes wait until connection returns.</span>
          </div>
        )}

        <div className={`relative flex-1 overflow-y-auto ${bg} screen-transition`} key={activeScreen}>
          {session.simulateLoading && activeScreen !== 'splash' ? (
            <div className="h-full flex flex-col items-center justify-center p-6 gap-3">
              <Loader2 className={`w-6 h-6 animate-spin ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`} />
              <p className={`text-sm ${subtle}`}>Syncing secure session state…</p>
            </div>
          ) : (
            <>
              {activeScreen === 'splash' && (
                <div className="h-full flex flex-col items-center justify-center p-8 text-center">
                  <div className="w-24 h-24 rounded-3xl overflow-hidden border border-[#D9DFEC]/40 mb-6 bg-[#EEF1F8] flex items-center justify-center">
                    {!emblemFailed ? (
                      <img src={EMBLEM_SRC} alt="PRASHNA emblem" referrerPolicy="no-referrer" onError={() => setEmblemFailed(true)} className="w-full h-full object-cover" />
                    ) : (
                      <ShieldCheck className="w-10 h-10 text-[#273B7A]" />
                    )}
                  </div>
                  <h2 className="text-3xl font-bold tracking-tight">PRASHNA</h2>
                  <p className={`mt-2 text-sm ${subtle}`}>Auth · Verification · College Ecosystem</p>
                  <Loader2 className={`mt-8 w-5 h-5 animate-spin ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`} />
                  <button type="button" onClick={() => onSelectScreen('welcome')} className={`mt-8 px-5 py-2.5 rounded-xl text-xs font-semibold ${primaryBtn}`}>
                    Enter onboarding
                  </button>
                </div>
              )}

              {activeScreen === 'welcome' && (
                <div className="h-full flex flex-col p-6">
                  <div className="flex items-center justify-between">
                    <span className="text-sm font-bold tracking-tight">PRASHNA</span>
                    <button type="button" onClick={() => onSelectScreen('login')} className={`text-xs font-semibold py-2 px-3 ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>
                      Skip
                    </button>
                  </div>
                  <div className="mt-5 rounded-2xl overflow-hidden h-40 border border-[#D9DFEC]/30 bg-[#1E2D5F] shrink-0">
                    {!heroFailed ? (
                      <img src={CAMPUS_HERO_SRC} alt="Modern university courtyard" referrerPolicy="no-referrer" onError={() => setHeroFailed(true)} className="w-full h-full object-cover" />
                    ) : (
                      <div className="w-full h-full flex items-center justify-center text-white text-sm">Campus Courtyard</div>
                    )}
                  </div>
                  <div className="flex-1 flex flex-col justify-center py-6">
                    <p className={`text-xs font-medium ${muted} tabular-nums`}>Step {slideIndex + 1} of {ONBOARDING_SLIDES.length}</p>
                    <h3 className="mt-2 text-2xl font-bold leading-tight">{ONBOARDING_SLIDES[slideIndex].title}</h3>
                    <p className={`mt-3 text-sm leading-relaxed ${subtle}`}>{ONBOARDING_SLIDES[slideIndex].body}</p>
                  </div>
                  <div className="flex items-center gap-2 mb-5">
                    {ONBOARDING_SLIDES.map((_, idx) => (
                      <button key={idx} type="button" aria-label={`Slide ${idx + 1}`} onClick={() => setSlideIndex(idx)} className={`h-1.5 rounded-full transition-all ${idx === slideIndex ? `w-6 ${phoneDark ? 'bg-[#9EB2FF]' : 'bg-[#273B7A]'}` : 'w-1.5 bg-[#94A3B8]/50'}`} />
                    ))}
                  </div>
                  <button type="button" onClick={() => (slideIndex < 2 ? setSlideIndex(slideIndex + 1) : onSelectScreen('login'))} className={`w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>
                    {slideIndex === 2 ? 'Continue to sign in' : 'Next'}
                  </button>
                </div>
              )}

              {activeScreen === 'login' && (
                <div className="h-full flex flex-col p-6 gap-5">
                  <div className="pt-4">
                    <p className={`text-sm font-semibold ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>PRASHNA</p>
                    <h3 className="mt-2 text-[26px] font-bold leading-tight">Sign in with your campus account</h3>
                    <p className={`mt-3 text-sm leading-relaxed ${subtle}`}>Google Sign-In and college email verification are enforced separately to protect campus trust.</p>
                  </div>
                  <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
                    <h4 className="text-sm font-semibold">Part 2 onboarding flow</h4>
                    <div className={`h-px ${phoneDark ? 'bg-[#283352]' : 'bg-[#E2E8F0]'}`} />
                    <p className={`text-xs ${subtle}`}>1. Google Sign-In or account switching</p>
                    <p className={`text-xs ${subtle}`}>2. Backend-enforced college email OTP verification</p>
                    <p className={`text-xs ${subtle}`}>3. College, department, course &amp; year binding</p>
                    <p className={`text-xs ${subtle}`}>4. Student activation or Faculty admin approval</p>
                  </div>
                  <div className="mt-auto space-y-3">
                    <button type="button" disabled={!session.isOnline} onClick={() => onSelectScreen('google-auth')} className={`w-full h-12 rounded-xl text-sm font-semibold disabled:opacity-50 ${primaryBtn}`}>
                      Continue with Google
                    </button>
                    <button type="button" onClick={() => onSelectScreen('verification-status')} className={`w-full h-11 rounded-xl border text-sm font-semibold ${outlineBtn}`}>
                      Check verification status
                    </button>
                  </div>
                </div>
              )}

              {activeScreen === 'google-auth' && (
                <div className="h-full flex flex-col">
                  <div className="flex items-center gap-2 px-4 py-3 border-b border-[#D9DFEC]/25">
                    <button type="button" onClick={() => onSelectScreen('login')} className="p-2 rounded-lg"><ArrowLeft className="w-4 h-4" /></button>
                    <span className="text-sm font-semibold">Google Authentication</span>
                  </div>
                  <div className="flex-1 flex flex-col p-6 gap-4">
                    <h3 className="text-xl font-bold">Sign in or switch account</h3>
                    <p className={`text-sm ${subtle}`}>Credential Manager establishes a password-free Firebase Auth session. College membership is verified separately next.</p>
                    <div className={`rounded-2xl border p-4 space-y-1.5 ${card}`}>
                      <p className="text-xs font-semibold">Active session account</p>
                      <p className={`text-xs ${subtle}`}>{session.googleEmail}</p>
                    </div>
                    {authError && <div className="rounded-xl border border-red-500/30 bg-red-500/10 p-3 text-xs text-red-700 dark:text-red-300">{authError}</div>}
                    <div className="mt-auto space-y-2.5">
                      <button type="button" disabled={authLoading} onClick={() => handleSimulateGoogleAuth(false)} className={`w-full h-12 rounded-xl text-sm font-semibold flex items-center justify-center gap-2 ${primaryBtn}`}>
                        {authLoading && <Loader2 className="w-4 h-4 animate-spin" />}
                        <span>Continue with Google</span>
                      </button>
                      <button type="button" disabled={authLoading} onClick={() => handleSimulateGoogleAuth(true)} className={`w-full h-11 rounded-xl border text-sm font-semibold ${outlineBtn}`}>
                        Switch Google account
                      </button>
                    </div>
                  </div>
                </div>
              )}

              {activeScreen === 'registration' && (
                <div className="h-full flex flex-col p-6 gap-4">
                  <h3 className="text-xl font-bold pt-2">Create PRASHNA Account</h3>
                  <p className={`text-xs leading-relaxed ${subtle}`}>Your Google account ({session.googleEmail}) created a unique session ID. Complete college email verification to join your campus.</p>
                  <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
                    <p className="text-sm font-semibold">Registration checklist</p>
                    <div className={`h-px ${phoneDark ? 'bg-[#283352]' : 'bg-[#E2E8F0]'}`} />
                    <p className={`text-xs ${subtle}`}>1. Verify college email ownership via OTP</p>
                    <p className={`text-xs ${subtle}`}>2. Select college, department, course &amp; year</p>
                    <p className={`text-xs ${subtle}`}>3. Complete Student or Faculty onboarding</p>
                    <p className={`text-xs ${subtle}`}>4. Finish profile setup</p>
                  </div>
                  <div className="mt-auto space-y-2.5">
                    <button type="button" onClick={() => onSelectScreen('email-verification')} className={`w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>
                      Verify college email
                    </button>
                    <button type="button" onClick={() => onSelectScreen('google-auth')} className={`w-full h-11 rounded-xl border text-sm font-semibold ${outlineBtn}`}>
                      Use a different Google account
                    </button>
                  </div>
                </div>
              )}

              {activeScreen === 'email-verification' && (
                <div className="h-full flex flex-col">
                  <div className="flex items-center justify-between px-4 py-3 border-b border-[#D9DFEC]/25">
                    <span className="text-sm font-semibold">Verify College Email</span>
                    <button type="button" onClick={() => onSelectScreen('login')} className={`text-xs font-semibold ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>Sign out</button>
                  </div>
                  <div className="flex-1 flex flex-col p-6 gap-4">
                    <h3 className="text-xl font-bold">Confirm institutional access</h3>
                    <p className={`text-xs leading-relaxed ${subtle}`}>Domain allowlist and OTP expiry are enforced by Cloud Functions. Enter <span className="font-mono">000000</span> to preview an expired OTP rejection.</p>
                    <div className={`rounded-2xl border p-4 space-y-3 ${card}`}>
                      <label className="block">
                        <span className={`block text-xs font-medium mb-1 ${subtle}`}>College email address</span>
                        <input type="email" value={emailInput} onChange={(e) => setEmailInput(e.target.value)} className={`w-full rounded-xl border px-3 py-2.5 text-sm outline-none ${inputCls}`} />
                      </label>
                      {codeSent && (
                        <>
                          <div className={`flex items-center gap-1.5 text-xs font-semibold ${phoneDark ? 'text-[#34D399]' : 'text-[#047857]'}`}>
                            <MailCheck className="w-4 h-4" />
                            <span>Verification code sent (10 min expiry)</span>
                          </div>
                          <input type="text" inputMode="numeric" maxLength={6} value={otpInput} onChange={(e) => setOtpInput(e.target.value.replace(/\D/g, ''))} placeholder="482910" className={`w-full rounded-xl border px-3 py-2.5 text-sm font-mono tabular-nums outline-none ${inputCls}`} />
                        </>
                      )}
                    </div>
                    {emailFeedback && (
                      <div className={`rounded-xl border px-3 py-2.5 text-xs ${emailFeedback.ok ? 'border-emerald-600/30 bg-emerald-500/10 text-emerald-800 dark:text-emerald-300' : 'border-red-500/30 bg-red-500/10 text-red-700 dark:text-red-300'}`}>
                        {emailFeedback.text}
                      </div>
                    )}
                    <div className="mt-auto space-y-2">
                      <button type="button" disabled={checkingDomain || !session.isOnline} onClick={codeSent ? handleConfirmOtp : handleCheckAndSendCode} className={`w-full h-12 rounded-xl text-sm font-semibold flex items-center justify-center gap-2 disabled:opacity-50 ${primaryBtn}`}>
                        {checkingDomain && <Loader2 className="w-4 h-4 animate-spin" />}
                        <span>{codeSent ? 'Verify code' : 'Check domain & send code'}</span>
                      </button>
                      {codeSent && (
                        <button type="button" onClick={handleCheckAndSendCode} className={`w-full text-xs font-semibold py-2 ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>
                          Resend code
                        </button>
                      )}
                    </div>
                  </div>
                </div>
              )}

              {activeScreen === 'verification-status' && (
                <div className="h-full flex flex-col p-6 gap-4">
                  <div className="flex items-center gap-2">
                    <button type="button" onClick={() => onSelectScreen('login')} className="p-1.5 rounded-lg"><ArrowLeft className="w-4 h-4" /></button>
                    <h3 className="text-lg font-bold">Verification Status</h3>
                  </div>
                  <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
                    <p className="text-sm font-semibold">College email ownership</p>
                    <div className={`inline-flex items-center gap-1.5 text-xs font-semibold ${session.verificationState === 'VERIFIED' ? (phoneDark ? 'text-[#34D399]' : 'text-[#047857]') : (phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]')}`}>
                      {session.verificationState === 'VERIFIED' ? <CheckCircle2 className="w-4 h-4" /> : session.verificationState === 'EXPIRED' ? <AlertTriangle className="w-4 h-4" /> : <Hourglass className="w-4 h-4" />}
                      <span>{session.verificationState}</span>
                    </div>
                    <p className={`text-xs ${subtle}`}>{session.collegeEmail}</p>
                  </div>
                  {session.role === 'FACULTY' && (
                    <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
                      <p className="text-sm font-semibold">Faculty approval review</p>
                      <div className={`inline-flex items-center gap-1.5 text-xs font-semibold ${session.facultyApproved ? (phoneDark ? 'text-[#34D399]' : 'text-[#047857]') : (phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]')}`}>
                        {session.facultyApproved ? <CheckCircle2 className="w-4 h-4" /> : <Hourglass className="w-4 h-4" />}
                        <span>{session.facultyApproved ? 'APPROVED' : 'PENDING REVIEW'}</span>
                      </div>
                      <p className={`text-xs ${subtle}`}>Privileged faculty tools stay locked until administrator approval completes.</p>
                    </div>
                  )}
                  <div className="mt-auto">
                    <button type="button" onClick={() => onSelectScreen(session.verificationState === 'VERIFIED' ? 'account-type' : 'email-verification')} className={`w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>
                      {session.verificationState === 'VERIFIED' ? 'Continue onboarding' : 'Verify college email'}
                    </button>
                  </div>
                </div>
              )}

              {activeScreen === 'account-type' && (
                <div className="h-full flex flex-col p-6 gap-4">
                  <h3 className="text-xl font-bold pt-2">Choose your campus role</h3>
                  <p className={`text-xs ${subtle}`}>Faculty privileges require trusted admin approval on the backend.</p>
                  {(['STUDENT', 'FACULTY'] as const).map((type) => {
                    const selected = session.role === type;
                    return (
                      <button
                        key={type}
                        type="button"
                        onClick={() => onUpdateSession({ role: type, facultyApproved: type === 'STUDENT' ? false : session.facultyApproved })}
                        className={`w-full text-left rounded-2xl border p-4 ${selected ? (phoneDark ? 'border-[#9EB2FF] bg-[#1E2D5F]/40' : 'border-[#273B7A] bg-[#DCE3FF]/35') : card}`}
                      >
                        <p className="text-sm font-semibold">{type === 'STUDENT' ? 'Student' : 'Faculty'}</p>
                        <p className={`mt-1 text-xs ${subtle}`}>
                          {type === 'STUDENT' ? 'Join your college, department, course, and academic year.' : 'Request department verification via institutional approval.'}
                        </p>
                      </button>
                    );
                  })}
                  <div className="mt-auto">
                    <button type="button" onClick={() => onSelectScreen('college-selection')} className={`w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>
                      Select college &amp; department
                    </button>
                  </div>
                </div>
              )}

              {activeScreen === 'college-selection' && (
                <div className="h-full flex flex-col p-5 gap-3">
                  <div className="flex items-center gap-2"><button type="button" onClick={() => onSelectScreen('account-type')} className="p-1.5"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-semibold">Select College</span></div>
                  <p className={`text-xs ${subtle}`}>Memberships isolate access strictly to your verified institution.</p>
                  <div className="space-y-2.5">
                    {COLLEGES.map((college) => {
                      const sel = college.id === session.collegeId;
                      return (
                        <button
                          key={college.id}
                          type="button"
                          onClick={() =>
                            onUpdateSession({
                              collegeId: college.id,
                              collegeName: college.name,
                              departmentId: college.departments[0].id,
                              department: college.departments[0].name,
                              courseId: college.courses[0].id,
                              courseName: college.courses[0].name,
                            })
                          }
                          className={`w-full text-left rounded-2xl border p-4 ${sel ? (phoneDark ? 'border-[#9EB2FF] bg-[#1E2D5F]/40' : 'border-[#273B7A] bg-[#DCE3FF]/35') : card}`}
                        >
                          <p className="text-sm font-semibold">{college.name}</p>
                          <p className={`text-xs mt-0.5 ${muted}`}>{college.code} · {college.city}</p>
                        </button>
                      );
                    })}
                  </div>
                  <button type="button" onClick={() => onSelectScreen('department-selection')} className={`mt-auto w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>Continue</button>
                </div>
              )}

              {activeScreen === 'department-selection' && (
                <div className="h-full flex flex-col p-5 gap-3">
                  <div className="flex items-center gap-2"><button type="button" onClick={() => onSelectScreen('college-selection')} className="p-1.5"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-semibold">Select Department</span></div>
                  <p className={`text-xs ${subtle}`}>{selectedCollege.name}</p>
                  <div className="space-y-2.5">
                    {selectedCollege.departments.map((dept) => {
                      const sel = dept.id === session.departmentId;
                      const firstCourse = selectedCollege.courses.find((c) => c.deptId === dept.id);
                      return (
                        <button
                          key={dept.id}
                          type="button"
                          onClick={() =>
                            onUpdateSession({
                              departmentId: dept.id,
                              department: dept.name,
                              courseId: firstCourse?.id || '',
                              courseName: firstCourse?.name || '',
                            })
                          }
                          className={`w-full text-left rounded-2xl border p-4 ${sel ? (phoneDark ? 'border-[#9EB2FF] bg-[#1E2D5F]/40' : 'border-[#273B7A] bg-[#DCE3FF]/35') : card}`}
                        >
                          <p className="text-sm font-semibold">{dept.name}</p>
                          <p className={`text-xs mt-0.5 ${muted}`}>{dept.code}</p>
                        </button>
                      );
                    })}
                  </div>
                  <button
                    type="button"
                    onClick={() => onSelectScreen(session.role === 'FACULTY' ? 'faculty-onboarding' : 'course-selection')}
                    className={`mt-auto w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}
                  >
                    Continue
                  </button>
                </div>
              )}

              {activeScreen === 'course-selection' && (
                <div className="h-full flex flex-col p-5 gap-3">
                  <div className="flex items-center gap-2"><button type="button" onClick={() => onSelectScreen('department-selection')} className="p-1.5"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-semibold">Select Course</span></div>
                  <p className={`text-xs ${subtle}`}>{session.department}</p>
                  <div className="space-y-2.5">
                    {deptCourses.map((course) => {
                      const sel = course.id === session.courseId;
                      return (
                        <button key={course.id} type="button" onClick={() => onUpdateSession({ courseId: course.id, courseName: course.name })} className={`w-full text-left rounded-2xl border p-4 ${sel ? (phoneDark ? 'border-[#9EB2FF] bg-[#1E2D5F]/40' : 'border-[#273B7A] bg-[#DCE3FF]/35') : card}`}>
                          <p className="text-sm font-semibold">{course.name}</p>
                          <p className={`text-xs mt-0.5 ${muted}`}>{course.code} · {course.years} years</p>
                        </button>
                      );
                    })}
                  </div>
                  <button type="button" onClick={() => onSelectScreen('academic-year')} className={`mt-auto w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>Continue</button>
                </div>
              )}

              {activeScreen === 'academic-year' && (
                <div className="h-full flex flex-col p-5 gap-3">
                  <div className="flex items-center gap-2"><button type="button" onClick={() => onSelectScreen('course-selection')} className="p-1.5"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-semibold">Academic Year</span></div>
                  <div className="grid grid-cols-2 gap-2.5 pt-1">
                    {ACADEMIC_YEARS.map((yr) => {
                      const sel = session.academicYear === yr;
                      return (
                        <button key={yr} type="button" onClick={() => onUpdateSession({ academicYear: yr })} className={`rounded-xl border py-3.5 px-3 text-xs font-semibold ${sel ? (phoneDark ? 'border-[#9EB2FF] bg-[#1E2D5F]/40' : 'border-[#273B7A] bg-[#DCE3FF]/35') : card}`}>
                          {yr}
                        </button>
                      );
                    })}
                  </div>
                  <button type="button" onClick={() => onSelectScreen('student-onboarding')} className={`mt-auto w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>Continue to onboarding</button>
                </div>
              )}

              {activeScreen === 'student-onboarding' && (
                <div className="h-full flex flex-col p-5 gap-4">
                  <h3 className="text-lg font-bold pt-1">Student Onboarding</h3>
                  <div className={`rounded-2xl border p-4 space-y-1.5 text-xs ${card}`}>
                    <p className="font-semibold text-sm">Campus hierarchy</p>
                    <p className={subtle}>{session.collegeName}</p>
                    <p className={subtle}>{session.department} · {session.courseName}</p>
                    <p className={muted}>{session.academicYear}</p>
                  </div>
                  <label className="block">
                    <span className={`block text-xs mb-1 ${subtle}`}>Full name</span>
                    <input type="text" value={profileName} onChange={(e) => setProfileName(e.target.value)} className={`w-full rounded-xl border px-3 py-2.5 text-sm outline-none ${inputCls}`} />
                  </label>
                  <button type="button" onClick={() => { onUpdateSession({ displayName: profileName.trim() || session.displayName }); onToast('Student membership activated.'); onSelectScreen('profile-creation'); }} className={`mt-auto w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>
                    Activate student membership
                  </button>
                </div>
              )}

              {activeScreen === 'faculty-onboarding' && (
                <div className="h-full flex flex-col p-5 gap-4">
                  <h3 className="text-lg font-bold pt-1">Faculty Onboarding</h3>
                  <p className={`text-xs ${subtle}`}>Requests enter the trusted admin review queue. Self-granted faculty privileges are blocked server-side.</p>
                  <div className={`rounded-2xl border p-4 text-xs space-y-1 ${card}`}>
                    <p className="font-semibold text-sm">{session.collegeName}</p>
                    <p className={subtle}>{session.department}</p>
                  </div>
                  <label className="block">
                    <span className={`block text-xs mb-1 ${subtle}`}>Designation</span>
                    <input type="text" value={session.designation} onChange={(e) => onUpdateSession({ designation: e.target.value })} className={`w-full rounded-xl border px-3 py-2.5 text-sm outline-none ${inputCls}`} />
                  </label>
                  <label className="block">
                    <span className={`block text-xs mb-1 ${subtle}`}>Employee ID (optional)</span>
                    <input type="text" value={session.employeeId} onChange={(e) => onUpdateSession({ employeeId: e.target.value })} className={`w-full rounded-xl border px-3 py-2.5 text-sm font-mono outline-none ${inputCls}`} />
                  </label>
                  <button type="button" onClick={() => { onUpdateSession({ facultyApproved: false }); onToast('Submitted to faculty_approvals admin queue.'); onSelectScreen('verification-status'); }} className={`mt-auto w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>
                    Submit for faculty review
                  </button>
                </div>
              )}

              {activeScreen === 'profile-creation' && (
                <div className="h-full flex flex-col p-5 gap-4">
                  <h3 className="text-lg font-bold pt-1">Complete Your Profile</h3>
                  <div className={`rounded-2xl border p-4 space-y-3 ${card}`}>
                    <label className="block">
                      <span className={`block text-xs mb-1 ${subtle}`}>Full name</span>
                      <input type="text" value={profileName} onChange={(e) => setProfileName(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-sm outline-none ${inputCls}`} />
                    </label>
                    <label className="block">
                      <span className={`block text-xs mb-1 ${subtle}`}>Academic bio (optional)</span>
                      <textarea rows={3} value={profileBio} onChange={(e) => setProfileBio(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-sm outline-none ${inputCls}`} />
                    </label>
                  </div>
                  <button type="button" onClick={() => handleSaveProfile(true)} className={`mt-auto w-full h-12 rounded-xl text-sm font-semibold ${primaryBtn}`}>
                    Finish setup
                  </button>
                </div>
              )}

              {activeScreen === 'dashboard' && (
                <div className="p-5 space-y-4">
                  <div className="pt-1">
                    <p className={`text-xs ${muted}`}>
                      {session.role === 'FACULTY' ? (session.facultyApproved ? 'Verified Faculty' : 'Pending Faculty Approval') : 'Verified Student'} · {session.collegeName.split(' ')[0]}
                    </p>
                    <h3 className="text-xl font-bold mt-0.5">Welcome, {session.displayName}</h3>
                  </div>
                  <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-semibold">PRASHNA Complete</span>
                      <span className={`text-xs font-semibold ${phoneDark ? 'text-[#34D399]' : 'text-[#047857]'}`}>Part 5</span>
                    </div>
                    <p className={`text-xs ${subtle}`}>{session.department} · {session.role === 'STUDENT' ? `${session.courseName} · ${session.academicYear}` : session.designation}</p>
                    <div className="grid grid-cols-3 gap-1.5 pt-1">
                      <button type="button" onClick={() => onSelectScreen('global-search')} className={`h-8 rounded-lg border text-[11px] font-semibold ${outlineBtn}`}>Search</button>
                      <button type="button" onClick={() => onSelectScreen('unified-notifications')} className={`h-8 rounded-lg border text-[11px] font-semibold ${outlineBtn}`}>Alerts</button>
                      <button type="button" onClick={() => onSelectScreen('admin-dashboard')} className={`h-8 rounded-lg text-[11px] font-semibold ${primaryBtn}`}>Admin</button>
                    </div>
                  </div>
                  {[
                    { title: 'Anonymous Classroom Q&A', body: 'Consistent campus alias with audited faculty disclosure.', meta: 'Live · Part 3', target: 'qa-feed' as ScreenId },
                    { title: 'Project Evidence Reviews', body: 'Versioned submissions and official faculty approvals.', meta: 'Live · Part 4', target: 'project-dashboard' as ScreenId },
                    { title: 'Confidential Peer Assessments', body: 'Opaque IDs with k-anonymous aggregated feedback.', meta: 'Live · Part 4', target: 'peer-assessment-dashboard' as ScreenId },
                    { title: 'Super Admin Governance', body: 'Colleges, moderation, read-only restrictions & audit logs.', meta: 'Live · Part 5', target: 'admin-dashboard' as ScreenId },
                  ].map((item) => (
                    <button key={item.title} type="button" onClick={() => onSelectScreen(item.target)} className={`w-full text-left rounded-2xl border p-4 space-y-1.5 ${card}`}>
                      <div className="flex items-center justify-between">
                        <p className="text-sm font-semibold">{item.title}</p>
                        <ChevronRight className={`w-4 h-4 ${muted}`} />
                      </div>
                      <p className={`text-xs ${subtle}`}>{item.body}</p>
                      <div className={`pt-2 border-t text-[11px] font-medium ${phoneDark ? 'border-[#283352] text-[#9EB2FF]' : 'border-[#E2E8F0] text-[#273B7A]'}`}>{item.meta}</div>
                    </button>
                  ))}
                </div>
              )}

              {activeScreen === 'profile' && (
                <div className="p-5 space-y-4">
                  <h3 className="text-xl font-bold pt-1">User Profile</h3>
                  <div className={`rounded-2xl border p-4 space-y-1.5 ${card}`}>
                    <p className="text-base font-bold">{session.displayName}</p>
                    <p className={`text-xs ${subtle}`}>{session.collegeEmail}</p>
                    <div className={`h-px my-2 ${phoneDark ? 'bg-[#283352]' : 'bg-[#E2E8F0]'}`} />
                    <p className={`text-xs font-semibold ${phoneDark ? 'text-[#34D399]' : 'text-[#047857]'}`}>{session.role} · {session.verificationState}</p>
                    <p className={`text-xs ${muted}`}>{session.collegeName} · {session.department}</p>
                  </div>
                  <div className={`rounded-2xl border p-4 space-y-3 ${card}`}>
                    <p className="text-sm font-semibold">Edit permitted fields</p>
                    <input type="text" value={profileName} onChange={(e) => setProfileName(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-sm outline-none ${inputCls}`} />
                    <textarea rows={2} value={profileBio} onChange={(e) => setProfileBio(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-sm outline-none ${inputCls}`} />
                    <button type="button" onClick={() => handleSaveProfile(false)} className={`w-full h-11 rounded-xl text-sm font-semibold ${primaryBtn}`}>Save changes</button>
                  </div>
                  <button type="button" onClick={() => onSelectScreen('verification-status')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Verification status</button>
                  <button type="button" onClick={() => setShowSignOutModal(true)} className={`w-full h-10 rounded-xl border text-xs font-semibold flex items-center justify-center gap-2 ${outlineBtn}`}>
                    <LogOut className="w-3.5 h-3.5" /><span>Sign out</span>
                  </button>
                </div>
              )}

              {activeScreen === 'settings' && (
                <div className="p-5 space-y-4">
                  <h3 className="text-xl font-bold pt-1">Settings</h3>
                  <div className={`rounded-2xl border p-4 space-y-3 ${card}`}>
                    <p className="text-sm font-semibold">Appearance</p>
                    <div className={`grid grid-cols-2 gap-1 p-1 rounded-xl ${phoneDark ? 'bg-[#0B1020]' : 'bg-[#EEF1F8]'}`}>
                      <button type="button" onClick={() => phoneDark && onTogglePhoneDark()} className={`py-2 text-xs font-semibold rounded-lg ${!phoneDark ? 'bg-white text-[#111827]' : 'text-[#94A3B8]'}`}>Light</button>
                      <button type="button" onClick={() => !phoneDark && onTogglePhoneDark()} className={`py-2 text-xs font-semibold rounded-lg ${phoneDark ? 'bg-[#1B2440] text-white' : 'text-[#475569]'}`}>Dark</button>
                    </div>
                  </div>
                  <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
                    <p className="text-sm font-semibold">Account &amp; verification</p>
                    <button type="button" onClick={() => onSelectScreen('verification-status')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Verification status</button>
                    <button type="button" onClick={() => onSelectScreen('google-auth')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Switch Google account</button>
                  </div>
                  <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
                    <p className="text-sm font-semibold">Platform &amp; legal</p>
                    <button type="button" onClick={() => onSelectScreen('global-search')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Global campus search</button>
                    <button type="button" onClick={() => onSelectScreen('unified-notifications')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Unified notification center</button>
                    <button type="button" onClick={() => onSelectScreen('admin-dashboard')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Super admin console</button>
                  </div>
                  <button type="button" onClick={() => setShowSignOutModal(true)} className={`w-full h-11 rounded-xl border text-sm font-semibold ${outlineBtn}`}>Sign out</button>
                </div>
              )}

              {isPart3Screen && (
                <CommunityScreenPreview
                  activeScreen={activeScreen}
                  session={session}
                  phoneDark={phoneDark}
                  onSelectScreen={onSelectScreen}
                  onToast={onToast}
                />
              )}

              {isPart4Screen && (
                <ProjectScreenPreview
                  activeScreen={activeScreen}
                  session={session}
                  phoneDark={phoneDark}
                  onSelectScreen={onSelectScreen}
                  onToast={onToast}
                />
              )}

              {isPart5Screen && (
                <AdminPlatformPreview
                  activeScreen={activeScreen}
                  session={session}
                  phoneDark={phoneDark}
                  onSelectScreen={onSelectScreen}
                  onToast={onToast}
                />
              )}
            </>
          )}

          {showSignOutModal && (
            <div className="absolute inset-0 bg-black/55 flex items-center justify-center p-5 z-20">
              <div className={`w-full rounded-2xl border p-5 space-y-3 ${card}`}>
                <h4 className="text-base font-bold">Sign out of PRASHNA?</h4>
                <p className={`text-xs ${subtle}`}>You will need to authenticate with your verified Google account to return.</p>
                <div className="flex justify-end gap-2 pt-2">
                  <button type="button" onClick={() => setShowSignOutModal(false)} className="px-3 py-2 text-xs font-semibold">Cancel</button>
                  <button type="button" onClick={() => { setShowSignOutModal(false); onToast('Signed out.'); onSelectScreen('login'); }} className="px-3 py-2 text-xs font-semibold text-red-600 dark:text-red-400">Sign out</button>
                </div>
              </div>
            </div>
          )}
        </div>

        {showBottomNav && (
          <nav className={`grid grid-cols-5 border-t h-16 shrink-0 ${phoneDark ? 'bg-[#131A2E] border-[#283352]' : 'bg-white border-[#D9DFEC]'}`}>
            {[
              { id: 'dashboard' as const, label: 'Home', icon: LayoutDashboard },
              { id: 'qa-feed' as const, label: 'Q&A', icon: MessageSquare },
              { id: 'project-dashboard' as const, label: 'Projects', icon: FolderKanban },
              { id: 'profile' as const, label: 'Profile', icon: User },
              { id: 'settings' as const, label: 'Settings', icon: SettingsIcon },
            ].map((tab) => {
              const Icon = tab.icon;
              const active = activeScreen === tab.id;
              return (
                <button key={tab.id} type="button" onClick={() => onSelectScreen(tab.id)} className={`flex flex-col items-center justify-center gap-1 text-[10px] font-medium ${active ? (phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]') : muted}`}>
                  <Icon className="w-4 h-4" /><span>{tab.label}</span>
                </button>
              );
            })}
          </nav>
        )}
      </div>
      <p className="mt-3 text-xs text-[#64748B] dark:text-[#94A3B8]">
        Interactive Compose preview · 55 Parts 1–5 screens built in Kotlin
      </p>
    </div>
  );
}
