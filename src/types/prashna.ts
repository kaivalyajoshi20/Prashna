export type ScreenId =
  | 'splash'
  | 'welcome'
  | 'login'
  | 'google-auth'
  | 'registration'
  | 'email-verification'
  | 'verification-status'
  | 'account-type'
  | 'college-selection'
  | 'department-selection'
  | 'course-selection'
  | 'academic-year'
  | 'student-onboarding'
  | 'faculty-onboarding'
  | 'profile-creation'
  | 'dashboard'
  | 'profile'
  | 'settings'
  | 'qa-feed'
  | 'ask-question'
  | 'question-detail'
  | 'submit-answer'
  | 'comments-thread'
  | 'search-questions'
  | 'filter-questions'
  | 'bookmarks'
  | 'subject-feed'
  | 'department-feed'
  | 'notifications'
  | 'report-content'
  | 'project-dashboard'
  | 'create-project'
  | 'project-details'
  | 'team-management'
  | 'project-milestones'
  | 'evidence-submission'
  | 'submission-history'
  | 'faculty-approval-dashboard'
  | 'evidence-review'
  | 'approval-decision'
  | 'peer-assessment-dashboard'
  | 'peer-evaluation-form'
  | 'assessment-results'
  | 'faculty-evaluation-dashboard'
  | 'project-progress-timeline'
  | 'admin-dashboard'
  | 'admin-colleges'
  | 'admin-faculty-approvals'
  | 'admin-user-moderation'
  | 'admin-content-moderation'
  | 'admin-moderation-history'
  | 'admin-security-logs'
  | 'admin-platform-settings'
  | 'global-search'
  | 'unified-notifications';

export type PreviewRole = 'STUDENT' | 'FACULTY';
export type ThemeMode = 'system' | 'light' | 'dark';
export type WorkbenchTab = 'preview' | 'docs' | 'readiness';

export interface PreviewSessionState {
  isOnline: boolean;
  simulateLoading: boolean;
  role: PreviewRole;
  facultyApproved: boolean;
  emailVerified: boolean;
  verificationState: 'UNVERIFIED' | 'PENDING' | 'VERIFIED' | 'EXPIRED';
  displayName: string;
  bio: string;
  collegeId: string;
  collegeName: string;
  departmentId: string;
  department: string;
  courseId: string;
  courseName: string;
  academicYear: string;
  collegeEmail: string;
  googleEmail: string;
  designation: string;
  employeeId: string;
  notificationsOptIn: boolean;
  securityAlertsOptIn: boolean;
}

export interface AndroidManifestSummary {
  projectName: string;
  packageId: string;
  totalFiles: number;
  kotlinFiles: number;
  totalBytes: number;
  categoryCounts: Record<string, number>;
  files: Array<{
    path: string;
    bytes: number;
    category: string;
  }>;
}

export interface StructuredDocumentExtract {
  title: string;
  documentType: string;
  executiveSummary: string;
  keyPoints: string[];
  structuredFields: Array<{
    label: string;
    value: string;
  }>;
  datesAndDeadlines: string[];
}

export interface QaMessage {
  role: 'user' | 'assistant';
  text: string;
}

export interface SecurityTestResult {
  id: number;
  name: string;
  passed: boolean;
  detail: string;
}
