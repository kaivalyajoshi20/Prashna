import { useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  Bell,
  Building2,
  CheckCircle2,
  FileSearch,
  History,
  Lock,
  Search,
  Settings,
  ShieldAlert,
  ShieldCheck,
  UserCheck,
  UserX,
} from 'lucide-react';
import type { PreviewSessionState, ScreenId } from '../types/prashna';

interface Props {
  activeScreen: ScreenId;
  session: PreviewSessionState;
  phoneDark: boolean;
  onSelectScreen: (screen: ScreenId) => void;
  onToast: (message: string) => void;
}

const SAMPLE_SEARCH_ITEMS = [
  { id: 'q1', kind: 'Q&A', title: 'Why does Dijkstra fail with negative edge weights?', meta: 'Algorithms · IITB', target: 'question-detail' as ScreenId },
  { id: 'p1', kind: 'Project', title: 'Campus Microgrid Telemetry', meta: 'Embedded Systems · Approved', target: 'project-details' as ScreenId },
  { id: 'q2', kind: 'Q&A', title: 'Best practice for B+ tree page splitting concurrency?', meta: 'DBMS · IITB', target: 'question-detail' as ScreenId },
  { id: 'p2', kind: 'Project', title: 'Autonomous Solar Rover Navigation', meta: 'Robotics · Peer Eval Open', target: 'peer-assessment-dashboard' as ScreenId },
];

