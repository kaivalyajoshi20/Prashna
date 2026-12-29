import { useRef, useState } from 'react';
import { FileSpreadsheet, FileText, Loader2, Send, UploadCloud } from 'lucide-react';
import type { QaMessage, StructuredDocumentExtract } from '../types/prashna';

type AnalysisMode = 'summary' | 'extract' | 'qa';

const ACCEPTED_EXTENSIONS = ['.pdf', '.docx', '.xlsx', '.pptx'];
const MIME_BY_EXT: Record<string, string> = {
  '.pdf': 'application/pdf',
  '.docx': 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  '.xlsx': 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  '.pptx': 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
};

function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function fileToBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const result = String(reader.result || '');
      const commaIdx = result.indexOf(',');
      resolve(commaIdx >= 0 ? result.slice(commaIdx + 1) : result);
    };
    reader.onerror = () => reject(new Error('Could not read the selected file.'));
    reader.readAsDataURL(file);
  });
}

export function DocumentAnalyzer() {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [fileBase64, setFileBase64] = useState<string>('');
  const [fileMime, setFileMime] = useState<string>('');
  const [mode, setMode] = useState<AnalysisMode>('summary');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [summaryText, setSummaryText] = useState<string>('');
  const [structuredData, setStructuredData] = useState<StructuredDocumentExtract | null>(null);
  const [qaInput, setQaInput] = useState('');
  const [qaHistory, setQaHistory] = useState<QaMessage[]>([]);

  async function handleFileChosen(file: File | undefined) {
    if (!file) return;
    const ext = file.name.slice(file.name.lastIndexOf('.')).toLowerCase();
    if (!ACCEPTED_EXTENSIONS.includes(ext)) {
      setError('Unsupported format. Choose a PDF (.pdf), Word (.docx), Excel (.xlsx), or PowerPoint (.pptx) file.');
      return;
    }
    if (file.size > 35 * 1024 * 1024) {
      setError('File exceeds the 35 MB limit.');
      return;
    }

    setError(null);
    setSummaryText('');
    setStructuredData(null);
    setQaHistory([]);
    setSelectedFile(file);
    setFileMime(MIME_BY_EXT[ext] || file.type);

    try {
      const b64 = await fileToBase64(file);
      setFileBase64(b64);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to read file.');
    }
  }

  async function runAnalysis(targetMode: AnalysisMode, questionOverride?: string) {
    if (!selectedFile || !fileBase64) {
      setError('Upload a PDF, Word, Excel, or PowerPoint file first.');
      return;
    }
    const question = (questionOverride ?? qaInput).trim();
    if (targetMode === 'qa' && !question) {
      setError('Enter a question to ask about the uploaded file.');
      return;
    }

    setError(null);
    setLoading(true);
    try {
      const response = await fetch('/api/docs/analyze', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fileName: selectedFile.name,
          mimeType: fileMime,
          dataBase64: fileBase64,
          mode: targetMode,
          question: targetMode === 'qa' ? question : undefined,
          history: targetMode === 'qa' ? qaHistory : undefined,
        }),
      });

      const data = await response.json();
      if (!response.ok) {
        throw new Error(data.error || 'Document analysis failed.');
      }

      if (targetMode === 'summary') {
        setSummaryText(data.text || '');
      } else if (targetMode === 'extract') {
        setStructuredData(data.structured || null);
      } else {
        setQaHistory((prev) => [
          ...prev,
          { role: 'user', text: question },
          { role: 'assistant', text: data.answer || '' },
        ]);
        setQaInput('');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to analyze document.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
      {/* Left Column: Upload & Mode Control */}
      <div className="lg:col-span-5 space-y-6">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-[#111827] dark:text-[#F1F5F9]">
            Academic Document Analyzer
          </h2>
          <p className="mt-2 text-sm leading-relaxed text-[#475569] dark:text-[#CBD5E1]">
            Upload syllabi, campus policies, grading rubrics, or project evidence files to summarize key points, extract structured data, and ask grounded questions via the server-side Gemini Helium API.
          </p>
        </div>

        <input
          ref={fileInputRef}
          type="file"
          accept=".pdf,.docx,.xlsx,.pptx"
          className="hidden"
          onChange={(e) => handleFileChosen(e.target.files?.[0])}
        />

        <button
          type="button"
          onClick={() => fileInputRef.current?.click()}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            handleFileChosen(e.dataTransfer.files?.[0]);
          }}
          className="w-full rounded-2xl border border-dashed border-[#B7C3DB] dark:border-[#33415F] bg-white dark:bg-[#131A2E] hover:border-[#273B7A] dark:hover:border-[#9EB2FF] p-8 text-center transition-colors"
        >
          <UploadCloud className="w-8 h-8 mx-auto text-[#273B7A] dark:text-[#9EB2FF]" />
          <p className="mt-3 text-sm font-semibold text-[#111827] dark:text-[#F1F5F9]">
            {selectedFile ? selectedFile.name : 'Drop a file or click to browse'}
          </p>
          <p className="mt-1 text-xs text-[#64748B] dark:text-[#94A3B8]">
            {selectedFile
              ? `${formatFileSize(selectedFile.size)} · ${fileMime.split('/').pop()?.toUpperCase()}`
              : 'Supports .pdf · .docx · .xlsx · .pptx (up to 35 MB)'}
          </p>
        </button>

        {/* Action Mode Segmented Control */}
        <div className="space-y-3">
          <p className="text-xs font-medium text-[#64748B] dark:text-[#94A3B8]">Analysis mode</p>
          <div className="grid grid-cols-3 gap-1 p-1 rounded-xl bg-[#EEF1F8] dark:bg-[#1B2440]">
            {[
              { id: 'summary' as const, label: 'Summarize' },
              { id: 'extract' as const, label: 'Extract Data' },
              { id: 'qa' as const, label: 'Ask File' },
            ].map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => setMode(item.id)}
                className={`py-2 px-3 text-xs font-semibold rounded-lg transition-colors whitespace-nowrap ${
                  mode === item.id
                    ? 'bg-white dark:bg-[#131A2E] text-[#111827] dark:text-[#F1F5F9] shadow-sm'
                    : 'text-[#475569] dark:text-[#94A3B8] hover:text-[#111827] dark:hover:text-[#F1F5F9]'
                }`}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>

        {mode !== 'qa' ? (
          <button
            type="button"
            disabled={!selectedFile || loading}
            onClick={() => runAnalysis(mode)}
            className="w-full h-11 rounded-xl bg-[#273B7A] dark:bg-[#9EB2FF] text-white dark:text-[#0B1020] text-sm font-semibold hover:bg-[#1E2E61] dark:hover:bg-[#b5c4ff] transition-colors flex items-center justify-center gap-2 disabled:opacity-50"
          >
            {loading && <Loader2 className="w-4 h-4 animate-spin" />}
            <span>{mode === 'summary' ? 'Summarize key points' : 'Extract structured data'}</span>
          </button>
        ) : (
          <div className="space-y-2.5">
            <textarea
              rows={3}
              value={qaInput}
              onChange={(e) => setQaInput(e.target.value)}
              placeholder="Ask a question grounded in this document (for example, what evidence is required before grading?)"
              className="w-full rounded-xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] px-3.5 py-2.5 text-sm text-[#111827] dark:text-[#F1F5F9] outline-none focus:border-[#273B7A] dark:focus:border-[#9EB2FF]"
            />
            <button
              type="button"
              disabled={!selectedFile || loading || !qaInput.trim()}
              onClick={() => runAnalysis('qa')}
              className="w-full h-11 rounded-xl bg-[#273B7A] dark:bg-[#9EB2FF] text-white dark:text-[#0B1020] text-sm font-semibold flex items-center justify-center gap-2 disabled:opacity-50"
            >
              {loading ? <Loader2 className="w-4 h-4 animate-spin" /> : <Send className="w-4 h-4" />}
              <span>Ask document</span>
            </button>
          </div>
        )}

        {error && (
          <div className="rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-3 text-xs text-red-700 dark:text-red-300">
            {error}
          </div>
        )}
      </div>

      {/* Right Column: Analysis Output */}
      <div className="lg:col-span-7 rounded-2xl border border-[#D9DFEC] dark:border-[#283352] bg-white dark:bg-[#131A2E] p-6 min-h-[440px]">
        {!selectedFile && !loading && (
          <div className="h-full min-h-[360px] flex flex-col items-center justify-center text-center px-6">
            <FileSpreadsheet className="w-9 h-9 text-[#94A3B8] mb-3" />
            <p className="text-sm font-semibold text-[#111827] dark:text-[#F1F5F9]">No document selected</p>
            <p className="mt-1.5 text-xs text-[#64748B] dark:text-[#94A3B8] max-w-sm">
              Upload a PDF, DOCX, XLSX, or PPTX file to run server-side analysis using standard MIME types. Files are processed statelessly.
            </p>
          </div>
        )}

        {selectedFile && loading && (
          <div className="h-full min-h-[360px] flex flex-col items-center justify-center gap-3">
            <Loader2 className="w-6 h-6 animate-spin text-[#273B7A] dark:text-[#9EB2FF]" />
            <p className="text-sm text-[#475569] dark:text-[#CBD5E1]">Analyzing {selectedFile.name} with Gemini Helium…</p>
          </div>
        )}

        {selectedFile && !loading && mode === 'summary' && (
          <div className="space-y-4">
            <div className="flex items-center gap-2 text-xs text-[#64748B] dark:text-[#94A3B8] border-b border-[#E2E8F0] dark:border-[#283352] pb-3">
              <FileText className="w-4 h-4" />
              <span className="truncate font-medium text-[#111827] dark:text-[#F1F5F9]">{selectedFile.name}</span>
              <span aria-hidden="true">·</span>
              <span>Summary</span>
            </div>
            {summaryText ? (
              <div className="text-sm leading-relaxed text-[#1E293B] dark:text-[#E2E8F0] whitespace-pre-wrap">
                {summaryText}
              </div>
            ) : (
              <p className="text-sm text-[#64748B] dark:text-[#94A3B8]">
                Click &ldquo;Summarize key points&rdquo; to generate a grounded summary of this file.
              </p>
            )}
          </div>
        )}

        {selectedFile && !loading && mode === 'extract' && (
          <div className="space-y-5">
            <div className="flex items-center gap-2 text-xs text-[#64748B] dark:text-[#94A3B8] border-b border-[#E2E8F0] dark:border-[#283352] pb-3">
              <FileSpreadsheet className="w-4 h-4" />
              <span className="truncate font-medium text-[#111827] dark:text-[#F1F5F9]">{selectedFile.name}</span>
              <span aria-hidden="true">·</span>
              <span>Structured Extraction</span>
            </div>

            {structuredData ? (
              <div className="space-y-5">
                <div>
                  <p className="text-xs text-[#64748B] dark:text-[#94A3B8]">{structuredData.documentType}</p>
                  <h3 className="text-lg font-bold text-[#111827] dark:text-[#F1F5F9]">{structuredData.title}</h3>
                  <p className="mt-2 text-sm text-[#475569] dark:text-[#CBD5E1] leading-relaxed">
                    {structuredData.executiveSummary}
                  </p>
                </div>

                {structuredData.structuredFields.length > 0 && (
                  <div className="overflow-x-auto border border-[#E2E8F0] dark:border-[#283352] rounded-xl">
                    <table className="w-full text-left text-xs">
                      <thead className="bg-[#F7F8FC] dark:bg-[#0B1020] text-[#64748B] dark:text-[#94A3B8]">
                        <tr>
                          <th className="py-2.5 px-3.5 font-semibold">Field</th>
                          <th className="py-2.5 px-3.5 font-semibold">Extracted value</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-[#E2E8F0] dark:divide-[#283352]">
                        {structuredData.structuredFields.map((row, idx) => (
                          <tr key={idx}>
                            <td className="py-2.5 px-3.5 font-medium text-[#111827] dark:text-[#F1F5F9] whitespace-nowrap">
                              {row.label}
                            </td>
                            <td className="py-2.5 px-3.5 font-mono tabular-nums text-[#475569] dark:text-[#CBD5E1]">
                              {row.value}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                {structuredData.keyPoints.length > 0 && (
                  <div className="space-y-2">
                    <h4 className="text-xs font-semibold text-[#111827] dark:text-[#F1F5F9]">Key points</h4>
                    <ul className="space-y-1.5 text-sm text-[#475569] dark:text-[#CBD5E1] list-disc list-inside">
                      {structuredData.keyPoints.map((point, idx) => (
                        <li key={idx}>{point}</li>
                      ))}
                    </ul>
                  </div>
                )}

                {structuredData.datesAndDeadlines.length > 0 && (
                  <div className="space-y-2">
                    <h4 className="text-xs font-semibold text-[#111827] dark:text-[#F1F5F9]">Dates & deadlines</h4>
                    <ul className="space-y-1 text-xs font-mono tabular-nums text-[#475569] dark:text-[#CBD5E1]">
                      {structuredData.datesAndDeadlines.map((d, idx) => (
                        <li key={idx}>{d}</li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            ) : (
              <p className="text-sm text-[#64748B] dark:text-[#94A3B8]">
                Click &ldquo;Extract structured data&rdquo; to parse fields, metrics, and deadlines into a structured table.
              </p>
            )}
          </div>
        )}

        {selectedFile && !loading && mode === 'qa' && (
          <div className="space-y-4">
            <div className="flex items-center gap-2 text-xs text-[#64748B] dark:text-[#94A3B8] border-b border-[#E2E8F0] dark:border-[#283352] pb-3">
              <FileText className="w-4 h-4" />
              <span className="truncate font-medium text-[#111827] dark:text-[#F1F5F9]">{selectedFile.name}</span>
              <span aria-hidden="true">·</span>
              <span>Grounded Q&A</span>
            </div>

            {qaHistory.length === 0 ? (
              <p className="text-sm text-[#64748B] dark:text-[#94A3B8]">
                Ask any question about {selectedFile.name}. Responses stay strictly grounded in the uploaded file content.
              </p>
            ) : (
              <div className="space-y-4 max-h-[420px] overflow-y-auto pr-1">
                {qaHistory.map((msg, idx) => (
                  <div
                    key={idx}
                    className={`rounded-xl p-3.5 text-sm leading-relaxed whitespace-pre-wrap ${
                      msg.role === 'user'
                        ? 'bg-[#EEF1F8] dark:bg-[#1B2440] text-[#111827] dark:text-[#F1F5F9] ml-8'
                        : 'border border-[#E2E8F0] dark:border-[#283352] text-[#1E293B] dark:text-[#E2E8F0] mr-4'
                    }`}
                  >
                    <p className="text-[11px] font-semibold mb-1 text-[#64748B] dark:text-[#94A3B8]">
                      {msg.role === 'user' ? 'Question' : 'Grounded answer'}
                    </p>
                    {msg.text}
                  </div>
                ))}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
