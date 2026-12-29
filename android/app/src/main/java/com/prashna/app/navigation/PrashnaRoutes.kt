package com.prashna.app.navigation

sealed class PrashnaRoute(val route: String) {
    // Part 1 routes (preserved)
    data object Splash : PrashnaRoute("splash")
    data object Welcome : PrashnaRoute("welcome")
    data object Login : PrashnaRoute("login")
    data object GoogleAuth : PrashnaRoute("google_auth")
    data object EmailVerification : PrashnaRoute("email_verification")
    data object AccountType : PrashnaRoute("account_type")
    data object Dashboard : PrashnaRoute("dashboard")
    data object Profile : PrashnaRoute("profile")
    data object Settings : PrashnaRoute("settings")

    // Part 2 routes (authentication, college ecosystem & onboarding)
    data object Registration : PrashnaRoute("registration")
    data object VerificationStatus : PrashnaRoute("verification_status")
    data object CollegeSelection : PrashnaRoute("college_selection")
    data object DepartmentSelection : PrashnaRoute("department_selection")
    data object CourseSelection : PrashnaRoute("course_selection")
    data object AcademicYearSelection : PrashnaRoute("academic_year_selection")
    data object StudentOnboarding : PrashnaRoute("student_onboarding")
    data object FacultyOnboarding : PrashnaRoute("faculty_onboarding")
    data object ProfileCreation : PrashnaRoute("profile_creation")

    // Part 3 routes (anonymous questions & academic community)
    data object QuestionFeed : PrashnaRoute("question_feed")
    data object AskQuestion : PrashnaRoute("ask_question")
    data object QuestionDetail : PrashnaRoute("question_detail/{questionId}") {
        fun createRoute(questionId: String) = "question_detail/$questionId"
    }
    data object SubmitAnswer : PrashnaRoute("submit_answer/{questionId}") {
        fun createRoute(questionId: String) = "submit_answer/$questionId"
    }
    data object CommentsThread : PrashnaRoute("comments_thread/{questionId}") {
        fun createRoute(questionId: String) = "comments_thread/$questionId"
    }
    data object SearchQuestions : PrashnaRoute("search_questions")
    data object FilterQuestions : PrashnaRoute("filter_questions")
    data object Bookmarks : PrashnaRoute("bookmarks")
    data object SubjectFeed : PrashnaRoute("subject_feed")
    data object DepartmentFeed : PrashnaRoute("department_feed")
    data object Notifications : PrashnaRoute("notifications")
    data object ReportContent : PrashnaRoute("report_content")

    // Part 4 routes (project assessment, faculty approval & confidential peer evaluation)
    data object ProjectDashboard : PrashnaRoute("project_dashboard")
    data object CreateProject : PrashnaRoute("create_project")
    data object ProjectDetails : PrashnaRoute("project_details/{projectId}") {
        fun createRoute(projectId: String) = "project_details/$projectId"
    }
    data object TeamManagement : PrashnaRoute("team_management/{projectId}") {
        fun createRoute(projectId: String) = "team_management/$projectId"
    }
    data object ProjectMilestones : PrashnaRoute("project_milestones/{projectId}") {
        fun createRoute(projectId: String) = "project_milestones/$projectId"
    }
    data object EvidenceSubmission : PrashnaRoute("evidence_submission/{projectId}") {
        fun createRoute(projectId: String) = "evidence_submission/$projectId"
    }
    data object SubmissionHistory : PrashnaRoute("submission_history/{projectId}") {
        fun createRoute(projectId: String) = "submission_history/$projectId"
    }
    data object FacultyApprovalDashboard : PrashnaRoute("faculty_approval_dashboard")
    data object EvidenceReview : PrashnaRoute("evidence_review/{submissionId}") {
        fun createRoute(submissionId: String) = "evidence_review/$submissionId"
    }
    data object ApprovalDecision : PrashnaRoute("approval_decision/{submissionId}") {
        fun createRoute(submissionId: String) = "approval_decision/$submissionId"
    }
    data object PeerAssessmentDashboard : PrashnaRoute("peer_assessment_dashboard")
    data object PeerEvaluationForm : PrashnaRoute("peer_evaluation_form/{assignmentId}") {
        fun createRoute(assignmentId: String) = "peer_evaluation_form/$assignmentId"
    }
    data object AssessmentResults : PrashnaRoute("assessment_results/{projectId}") {
        fun createRoute(projectId: String) = "assessment_results/$projectId"
    }
    data object FacultyEvaluationDashboard : PrashnaRoute("faculty_evaluation_dashboard/{projectId}") {
        fun createRoute(projectId: String) = "faculty_evaluation_dashboard/$projectId"
    }
    data object ProjectProgressTimeline : PrashnaRoute("project_progress_timeline/{projectId}") {
        fun createRoute(projectId: String) = "project_progress_timeline/$projectId"
    }

    // Part 5 routes (single platform-wide super admin, moderation, global search & unified notifications)
    data object AdminDashboard : PrashnaRoute("admin_dashboard")
    data object AdminColleges : PrashnaRoute("admin_colleges")
    data object AdminFacultyApprovals : PrashnaRoute("admin_faculty_approvals")
    data object AdminUserModeration : PrashnaRoute("admin_user_moderation")
    data object AdminContentModeration : PrashnaRoute("admin_content_moderation")
    data object AdminModerationHistory : PrashnaRoute("admin_moderation_history")
    data object AdminSecurityLogs : PrashnaRoute("admin_security_logs")
    data object AdminPlatformSettings : PrashnaRoute("admin_platform_settings")
    data object GlobalSearch : PrashnaRoute("global_search")
    data object UnifiedNotifications : PrashnaRoute("unified_notifications")
}