export function AdminPlatformPreview({
  activeScreen,
  session,
  phoneDark,
  onSelectScreen,
  onToast,
}: Props) {
  const [domainInput, setDomainInput] = useState('iitb.ac.in');
  const [collegeNameInput, setCollegeNameInput] = useState('Indian Institute of Technology Bombay');
  const [selectedUserStatus, setSelectedUserStatus] = useState<'ACTIVE' | 'RESTRICTED_READ_ONLY' | 'DEACTIVATED'>('ACTIVE');
  const [statusReason, setStatusReason] = useState('');
  const [moderationNotes, setModerationNotes] = useState('Verified violation of academic integrity guidelines.');
  const [moderationStatus, setModerationStatus] = useState<'OPEN' | 'HIDDEN' | 'DISMISSED'>('OPEN');
  const [minPeerK, setMinPeerK] = useState(3);
  const [maxEvidenceMb, setMaxEvidenceMb] = useState(25);
  const [maintenanceMode, setMaintenanceMode] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [searchScope, setSearchScope] = useState<'ALL' | 'Q&A' | 'Project'>('ALL');
  const [notifCategory, setNotifCategory] = useState<'ALL' | 'ACADEMIC' | 'PROJECTS' | 'MODERATION'>('ALL');
  const [readIds, setReadIds] = useState<Set<string>>(new Set());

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

  const header = (title: string, backTo: ScreenId = 'admin-dashboard') => (
    <div className="flex items-center gap-2 px-4 py-3 border-b border-[#D9DFEC]/25 shrink-0">
      <button type="button" onClick={() => onSelectScreen(backTo)} className="p-1.5 rounded-lg" aria-label="Back">
        <ArrowLeft className="w-4 h-4" />
      </button>
      <span className="text-sm font-semibold truncate">{title}</span>
    </div>
  );

  if (activeScreen === 'admin-dashboard') {
    return (
      <div className="p-5 space-y-4">
        <div className="flex items-center justify-between pt-1">
          <div>
            <p className={`text-[11px] font-medium ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>Super Admin Console</p>
            <h3 className="text-xl font-bold">Platform Governance</h3>
          </div>
          <ShieldCheck className={`w-6 h-6 ${phoneDark ? 'text-[#34D399]' : 'text-[#047857]'}`} />
        </div>

        <div className="grid grid-cols-2 gap-2.5">
          {[
            { label: 'Active colleges', value: '2' },
            { label: 'Faculty queue', value: '3' },
            { label: 'Open reports', value: '4' },
            { label: 'Read-only users', value: selectedUserStatus === 'RESTRICTED_READ_ONLY' ? '2' : '1' },
          ].map((stat) => (
            <div key={stat.label} className={`rounded-xl border p-3 ${card}`}>
              <p className={`text-[11px] ${muted}`}>{stat.label}</p>
              <p className="mt-1 text-lg font-bold font-mono tabular-nums">{stat.value}</p>
            </div>
          ))}
        </div>

        <div className={`rounded-2xl border p-3.5 text-xs flex items-start gap-2.5 ${card}`}>
          <Lock className={`w-4 h-4 shrink-0 mt-0.5 ${phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]'}`} />
          <p className={subtle}>Scoped to single <span className="font-mono">platformAdmin</span> custom claim provisioned strictly via CLI.</p>
        </div>

        <div className="space-y-2">
          {[
            { label: 'Colleges & Approved Domains', icon: Building2, target: 'admin-colleges' as ScreenId },
            { label: 'Faculty Approval Queue', icon: UserCheck, target: 'admin-faculty-approvals' as ScreenId },
            { label: 'User Moderation (Read-Only)', icon: UserX, target: 'admin-user-moderation' as ScreenId },
            { label: 'Content Moderation Queue', icon: ShieldAlert, target: 'admin-content-moderation' as ScreenId },
            { label: 'Moderation History', icon: History, target: 'admin-moderation-history' as ScreenId },
            { label: 'Security Audit Logs', icon: FileSearch, target: 'admin-security-logs' as ScreenId },
            { label: 'Platform Settings', icon: Settings, target: 'admin-platform-settings' as ScreenId },
          ].map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.target}
                type="button"
                onClick={() => onSelectScreen(item.target)}
                className={`w-full rounded-xl border px-3.5 py-3 flex items-center justify-between text-xs font-semibold ${card}`}
              >
                <span className="flex items-center gap-2.5">
                  <Icon className="w-4 h-4 opacity-80" />
                  <span>{item.label}</span>
                </span>
                <span className={muted}>Open</span>
              </button>
            );
          })}
        </div>
      </div>
    );
  }

  if (activeScreen === 'admin-colleges') {
    return (
      <div className="h-full flex flex-col">
        {header('Colleges & Domains')}
        <div className="p-5 space-y-4">
          <div className={`rounded-2xl border p-4 space-y-3 ${card}`}>
            <p className="text-sm font-semibold">Register / update college</p>
            <input type="text" value={collegeNameInput} onChange={(e) => setCollegeNameInput(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-xs outline-none ${inputCls}`} />
            <input type="text" value={domainInput} onChange={(e) => setDomainInput(e.target.value)} placeholder="college.ac.in" className={`w-full rounded-xl border px-3 py-2 text-xs font-mono outline-none ${inputCls}`} />
            <button
              type="button"
              onClick={() => {
                if (['gmail.com', 'yahoo.com', 'outlook.com'].includes(domainInput.trim().toLowerCase())) {
                  onToast('Consumer email domains are rejected.');
                  return;
                }
                onToast(`Saved domain ${domainInput.trim().toLowerCase()} (audited).`);
              }}
              className={`w-full h-10 rounded-xl text-xs font-semibold ${primaryBtn}`}
            >
              Upsert college &amp; domain
            </button>
          </div>
          <div className={`rounded-2xl border p-4 space-y-2 text-xs ${card}`}>
            <p className="font-semibold text-sm">Active allowlist</p>
            <div className="flex justify-between"><span>IIT Bombay</span><span className="font-mono text-[#047857] dark:text-[#34D399]">iitb.ac.in</span></div>
            <div className="flex justify-between"><span>MIT-WPU Pune</span><span className="font-mono text-[#047857] dark:text-[#34D399]">mitwpu.edu.in</span></div>
          </div>
        </div>
      </div>
    );
  }

  if (activeScreen === 'admin-faculty-approvals') {
    return (
      <div className="h-full flex flex-col">
        {header('Faculty Approvals')}
        <div className="p-5 space-y-3">
          <p className={`text-xs ${subtle}`}>Pending onboarding requests in <span className="font-mono">faculty_approvals</span> (distinct from Part 4 <span className="font-mono">submission_approvals</span>).</p>
          {[
            { name: 'Dr. Kavita Deshmukh', dept: 'CSE · IIT Bombay', id: 'FAC-2026-412' },
            { name: 'Prof. Rohan Mehta', dept: 'EE · IIT Bombay', id: 'FAC-2026-419' },
          ].map((req) => (
            <div key={req.id} className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
              <p className="text-sm font-semibold">{req.name}</p>
              <p className={`text-xs ${muted}`}>{req.dept} · <span className="font-mono">{req.id}</span></p>
              <div className="grid grid-cols-2 gap-2">
                <button type="button" onClick={() => onToast(`Approved ${req.name} (audited).`)} className={`h-9 rounded-lg text-xs font-semibold ${primaryBtn}`}>Approve</button>
                <button type="button" onClick={() => onToast(`Rejected ${req.name} with audit note.`)} className={`h-9 rounded-lg border text-xs font-semibold ${outlineBtn}`}>Reject</button>
              </div>
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (activeScreen === 'admin-user-moderation') {
    return (
      <div className="h-full flex flex-col">
        {header('User Account Moderation')}
        <div className="p-5 space-y-4">
          <div className={`rounded-2xl border p-4 space-y-1.5 ${card}`}>
            <p className="text-sm font-semibold">Target: siddharth.v@iitb.ac.in</p>
            <p className={`text-xs font-semibold ${selectedUserStatus === 'ACTIVE' ? (phoneDark ? 'text-[#34D399]' : 'text-[#047857]') : (phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]')}`}>
              Current mode: {selectedUserStatus}
            </p>
            <p className={`text-xs ${subtle}`}>Immediate read-only mode keeps session reads active while blocking all writes and uploads.</p>
          </div>
          <div className={`rounded-2xl border p-4 space-y-3 ${card}`}>
            <textarea
              rows={2}
              value={statusReason}
              onChange={(e) => setStatusReason(e.target.value)}
              placeholder="Audit justification (>=10 chars required)..."
              className={`w-full rounded-xl border px-3 py-2 text-xs outline-none ${inputCls}`}
            />
            <div className="space-y-2">
              <button
                type="button"
                onClick={() => {
                  if (statusReason.trim().length < 10) {
                    onToast('Enter at least 10 characters of audit reason.');
                    return;
                  }
                  setSelectedUserStatus('RESTRICTED_READ_ONLY');
                  onToast('Account switched to immediate READ-ONLY restriction.');
                }}
                className="w-full h-10 rounded-xl bg-[#B45309] text-white text-xs font-semibold"
              >
                Restrict to Read-Only Mode
              </button>
              <button
                type="button"
                onClick={() => {
                  setSelectedUserStatus('ACTIVE');
                  onToast('Account reinstated to ACTIVE.');
                }}
                className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}
              >
                Reinstate Active Access
              </button>
              <button
                type="button"
                onClick={() => {
                  if (statusReason.trim().length < 10) {
                    onToast('Audit reason required before deactivation.');
                    return;
                  }
                  setSelectedUserStatus('DEACTIVATED');
                  onToast('Account deactivated and claims revoked.');
                }}
                className="w-full h-10 rounded-xl border border-red-500/40 text-red-600 dark:text-red-400 text-xs font-semibold"
              >
                Deactivate Account
              </button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  if (activeScreen === 'admin-content-moderation') {
    return (
      <div className="h-full flex flex-col">
        {header('Content Moderation Queue')}
        <div className="p-5 space-y-4">
          <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
            <div className="flex items-center justify-between text-xs">
              <span className="font-semibold">Report #R-408 · Q&amp;A Answer</span>
              <span className={`font-semibold ${moderationStatus === 'OPEN' ? (phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]') : (phoneDark ? 'text-[#34D399]' : 'text-[#047857]')}`}>{moderationStatus}</span>
            </div>
            <p className={`text-xs ${subtle}`}>Flagged for unsolicited exam-leak external link. Author identity stays hidden behind confidential mapping unless formally disclosed.</p>
            <textarea rows={2} value={moderationNotes} onChange={(e) => setModerationNotes(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-xs outline-none ${inputCls}`} />
            <div className="grid grid-cols-2 gap-2 pt-1">
              <button
                type="button"
                onClick={() => {
                  setModerationStatus('HIDDEN');
                  onToast('Content hidden & logged to moderation_actions.');
                }}
                className={`h-9 rounded-lg text-xs font-semibold ${primaryBtn}`}
              >
                Hide content
              </button>
              <button
                type="button"
                onClick={() => {
                  setModerationStatus('DISMISSED');
                  onToast('Report dismissed with audit record.');
                }}
                className={`h-9 rounded-lg border text-xs font-semibold ${outlineBtn}`}
              >
                Dismiss report
              </button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  if (activeScreen === 'admin-moderation-history') {
    return (
      <div className="h-full flex flex-col">
        {header('Moderation History')}
        <div className="p-5 space-y-2.5">
          {[
            { action: 'HIDE_CONTENT', target: 'Answer #a_918', when: 'Today · 10:14', note: 'External spam link removed.' },
            { action: 'RESTRICT_USER', target: 'uid_…e14a', when: 'Yesterday · 16:40', note: 'Read-only pending academic review.' },
            { action: 'REINSTATE_USER', target: 'uid_…c90b', when: 'Dec 26 · 09:20', note: 'Clarification verified by HoD.' },
          ].map((entry) => (
            <div key={entry.action + entry.target} className={`rounded-xl border p-3.5 space-y-1 text-xs ${card}`}>
              <div className="flex justify-between font-semibold">
                <span className="font-mono">{entry.action}</span>
                <span className={`font-normal ${muted}`}>{entry.when}</span>
              </div>
              <p className={subtle}>{entry.target} — {entry.note}</p>
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (activeScreen === 'admin-security-logs') {
    return (
      <div className="h-full flex flex-col">
        {header('Security Audit Logs')}
        <div className="p-5 space-y-2.5">
          <div className={`rounded-xl border p-3 text-xs flex items-center gap-2 ${card}`}>
            <AlertTriangle className={`w-4 h-4 shrink-0 ${phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]'}`} />
            <span className={subtle}>Immutable <span className="font-mono">security_audit_logs</span> (append-only server writes).</span>
          </div>
          {[
            { event: 'SUPER_ADMIN_CLAIM_GRANTED', actor: 'cli:bootstrap', time: 'Dec 29 · 08:05' },
            { event: 'IDENTITY_DISCLOSURE_READ', actor: 'fac_101 (IITB)', time: 'Dec 28 · 19:22' },
            { event: 'FACULTY_APPROVAL_VERIFIED', actor: 'admin:platform', time: 'Dec 28 · 14:11' },
            { event: 'PLATFORM_SETTINGS_UPDATED', actor: 'admin:platform', time: 'Dec 27 · 11:03' },
          ].map((log) => (
            <div key={log.event} className={`rounded-xl border p-3 text-xs space-y-1 ${card}`}>
              <p className="font-mono font-semibold">{log.event}</p>
              <div className={`flex justify-between ${muted}`}>
                <span>{log.actor}</span>
                <span className="tabular-nums">{log.time}</span>
              </div>
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (activeScreen === 'admin-platform-settings') {
    return (
      <div className="h-full flex flex-col">
        {header('Platform Settings')}
        <div className="p-5 space-y-4">
          <div className={`rounded-2xl border p-4 space-y-3 text-xs ${card}`}>
            <label className="block space-y-1">
              <span className={`font-semibold ${subtle}`}>Min peer evaluations (k-anonymity): {minPeerK}</span>
              <input type="range" min={3} max={6} value={minPeerK} onChange={(e) => setMinPeerK(Number(e.target.value))} className="w-full" />
            </label>
            <label className="block space-y-1">
              <span className={`font-semibold ${subtle}`}>Max evidence upload: {maxEvidenceMb} MB</span>
              <input type="range" min={5} max={50} step={5} value={maxEvidenceMb} onChange={(e) => setMaxEvidenceMb(Number(e.target.value))} className="w-full" />
            </label>
            <button
              type="button"
              onClick={() => setMaintenanceMode((prev) => !prev)}
              className={`w-full h-10 rounded-xl border font-semibold ${maintenanceMode ? 'border-[#B45309] bg-[#FFE6C2] text-[#3E1C00]' : outlineBtn}`}
            >
              Maintenance mode: {maintenanceMode ? 'ON' : 'OFF'}
            </button>
          </div>
          <button
            type="button"
            onClick={() => onToast(`Saved platform_settings (k=${minPeerK}, max=${maxEvidenceMb}MB).`)}
            className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}
          >
            Save platform settings
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'global-search') {
    const filtered = SAMPLE_SEARCH_ITEMS.filter((item) => {
      const matchesScope = searchScope === 'ALL' || item.kind === searchScope;
      const matchesQuery = !searchQuery.trim() || item.title.toLowerCase().includes(searchQuery.toLowerCase()) || item.meta.toLowerCase().includes(searchQuery.toLowerCase());
      return matchesScope && matchesQuery;
    });
    return (
      <div className="h-full flex flex-col">
        {header('Global Campus Search', 'dashboard')}
        <div className="p-5 space-y-3">
          <div className={`flex items-center gap-2 rounded-xl border px-3 h-10 ${inputCls}`}>
            <Search className="w-4 h-4 opacity-60 shrink-0" />
            <input type="text" value={searchQuery} onChange={(e) => setSearchQuery(e.target.value)} placeholder={`Search ${session.collegeName.split(' ')[0]}…`} className="bg-transparent w-full text-xs outline-none" />
          </div>
          <div className="grid grid-cols-3 gap-1 p-1 rounded-xl bg-[#EEF1F8] dark:bg-[#1B2440]">
            {(['ALL', 'Q&A', 'Project'] as const).map((s) => (
              <button key={s} type="button" onClick={() => setSearchScope(s)} className={`py-1.5 text-[11px] font-semibold rounded-lg ${searchScope === s ? (phoneDark ? 'bg-[#131A2E] text-white' : 'bg-white text-[#111827]') : muted}`}>
                {s}
              </button>
            ))}
          </div>
          <p className={`text-[11px] ${muted}`}>Isolated to your verified college ({session.collegeId}).</p>
          <div className="space-y-2">
            {filtered.map((item) => (
              <button key={item.id} type="button" onClick={() => onSelectScreen(item.target)} className={`w-full text-left rounded-xl border p-3.5 space-y-1 ${card}`}>
                <p className="text-xs font-semibold">{item.title}</p>
                <p className={`text-[11px] ${muted}`}>{item.kind} · {item.meta}</p>
              </button>
            ))}
            {filtered.length === 0 && <p className={`text-xs text-center py-6 ${muted}`}>No matching campus records.</p>}
          </div>
        </div>
      </div>
    );
  }

  // unified-notifications
  const NOTIFS = [
    { id: 'n1', category: 'PROJECTS' as const, title: 'Submission v2 approved', body: 'Dr. Nair officially approved Campus Microgrid Telemetry.', time: '14m ago' },
    { id: 'n2', category: 'ACADEMIC' as const, title: 'New answer on Dijkstra thread', body: 'Silver Owl #4812 suggested Bellman-Ford complexity notes.', time: '2h ago' },
    { id: 'n3', category: 'MODERATION' as const, title: 'Policy reminder', body: 'Verify external evidence links use HTTPS before submission.', time: 'Yesterday' },
  ];
  const visibleNotifs = NOTIFS.filter((n) => notifCategory === 'ALL' || n.category === notifCategory);

  return (
    <div className="h-full flex flex-col">
      {header('Unified Notifications', 'dashboard')}
      <div className="p-5 space-y-3">
        <div className="flex gap-1.5 overflow-x-auto pb-1">
          {(['ALL', 'ACADEMIC', 'PROJECTS', 'MODERATION'] as const).map((c) => (
            <button
              key={c}
              type="button"
              onClick={() => setNotifCategory(c)}
              className={`px-2.5 py-1.5 rounded-lg text-[11px] font-semibold shrink-0 ${notifCategory === c ? primaryBtn : `border ${outlineBtn}`}`}
            >
              {c === 'ALL' ? 'All' : c.charAt(0) + c.slice(1).toLowerCase()}
            </button>
          ))}
        </div>
        <div className="space-y-2">
          {visibleNotifs.map((n) => {
            const read = readIds.has(n.id);
            return (
              <button
                key={n.id}
                type="button"
                onClick={() => {
                  setReadIds((prev) => new Set(prev).add(n.id));
                  onToast('Marked read (SHA-256 deduplicated).');
                }}
                className={`w-full text-left rounded-xl border p-3.5 space-y-1 ${card} ${read ? 'opacity-65' : ''}`}
              >
                <div className="flex items-center justify-between gap-2 text-xs font-semibold">
                  <span className="flex items-center gap-1.5">
                    {read ? <CheckCircle2 className="w-3.5 h-3.5 text-[#047857] dark:text-[#34D399]" /> : <Bell className="w-3.5 h-3.5 text-[#273B7A] dark:text-[#9EB2FF]" />}
                    <span>{n.title}</span>
                  </span>
                  <span className={`text-[10px] font-normal ${muted}`}>{n.time}</span>
                </div>
                <p className={`text-[11px] ${subtle}`}>{n.body}</p>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}
