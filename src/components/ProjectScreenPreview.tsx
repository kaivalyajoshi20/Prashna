import { useState } from 'react';
import {
  ArrowLeft,
  CheckCircle2,
  Clock,
  FileUp,
  FolderKanban,
  Gavel,
  History,
  Lock,
  Plus,
  ShieldCheck,
  Users,
} from 'lucide-react';
import type { PreviewSessionState, ScreenId } from '../types/prashna';

interface Props {
  activeScreen: ScreenId;
  session: PreviewSessionState;
  phoneDark: boolean;
  onSelectScreen: (screen: ScreenId) => void;
  onToast: (message: string) => void;
}

const CRITERIA = [
  { id: 'originality', label: 'Originality & Novelty', weight: 15 },
  { id: 'technical', label: 'Technical Execution', weight: 20 },
  { id: 'problemSolving', label: 'Problem Solving', weight: 15 },
  { id: 'creativity', label: 'Creativity & Design', weight: 10 },
  { id: 'usefulness', label: 'Practical Usefulness', weight: 15 },
  { id: 'documentation', label: 'Documentation Quality', weight: 10 },
  { id: 'presentation', label: 'Presentation Clarity', weight: 10 },
  { id: 'contribution', label: 'Team Contribution', weight: 5 },
];

export function ProjectScreenPreview({
  activeScreen,
  session,
  phoneDark,
  onSelectScreen,
  onToast,
}: Props) {
  const [projectTitle, setProjectTitle] = useState('Campus Microgrid Telemetry');
  const [subject, setSubject] = useState('Embedded Systems');
  const [isGroup, setIsGroup] = useState(true);
  const [milestones, setMilestones] = useState([
    { id: 'm1', title: 'Architecture & BOM', done: true },
    { id: 'm2', title: 'Sensor Node Prototype', done: true },
    { id: 'm3', title: 'Cloud MQTT Ingestion', done: false },
    { id: 'm4', title: 'Final Evaluation Deck', done: false },
  ]);
  const [members, setMembers] = useState([
    { uid: 'stu_aarav', name: 'Aarav Kulkarni', role: 'Lead / Firmware' },
    { uid: 'stu_meera', name: 'Meera Joshi', role: 'Backend & Telemetry' },
  ]);
  const [newMember, setNewMember] = useState('');
  const [evidenceFiles, setEvidenceFiles] = useState([
    { name: 'architecture_report_v2.pdf', size: '2.4 MB', version: 2, sha: '9e4c…f18a' },
  ]);
  const [repoUrl, setRepoUrl] = useState('https://github.com/iitb-campus/microgrid-telemetry');
  const [decision, setDecision] = useState<'APPROVED' | 'ADDITIONAL_EVIDENCE_REQUIRED' | 'REJECTED'>('APPROVED');
  const [decisionFeedback, setDecisionFeedback] = useState('Clean hardware telemetry logs and reproducible schematics verified.');
  const [scores, setScores] = useState<Record<string, number>>(() =>
    Object.fromEntries(CRITERIA.map((c) => [c.id, 4])),
  );
  const [peerFeedback, setPeerFeedback] = useState('');
  const [evalCount, setEvalCount] = useState(2);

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

  const completedCount = milestones.filter((m) => m.done).length;
  const progressPct = Math.round((completedCount / milestones.length) * 100);
  const thresholdMet = evalCount >= 3;
  const isFaculty = session.role === 'FACULTY';

  const Header = ({ title, back }: { title: string; back: ScreenId }) => (
    <div className="flex items-center justify-between px-4 py-3 border-b border-[#D9DFEC]/25">
      <div className="flex items-center gap-2">
        <button type="button" onClick={() => onSelectScreen(back)} className="p-1.5 rounded-lg">
          <ArrowLeft className="w-4 h-4" />
        </button>
        <span className="text-sm font-semibold">{title}</span>
      </div>
      <span className={`text-[11px] font-medium ${muted}`}>Part 4</span>
    </div>
  );

  if (activeScreen === 'project-dashboard') {
    return (
      <div className="p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="text-xl font-bold">Projects</h3>
            <p className={`text-xs ${muted}`}>{session.collegeName.split(' ')[0]} · {session.department.split(' ')[0]}</p>
          </div>
          <button type="button" onClick={() => onSelectScreen('create-project')} className={`p-2 rounded-xl ${primaryBtn}`} aria-label="Create project">
            <Plus className="w-4 h-4" />
          </button>
        </div>
        <div className="grid grid-cols-2 gap-2">
          <button type="button" onClick={() => onSelectScreen('create-project')} className={`h-10 rounded-xl text-xs font-semibold ${primaryBtn}`}>
            New Project
          </button>
          <button type="button" onClick={() => onSelectScreen('peer-assessment-dashboard')} className={`h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>
            Peer Reviews
          </button>
        </div>
        {isFaculty && (
          <button type="button" onClick={() => onSelectScreen('faculty-approval-dashboard')} className={`w-full h-10 rounded-xl border text-xs font-semibold flex items-center justify-center gap-2 ${outlineBtn}`}>
            <Gavel className="w-3.5 h-3.5" />
            <span>Faculty Approval Queue (2)</span>
          </button>
        )}
        <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-sm font-semibold">{projectTitle}</p>
              <p className={`text-xs ${muted}`}>{subject} · Semester 6 · {isGroup ? 'Group' : 'Individual'}</p>
            </div>
            <span className={`inline-flex items-center gap-1 text-[11px] font-semibold ${phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]'}`}>
              <Clock className="w-3.5 h-3.5" />
              <span>Under Review</span>
            </span>
          </div>
          <div className="w-full h-1.5 rounded-full bg-[#94A3B8]/25 overflow-hidden">
            <div className={`h-full rounded-full ${phoneDark ? 'bg-[#9EB2FF]' : 'bg-[#273B7A]'}`} style={{ width: `${progressPct}%` }} />
          </div>
          <p className={`text-xs ${subtle}`}>{completedCount}/{milestones.length} milestones · v2 submitted · Official approval pending</p>
          <button type="button" onClick={() => onSelectScreen('project-details')} className={`w-full h-9 rounded-xl border text-xs font-semibold ${outlineBtn}`}>
            Open Project
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'create-project') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Create Project" back="project-dashboard" />
        <div className="p-5 space-y-3 flex-1">
          <div className={`rounded-2xl border p-4 space-y-3 ${card}`}>
            <label className="block">
              <span className={`text-xs mb-1 block ${subtle}`}>Project Title</span>
              <input value={projectTitle} onChange={(e) => setProjectTitle(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-sm outline-none ${inputCls}`} />
            </label>
            <label className="block">
              <span className={`text-xs mb-1 block ${subtle}`}>Subject</span>
              <input value={subject} onChange={(e) => setSubject(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-sm outline-none ${inputCls}`} />
            </label>
            <div className="flex items-center justify-between pt-1">
              <span className="text-xs font-semibold">Group Project</span>
              <button type="button" onClick={() => setIsGroup(!isGroup)} className={`px-3 py-1 rounded-lg text-xs font-semibold ${isGroup ? primaryBtn : `border ${outlineBtn}`}`}>
                {isGroup ? 'Enabled' : 'Individual'}
              </button>
            </div>
          </div>
          <button type="button" onClick={() => { onToast('Project created in verified college workspace.'); onSelectScreen('project-details'); }} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>
            Create Project
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'project-details') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Project Details" back="project-dashboard" />
        <div className="p-5 space-y-3">
          <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
            <h4 className="text-base font-bold">{projectTitle}</h4>
            <p className={`text-xs ${muted}`}>{subject} · Semester 6 · {session.collegeName.split(' ')[0]}</p>
            <div className={`inline-flex items-center gap-1.5 text-xs font-semibold ${phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]'}`}>
              <FolderKanban className="w-3.5 h-3.5" />
              <span>Official status: Under Review</span>
            </div>
            <div className="w-full h-1.5 rounded-full bg-[#94A3B8]/25 overflow-hidden">
              <div className={`h-full rounded-full ${phoneDark ? 'bg-[#9EB2FF]' : 'bg-[#273B7A]'}`} style={{ width: `${progressPct}%` }} />
            </div>
            <p className={`text-xs ${subtle}`}>{progressPct}% complete · {members.length} team members</p>
          </div>
          <button type="button" onClick={() => onSelectScreen('evidence-submission')} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>
            Submit Project Evidence
          </button>
          <div className="grid grid-cols-2 gap-2">
            <button type="button" onClick={() => onSelectScreen('team-management')} className={`h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Team</button>
            <button type="button" onClick={() => onSelectScreen('project-milestones')} className={`h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Milestones</button>
            <button type="button" onClick={() => onSelectScreen('submission-history')} className={`h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>History</button>
            <button type="button" onClick={() => onSelectScreen('project-progress-timeline')} className={`h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Timeline</button>
          </div>
          <button type="button" onClick={() => onSelectScreen('assessment-results')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${outlineBtn}`}>
            Assessment Results (k-Anonymous)
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'team-management') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Team Management" back="project-details" />
        <div className="p-5 space-y-3">
          <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
            <input value={newMember} onChange={(e) => setNewMember(e.target.value)} placeholder="Verified student name or UID" className={`w-full rounded-xl border px-3 py-2 text-xs outline-none ${inputCls}`} />
            <button
              type="button"
              onClick={() => {
                if (!newMember.trim()) return;
                setMembers((m) => [...m, { uid: `stu_${Date.now()}`, name: newMember.trim(), role: 'Research Analyst' }]);
                setNewMember('');
                onToast('Verified college member added.');
              }}
              className={`w-full h-10 rounded-xl text-xs font-semibold ${primaryBtn}`}
            >
              Add Member
            </button>
          </div>
          {members.map((m) => (
            <div key={m.uid} className={`rounded-2xl border p-3.5 flex items-center justify-between ${card}`}>
              <div className="flex items-center gap-2.5">
                <Users className="w-4 h-4 text-[#273B7A] dark:text-[#9EB2FF]" />
                <div>
                  <p className="text-xs font-semibold">{m.name}</p>
                  <p className={`text-[11px] ${muted}`}>{m.role}</p>
                </div>
              </div>
              <span className={`text-[11px] font-medium ${phoneDark ? 'text-[#34D399]' : 'text-[#047857]'}`}>Active</span>
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (activeScreen === 'project-milestones') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Project Milestones" back="project-details" />
        <div className="p-5 space-y-3">
          <p className={`text-xs ${subtle}`}>Progress: {progressPct}% ({completedCount}/{milestones.length} complete)</p>
          {milestones.map((ms) => (
            <button
              key={ms.id}
              type="button"
              onClick={() => setMilestones((list) => list.map((x) => (x.id === ms.id ? { ...x, done: !x.done } : x)))}
              className={`w-full rounded-2xl border p-3.5 flex items-center justify-between text-left ${card}`}
            >
              <span className="text-xs font-semibold">{ms.title}</span>
              <span className={`inline-flex items-center gap-1 text-[11px] font-semibold ${ms.done ? (phoneDark ? 'text-[#34D399]' : 'text-[#047857]') : muted}`}>
                <CheckCircle2 className="w-3.5 h-3.5" />
                {ms.done ? 'Done' : 'Pending'}
              </span>
            </button>
          ))}
        </div>
      </div>
    );
  }

  if (activeScreen === 'evidence-submission') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Submit Evidence" back="project-details" />
        <div className="p-5 space-y-3">
          <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
            <p className={`text-xs ${subtle}`}>Uploads create version v{evidenceFiles.length + 2} without overwriting earlier submissions.</p>
            <input value={repoUrl} onChange={(e) => setRepoUrl(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-xs font-mono outline-none ${inputCls}`} />
            <button
              type="button"
              onClick={() => {
                setEvidenceFiles((f) => [...f, { name: `demo_slides_v${f.length + 2}.pptx`, size: '3.1 MB', version: f.length + 2, sha: '71bd…30c4' }]);
                onToast('Staged evidence file with SHA-256 verification.');
              }}
              className={`w-full h-9 rounded-xl border text-xs font-semibold inline-flex items-center justify-center gap-1.5 ${outlineBtn}`}
            >
              <FileUp className="w-3.5 h-3.5" />
              <span>Attach Slides / PDF</span>
            </button>
            {evidenceFiles.map((f) => (
              <div key={f.name} className="text-[11px] flex items-center justify-between pt-1">
                <span className="font-mono truncate">{f.name}</span>
                <span className={muted}>{f.size} · {f.sha}</span>
              </div>
            ))}
          </div>
          <button type="button" onClick={() => { onToast('Evidence version submitted for official faculty review.'); onSelectScreen('submission-history'); }} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>
            Submit Version for Review
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'submission-history') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Submission History" back="project-details" />
        <div className="p-5 space-y-3">
          {[
            { v: 'v2', title: 'Revised Telemetry & Demo', status: 'Under Review', files: 2, note: 'Added MQTT latency benchmarks.' },
            { v: 'v1', title: 'Initial Architecture Draft', status: 'Additional Evidence Required', files: 1, note: 'Include packet-loss test logs.' },
          ].map((s) => (
            <div key={s.v} className={`rounded-2xl border p-4 space-y-2 ${card}`}>
              <div className="flex items-center justify-between">
                <p className="text-xs font-bold">{s.v} · {s.title}</p>
                <span className={`text-[11px] font-semibold ${phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]'}`}>{s.status}</span>
              </div>
              <p className={`text-xs ${subtle}`}>{s.files} files · {s.note}</p>
              <button type="button" onClick={() => onSelectScreen('evidence-review')} className={`w-full h-9 rounded-xl border text-xs font-semibold ${outlineBtn}`}>
                Inspect Evidence
              </button>
            </div>
          ))}
        </div>
      </div>
    );
  }

  if (activeScreen === 'faculty-approval-dashboard') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Faculty Approval Queue" back="project-dashboard" />
        <div className="p-5 space-y-3">
          {!isFaculty ? (
            <div className="rounded-xl border border-red-500/30 bg-red-500/10 p-4 text-xs text-red-700 dark:text-red-300">
              Switch preview role to Faculty to review assigned project submissions.
            </div>
          ) : (
            <>
              <div className={`rounded-2xl border p-3.5 text-xs flex items-start gap-2 ${card}`}>
                <ShieldCheck className="w-4 h-4 shrink-0 text-[#047857] dark:text-[#34D399]" />
                <span>Official approval is recorded in <span className="font-mono">submission_approvals</span>. Peer scores never grant approval.</span>
              </div>
              <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
                <p className="text-sm font-semibold">{projectTitle}</p>
                <p className={`text-xs ${muted}`}>v2 submitted · 2 files verified · SHA-256 matched</p>
                <div className="grid grid-cols-2 gap-2">
                  <button type="button" onClick={() => onSelectScreen('evidence-review')} className={`h-9 rounded-xl text-xs font-semibold ${primaryBtn}`}>Review</button>
                  <button type="button" onClick={() => onSelectScreen('faculty-evaluation-dashboard')} className={`h-9 rounded-xl border text-xs font-semibold ${outlineBtn}`}>Peer Feedback</button>
                </div>
              </div>
            </>
          )}
        </div>
      </div>
    );
  }

  if (activeScreen === 'evidence-review') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Evidence Review" back="submission-history" />
        <div className="p-5 space-y-3">
          <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
            <p className="text-sm font-bold">v2 · Revised Telemetry &amp; Demo</p>
            <p className={`text-xs font-mono break-all ${subtle}`}>{repoUrl}</p>
            <p className={`text-xs ${muted}`}>2 attachments verified · SHA-256 checksum intact</p>
          </div>
          <button type="button" onClick={() => onSelectScreen('approval-decision')} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>
            Record Official Faculty Decision
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'approval-decision') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Official Decision" back="evidence-review" />
        <div className="p-5 space-y-3">
          <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
            {(['APPROVED', 'ADDITIONAL_EVIDENCE_REQUIRED', 'REJECTED'] as const).map((opt) => (
              <button
                key={opt}
                type="button"
                onClick={() => setDecision(opt)}
                className={`w-full text-left px-3 py-2 rounded-xl border text-xs font-semibold ${decision === opt ? primaryBtn : outlineBtn}`}
              >
                {opt.replace(/_/g, ' ')}
              </button>
            ))}
            <textarea rows={3} value={decisionFeedback} onChange={(e) => setDecisionFeedback(e.target.value)} className={`w-full rounded-xl border px-3 py-2 text-xs outline-none ${inputCls}`} />
          </div>
          <button type="button" onClick={() => { onToast(`Official decision saved: ${decision}`); onSelectScreen('faculty-approval-dashboard'); }} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>
            Confirm {decision.replace(/_/g, ' ')}
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'peer-assessment-dashboard') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Peer Assessment" back="project-dashboard" />
        <div className="p-5 space-y-3">
          <div className={`rounded-2xl border p-3.5 text-xs flex items-start gap-2 ${card}`}>
            <Lock className="w-4 h-4 shrink-0 text-[#273B7A] dark:text-[#9EB2FF]" />
            <span>Evaluator identity is isolated server-side. Self-evaluation and duplicate reviews are blocked.</span>
          </div>
          <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
            <p className="text-sm font-semibold">Autonomous Drone Path Planner</p>
            <p className={`text-xs ${muted}`}>Assigned peer review · Same college · Due in 4 days</p>
            <button type="button" onClick={() => onSelectScreen('peer-evaluation-form')} className={`w-full h-10 rounded-xl text-xs font-semibold ${primaryBtn}`}>
              Evaluate Confidentially
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (activeScreen === 'peer-evaluation-form') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Confidential Evaluation" back="peer-assessment-dashboard" />
        <div className="p-5 space-y-2.5">
          <p className={`text-[11px] ${muted}`}>No evaluator UID stored on review · Hour-bucketed timestamp</p>
          <div className={`rounded-2xl border p-3.5 space-y-2.5 ${card}`}>
            {CRITERIA.slice(0, 4).map((c) => (
              <div key={c.id} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span className="font-medium">{c.label} ({c.weight}%)</span>
                  <span className="font-mono font-bold">{scores[c.id]}/5</span>
                </div>
                <input
                  type="range"
                  min={1}
                  max={5}
                  value={scores[c.id]}
                  onChange={(e) => setScores((s) => ({ ...s, [c.id]: Number(e.target.value) }))}
                  className="w-full accent-[#273B7A]"
                />
              </div>
            ))}
            <textarea
              rows={2}
              value={peerFeedback}
              onChange={(e) => setPeerFeedback(e.target.value)}
              placeholder="Constructive feedback (min 10 chars)"
              className={`w-full rounded-xl border px-3 py-2 text-xs outline-none ${inputCls}`}
            />
          </div>
          <button
            type="button"
            onClick={() => {
              setEvalCount((n) => n + 1);
              onToast('Confidential peer evaluation recorded without evaluator UID.');
              onSelectScreen('assessment-results');
            }}
            className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}
          >
            Submit Confidential Evaluation
          </button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'assessment-results') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Assessment Results" back="project-details" />
        <div className="p-5 space-y-3">
          <div className={`rounded-2xl border p-4 space-y-2.5 ${card}`}>
            {!thresholdMet ? (
              <>
                <div className={`inline-flex items-center gap-1.5 text-xs font-semibold ${phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]'}`}>
                  <Lock className="w-4 h-4" />
                  <span>Hidden ({evalCount}/3 reviews received)</span>
                </div>
                <p className={`text-xs ${subtle}`}>Scores and improvement themes stay withheld until at least 3 confidential peer reviews arrive (k-anonymity).</p>
                <button type="button" onClick={() => setEvalCount(3)} className={`w-full h-9 rounded-xl border text-xs font-semibold ${outlineBtn}`}>
                  Simulate 3rd Review Reaching Threshold
                </button>
              </>
            ) : (
              <>
                <div className={`inline-flex items-center gap-1.5 text-xs font-semibold ${phoneDark ? 'text-[#34D399]' : 'text-[#047857]'}`}>
                  <CheckCircle2 className="w-4 h-4" />
                  <span>Aggregated from {evalCount} confidential reviews</span>
                </div>
                <p className="text-2xl font-bold tabular-nums">4.25 <span className={`text-xs font-normal ${muted}`}>/ 5.00 weighted</span></p>
                <p className={`text-xs ${subtle}`}>• Clarify sensor calibration drift in the final report.</p>
                <p className={`text-xs ${subtle}`}>• Add packet-loss stress test plots to presentation slides.</p>
              </>
            )}
          </div>
        </div>
      </div>
    );
  }

  if (activeScreen === 'faculty-evaluation-dashboard') {
    return (
      <div className="h-full flex flex-col">
        <Header title="Faculty Evaluation View" back="faculty-approval-dashboard" />
        <div className="p-5 space-y-3">
          {!isFaculty ? (
            <div className="rounded-xl border border-red-500/30 bg-red-500/10 p-4 text-xs text-red-700 dark:text-red-300">
              Restricted to assigned faculty. Access attempts are audit-logged.
            </div>
          ) : (
            <>
              <div className={`rounded-2xl border p-3.5 text-xs flex items-start gap-2 ${card}`}>
                <ShieldCheck className="w-4 h-4 shrink-0 text-[#047857] dark:text-[#34D399]" />
                <span>De-identified feedback loaded. Access recorded in <span className="font-mono">project_activity_logs</span>.</span>
              </div>
              {[{ id: 'eval_8a12f4', score: '4.40' }, { id: 'eval_c390b1', score: '4.10' }].map((item) => (
                <div key={item.id} className={`rounded-2xl border p-3.5 space-y-1 ${card}`}>
                  <div className="flex justify-between text-xs font-semibold">
                    <span className="font-mono">{item.id}</span>
                    <span>{item.score} / 5</span>
                  </div>
                  <p className={`text-xs ${subtle}`}>No evaluatorUid · Rounded hour timestamp</p>
                </div>
              ))}
            </>
          )}
        </div>
      </div>
    );
  }

  return (
    <div className="h-full flex flex-col">
      <Header title="Progress Timeline" back="project-details" />
      <div className="p-5 space-y-2.5">
        {[
          { action: 'EVIDENCE SUBMITTED', role: 'STUDENT', detail: 'Uploaded version v2 with SHA-256 verification.' },
          { action: 'ADDITIONAL EVIDENCE REQUIRED', role: 'FACULTY', detail: 'Requested packet-loss benchmark logs.' },
          { action: 'MILESTONE COMPLETED', role: 'STUDENT', detail: 'Sensor Node Prototype marked done (50%).' },
          { action: 'PROJECT CREATED', role: 'STUDENT', detail: 'Workspace scoped strictly to verified college.' },
        ].map((log) => (
          <div key={log.action} className={`rounded-2xl border p-3.5 space-y-1 ${card}`}>
            <div className="flex items-center justify-between">
              <span className="inline-flex items-center gap-1.5 text-xs font-semibold">
                <History className="w-3.5 h-3.5 text-[#273B7A] dark:text-[#9EB2FF]" />
                {log.action}
              </span>
              <span className={`text-[10px] font-medium ${muted}`}>{log.role}</span>
            </div>
            <p className={`text-xs ${subtle}`}>{log.detail}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
