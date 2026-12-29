import { useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  Bell,
  Bookmark,
  CheckCircle2,
  Filter,
  Flag,
  MessageSquare,
  Plus,
  Search,
  Send,
  Share2,
  ShieldCheck,
  ThumbsUp,
} from 'lucide-react';
import type { PreviewSessionState, ScreenId } from '../types/prashna';

interface SampleQuestion {
  id: string;
  alias: string;
  subject: string;
  department: string;
  title: string;
  body: string;
  tags: string[];
  upvotes: number;
  answers: number;
  comments: number;
  accepted: boolean;
}

const INITIAL_QUESTIONS: SampleQuestion[] = [
  {
    id: 'q1',
    alias: 'Cobalt Scholar #4821',
    subject: 'Algorithms',
    department: 'Computer Science & Engineering',
    title: 'Why does Dijkstra fail with negative edge weights?',
    body: 'I traced a directed graph with edge weight -4 and greedy selection locked in the wrong distance before relaxing the alternate path.',
    tags: ['graphs', 'dijkstra', 'midsem'],
    upvotes: 18,
    answers: 2,
    comments: 3,
    accepted: true,
  },
  {
    id: 'q2',
    alias: 'Quiet Owl #2214',
    subject: 'Operating Systems',
    department: 'Computer Science & Engineering',
    title: 'Thrashing vs starvation in multi-level feedback queues',
    body: 'How should I explain the practical difference between page-fault thrashing and CPU scheduling starvation in viva answers?',
    tags: ['os', 'scheduling', 'viva'],
    upvotes: 11,
    answers: 1,
    comments: 2,
    accepted: false,
  },
  {
    id: 'q3',
    alias: 'Calm Quill #7093',
    subject: 'DBMS',
    department: 'Computer Science & Engineering',
    title: 'When does BCNF decomposition fail to preserve dependencies?',
    body: 'Looking for a minimal 3-attribute functional dependency example that clearly demonstrates lost dependency preservation.',
    tags: ['dbms', 'normalization'],
    upvotes: 7,
    answers: 0,
    comments: 1,
    accepted: false,
  },
];

interface CommunityScreenPreviewProps {
  activeScreen: ScreenId;
  session: PreviewSessionState;
  phoneDark: boolean;
  onSelectScreen: (s: ScreenId) => void;
  onToast: (msg: string) => void;
}

export function CommunityScreenPreview({
  activeScreen,
  session,
  phoneDark,
  onSelectScreen,
  onToast,
}: CommunityScreenPreviewProps) {
  const [sortMode, setSortMode] = useState<'Latest' | 'Trending' | 'Most Helpful' | 'Unanswered'>('Latest');
  const [searchQuery, setSearchQuery] = useState('');
  const [bookmarked, setBookmarked] = useState<Set<string>>(new Set(['q1']));
  const [upvoted, setUpvoted] = useState<Set<string>>(new Set());
  const [askTitle, setAskTitle] = useState('');
  const [askBody, setAskBody] = useState('');
  const [askPreview, setAskPreview] = useState(false);
  const [answerDraft, setAnswerDraft] = useState('');
  const [commentDraft, setCommentDraft] = useState('');
  const [comments, setComments] = useState([
    { id: 'c1', alias: 'Bright Prism #3319', body: 'Check the Bellman-Ford counterexample with a cycle sum < 0.' },
    { id: 'c2', alias: 'Steady Compass #5104', body: 'Thanks, drawing the relaxation tree cleared it up.' },
  ]);
  const [reportReason, setReportReason] = useState('Spam or self-promotion');
  const [showDisclosure, setShowDisclosure] = useState(false);
  const [disclosureReason, setDisclosureReason] = useState('');
  const [disclosed, setDisclosed] = useState(false);
  const [notifPrefs, setNotifPrefs] = useState({ answers: true, replies: true, helpful: true });

  const card = phoneDark ? 'bg-[#131A2E] border-[#283352] text-[#F1F5F9]' : 'bg-white border-[#D9DFEC] text-[#111827]';
  const subtle = phoneDark ? 'text-[#94A3B8]' : 'text-[#475569]';
  const primaryBtn = phoneDark ? 'bg-[#9EB2FF] text-[#0B1020]' : 'bg-[#273B7A] text-white';
  const inputCls = `w-full rounded-xl border px-3 py-2 text-xs outline-none ${phoneDark ? 'bg-[#0B1020] border-[#283352] text-[#F1F5F9]' : 'bg-[#F7F8FC] border-[#CBD5E1] text-[#111827]'}`;

  const toggleSet = (set: Set<string>, id: string, setter: (next: Set<string>) => void) => {
    const next = new Set(set);
    if (next.has(id)) next.delete(id);
    else next.add(id);
    setter(next);
  };

  const filteredQuestions = INITIAL_QUESTIONS.filter((q) => {
    if (sortMode === 'Unanswered' && q.answers > 0) return false;
    if (activeScreen === 'bookmarks' && !bookmarked.has(q.id)) return false;
    if (activeScreen === 'search-questions' && searchQuery.trim()) {
      const term = searchQuery.toLowerCase();
      return (
        q.title.toLowerCase().includes(term) ||
        q.subject.toLowerCase().includes(term) ||
        q.tags.some((t) => t.includes(term))
      );
    }
    return true;
  });

  if (activeScreen === 'qa-feed' || activeScreen === 'subject-feed' || activeScreen === 'department-feed' || activeScreen === 'bookmarks') {
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h3 className="text-base font-bold">
              {activeScreen === 'bookmarks' ? 'Saved Questions' : activeScreen === 'subject-feed' ? 'By Subject' : activeScreen === 'department-feed' ? 'By Department' : 'Academic Q&A'}
            </h3>
            <p className={`text-[11px] ${subtle}`}>{session.collegeName}</p>
          </div>
          <div className="flex items-center gap-1">
            <button type="button" onClick={() => onSelectScreen('search-questions')} className="p-1.5 rounded-lg hover:bg-black/10" aria-label="Search"><Search className="w-4 h-4" /></button>
            <button type="button" onClick={() => onSelectScreen('filter-questions')} className="p-1.5 rounded-lg hover:bg-black/10" aria-label="Filter"><Filter className="w-4 h-4" /></button>
            <button type="button" onClick={() => onSelectScreen('notifications')} className="p-1.5 rounded-lg hover:bg-black/10" aria-label="Notifications"><Bell className="w-4 h-4" /></button>
          </div>
        </div>

        <div className="flex gap-1.5 overflow-x-auto pb-1">
          {(['Latest', 'Trending', 'Most Helpful', 'Unanswered'] as const).map((m) => (
            <button
              key={m}
              type="button"
              onClick={() => setSortMode(m)}
              className={`px-2.5 py-1 rounded-lg text-[11px] font-medium whitespace-nowrap border ${sortMode === m ? primaryBtn : card}`}
            >
              {m}
            </button>
          ))}
        </div>

        <div className={`rounded-xl border px-3 py-2 flex items-center justify-between text-[11px] ${card}`}>
          <span>Your alias: <strong>Cobalt Scholar #4821</strong></span>
          <span className={phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}>Hidden from peers</span>
        </div>

        <div className="space-y-2.5">
          {filteredQuestions.map((q) => (
            <div key={q.id} className={`rounded-2xl border p-3.5 space-y-2 ${card}`}>
              <div className="flex items-center justify-between text-[11px]">
                <span className={`font-semibold ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>{q.alias}</span>
                {q.accepted && <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500" />}
              </div>
              <button type="button" onClick={() => onSelectScreen('question-detail')} className="text-left w-full">
                <p className="text-xs font-semibold leading-snug">{q.title}</p>
                <p className={`text-[11px] mt-1 line-clamp-2 ${subtle}`}>{q.body}</p>
              </button>
              <p className={`text-[10px] ${phoneDark ? 'text-[#FBBF24]' : 'text-[#B45309]'}`}>{q.tags.map((t) => `#${t}`).join('  ')}</p>
              <div className="flex items-center justify-between pt-1 border-t border-current/10 text-[11px]">
                <div className="flex items-center gap-3">
                  <button type="button" onClick={() => toggleSet(upvoted, q.id, setUpvoted)} className="inline-flex items-center gap-1">
                    <ThumbsUp className="w-3 h-3" /> {q.upvotes + (upvoted.has(q.id) ? 1 : 0)}
                  </button>
                  <span className="inline-flex items-center gap-1"><MessageSquare className="w-3 h-3" /> {q.answers}</span>
                </div>
                <button type="button" onClick={() => toggleSet(bookmarked, q.id, setBookmarked)} aria-label="Bookmark">
                  <Bookmark className={`w-3.5 h-3.5 ${bookmarked.has(q.id) ? 'fill-current text-amber-500' : ''}`} />
                </button>
              </div>
            </div>
          ))}
        </div>

        <button type="button" onClick={() => onSelectScreen('ask-question')} className={`w-full h-10 rounded-xl text-xs font-semibold inline-flex items-center justify-center gap-1.5 ${primaryBtn}`}>
          <Plus className="w-3.5 h-3.5" /> Ask anonymously
        </button>
      </div>
    );
  }

  if (activeScreen === 'ask-question') {
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-1.5">
            <button type="button" onClick={() => onSelectScreen('qa-feed')} className="p-1"><ArrowLeft className="w-4 h-4" /></button>
            <span className="text-sm font-bold">Ask Anonymously</span>
          </div>
          <button type="button" onClick={() => setAskPreview((p) => !p)} className={`text-xs font-semibold ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>
            {askPreview ? 'Edit' : 'Preview'}
          </button>
        </div>
        {askPreview ? (
          <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
            <p className="text-[11px] font-semibold text-amber-500">Preview · Cobalt Scholar #4821</p>
            <p className="text-sm font-bold">{askTitle || 'Untitled question'}</p>
            <p className={`text-xs ${subtle}`}>{askBody || 'Formatted description preview.'}</p>
          </div>
        ) : (
          <div className="space-y-2.5">
            <input value={askTitle} onChange={(e) => setAskTitle(e.target.value)} placeholder="Question title (min 10 chars)" className={inputCls} />
            <textarea value={askBody} onChange={(e) => setAskBody(e.target.value)} rows={4} placeholder="Describe your academic doubt…" className={inputCls} />
            <div className={`rounded-xl border p-3 text-[11px] ${card}`}>Attachments: PDF, PNG, JPEG, DOCX, XLSX, PPTX (max 15 MB, opaque ID)</div>
          </div>
        )}
        <button type="button" onClick={() => { onToast('Published anonymously with confidential author mapping.'); onSelectScreen('question-detail'); }} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>
          Publish anonymously
        </button>
        <button type="button" onClick={() => onToast('Saved privately to question_drafts.')} className={`w-full h-10 rounded-xl border text-xs font-semibold ${card}`}>
          Save as draft
        </button>
      </div>
    );
  }

  if (activeScreen === 'question-detail') {
    const q = INITIAL_QUESTIONS[0];
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-1.5">
            <button type="button" onClick={() => onSelectScreen('qa-feed')} className="p-1"><ArrowLeft className="w-4 h-4" /></button>
            <span className="text-sm font-bold">Question Thread</span>
          </div>
          <div className="flex items-center gap-1">
            <button type="button" onClick={() => onToast('Android share sheet prepared.')} className="p-1"><Share2 className="w-4 h-4" /></button>
            <button type="button" onClick={() => onSelectScreen('report-content')} className="p-1"><Flag className="w-4 h-4" /></button>
          </div>
        </div>
        {disclosed && (
          <div className={`rounded-xl border p-3 text-[11px] space-y-0.5 ${phoneDark ? 'border-amber-500/40 bg-amber-950/30' : 'border-amber-400 bg-amber-50'}`}>
            <p className="font-semibold inline-flex items-center gap-1"><ShieldCheck className="w-3.5 h-3.5" /> Audited disclosure logged</p>
            <p>Author: Aarav Kulkarni · aarav.kulkarni@iitb.ac.in</p>
          </div>
        )}
        <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
          <p className={`text-[11px] font-semibold ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>{q.alias} · {q.subject}</p>
          <p className="text-sm font-bold">{q.title}</p>
          <p className={`text-xs ${subtle}`}>{q.body}</p>
          <div className="flex items-center gap-3 pt-2 border-t border-current/10 text-xs">
            <button type="button" onClick={() => onSelectScreen('comments-thread')}>Comments ({q.comments})</button>
            {session.role === 'FACULTY' && (
              <button type="button" onClick={() => setShowDisclosure(true)} className="text-amber-600 dark:text-amber-400 font-semibold">
                Request author ID
              </button>
            )}
          </div>
        </div>
        {showDisclosure && (
          <div className={`rounded-xl border p-3 space-y-2 ${card}`}>
            <p className="text-xs font-semibold inline-flex items-center gap-1"><AlertTriangle className="w-3.5 h-3.5 text-amber-500" /> Mandatory audit reason</p>
            <input value={disclosureReason} onChange={(e) => setDisclosureReason(e.target.value)} placeholder="Academic integrity / safety reason (15+ chars)" className={inputCls} />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setShowDisclosure(false)} className="text-xs">Cancel</button>
              <button type="button" onClick={() => { setDisclosed(true); setShowDisclosure(false); onToast('Recorded in identity_access_logs.'); }} className={`px-3 py-1.5 rounded-lg text-xs font-semibold ${primaryBtn}`}>Log &amp; view</button>
            </div>
          </div>
        )}
        <button type="button" onClick={() => onSelectScreen('submit-answer')} className={`w-full h-10 rounded-xl text-xs font-semibold ${primaryBtn}`}>
          Write anonymous answer
        </button>
        <div className={`rounded-2xl border p-3.5 space-y-1.5 ${card}`}>
          <div className="flex items-center justify-between text-[11px]">
            <span className="font-semibold">Quiet Owl #2214</span>
            <span className="text-emerald-600 dark:text-emerald-400 font-semibold">Accepted</span>
          </div>
          <p className={`text-xs ${subtle}`}>Dijkstra assumes finalized vertices have minimal possible distance. Negative edges violate that invariant; use Bellman-Ford.</p>
        </div>
      </div>
    );
  }

  if (activeScreen === 'submit-answer') {
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center gap-1.5"><button type="button" onClick={() => onSelectScreen('question-detail')} className="p-1"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-bold">Write Answer</span></div>
        <textarea value={answerDraft} onChange={(e) => setAnswerDraft(e.target.value)} rows={6} placeholder="Share a clear step-by-step explanation…" className={inputCls} />
        <button type="button" onClick={() => { onToast('Anonymous answer published.'); onSelectScreen('question-detail'); }} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>Post anonymous answer</button>
      </div>
    );
  }

  if (activeScreen === 'comments-thread') {
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center gap-1.5"><button type="button" onClick={() => onSelectScreen('question-detail')} className="p-1"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-bold">Discussion Thread</span></div>
        <div className="space-y-2">
          {comments.map((c, idx) => (
            <div key={c.id} className={`rounded-xl border p-3 text-xs ${card} ${idx > 0 ? 'ml-5' : ''}`}>
              <p className={`font-semibold text-[11px] ${phoneDark ? 'text-[#9EB2FF]' : 'text-[#273B7A]'}`}>{c.alias}</p>
              <p className={`mt-1 ${subtle}`}>{c.body}</p>
            </div>
          ))}
        </div>
        <div className="flex gap-2">
          <input value={commentDraft} onChange={(e) => setCommentDraft(e.target.value)} placeholder="Add anonymous comment…" className={inputCls} />
          <button type="button" onClick={() => { if (commentDraft.trim()) { setComments((prev) => [...prev, { id: String(Date.now()), alias: 'Cobalt Scholar #4821', body: commentDraft.trim() }]); setCommentDraft(''); } }} className={`px-3 rounded-xl ${primaryBtn}`} aria-label="Send"><Send className="w-4 h-4" /></button>
        </div>
      </div>
    );
  }

  if (activeScreen === 'search-questions') {
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center gap-1.5"><button type="button" onClick={() => onSelectScreen('qa-feed')} className="p-1"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-bold">Search Questions</span></div>
        <input value={searchQuery} onChange={(e) => setSearchQuery(e.target.value)} placeholder="Search title, subject, or tag…" className={inputCls} />
        <div className="space-y-2">
          {filteredQuestions.map((q) => (
            <button key={q.id} type="button" onClick={() => onSelectScreen('question-detail')} className={`w-full text-left rounded-xl border p-3 text-xs ${card}`}>
              <p className="font-semibold">{q.title}</p>
              <p className={`text-[11px] ${subtle}`}>{q.subject} · {q.alias}</p>
            </button>
          ))}
        </div>
      </div>
    );
  }

  if (activeScreen === 'filter-questions') {
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center gap-1.5"><button type="button" onClick={() => onSelectScreen('qa-feed')} className="p-1"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-bold">Filter Feed</span></div>
        <div className={`rounded-2xl border p-4 space-y-2 ${card}`}>
          <p className="text-xs font-semibold">Sort order</p>
          <div className="flex flex-wrap gap-1.5">
            {(['Latest', 'Trending', 'Most Helpful', 'Unanswered'] as const).map((m) => (
              <button key={m} type="button" onClick={() => setSortMode(m)} className={`px-2.5 py-1 rounded-lg text-[11px] border ${sortMode === m ? primaryBtn : card}`}>{m}</button>
            ))}
          </div>
        </div>
        <button type="button" onClick={() => onSelectScreen('qa-feed')} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>Apply filters</button>
      </div>
    );
  }

  if (activeScreen === 'notifications') {
    return (
      <div className="p-4 space-y-3">
        <div className="flex items-center gap-1.5"><button type="button" onClick={() => onSelectScreen('qa-feed')} className="p-1"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-bold">Notifications</span></div>
        <div className={`rounded-2xl border p-3.5 space-y-2 text-xs ${card}`}>
          <p className="font-semibold">Preferences</p>
          {[
            { k: 'answers' as const, label: 'New answers' },
            { k: 'replies' as const, label: 'Comment replies' },
            { k: 'helpful' as const, label: 'Helpful & accepted marks' },
          ].map((row) => (
            <label key={row.k} className="flex items-center justify-between">
              <span>{row.label}</span>
              <input type="checkbox" checked={notifPrefs[row.k]} onChange={(e) => setNotifPrefs((p) => ({ ...p, [row.k]: e.target.checked }))} />
            </label>
          ))}
        </div>
        <div className={`rounded-xl border p-3 text-xs ${card}`}>
          <p className="font-semibold">New anonymous answer received</p>
          <p className={`text-[11px] mt-0.5 ${subtle}`}>Quiet Owl #2214 answered your Algorithms question.</p>
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 space-y-3">
      <div className="flex items-center gap-1.5"><button type="button" onClick={() => onSelectScreen('question-detail')} className="p-1"><ArrowLeft className="w-4 h-4" /></button><span className="text-sm font-bold">Report Content</span></div>
      <div className={`rounded-2xl border p-3.5 space-y-2 text-xs ${card}`}>
        {['Spam or self-promotion', 'Harassment or bullying', 'Abusive content', 'Attempts to reveal identity', 'Unsafe attachment'].map((cat) => (
          <label key={cat} className="flex items-center gap-2">
            <input type="radio" checked={reportReason === cat} onChange={() => setReportReason(cat)} />
            <span>{cat}</span>
          </label>
        ))}
      </div>
      <button type="button" onClick={() => { onToast(`Report submitted (${reportReason}).`); onSelectScreen('qa-feed'); }} className={`w-full h-11 rounded-xl text-xs font-semibold ${primaryBtn}`}>Submit report</button>
    </div>
  );
}
