package com.prashna.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.prashna.app.core.security.AuthSessionState
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.ui.screens.auth.GoogleAuthScreen
import com.prashna.app.ui.screens.auth.LoginScreen
import com.prashna.app.ui.screens.college.AcademicYearSelectionScreen
import com.prashna.app.ui.screens.college.CollegeEcosystemViewModel
import com.prashna.app.ui.screens.college.CollegeSelectionScreen
import com.prashna.app.ui.screens.college.CourseSelectionScreen
import com.prashna.app.ui.screens.college.DepartmentSelectionScreen
import com.prashna.app.ui.screens.dashboard.DashboardPlaceholderScreen
import com.prashna.app.ui.screens.onboarding.FacultyOnboardingScreen
import com.prashna.app.ui.screens.onboarding.StudentOnboardingScreen
import com.prashna.app.ui.screens.onboarding.WelcomeScreen
import com.prashna.app.ui.screens.profile.ProfileCreationScreen
import com.prashna.app.ui.screens.profile.ProfileScreen
import com.prashna.app.ui.screens.registration.RegistrationScreen
import com.prashna.app.ui.screens.role.AccountTypeScreen
import com.prashna.app.ui.screens.settings.SettingsScreen
import com.prashna.app.ui.screens.splash.SplashScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.prashna.app.ui.screens.community.AskQuestionScreen
import com.prashna.app.ui.screens.community.BookmarksScreen
import com.prashna.app.ui.screens.community.CommentsThreadScreen
import com.prashna.app.ui.screens.community.CommunityViewModel
import com.prashna.app.ui.screens.community.DepartmentFeedScreen
import com.prashna.app.ui.screens.community.FilterQuestionsScreen
import com.prashna.app.ui.screens.community.NotificationsScreen
import com.prashna.app.ui.screens.community.QuestionDetailScreen
import com.prashna.app.ui.screens.community.QuestionFeedScreen
import com.prashna.app.ui.screens.community.ReportContentScreen
import com.prashna.app.ui.screens.community.SearchQuestionsScreen
import com.prashna.app.ui.screens.community.SubjectFeedScreen
import com.prashna.app.ui.screens.community.SubmitAnswerScreen
import com.prashna.app.ui.screens.verification.EmailVerificationScreen
import com.prashna.app.ui.screens.verification.VerificationStatusScreen
import com.prashna.app.ui.screens.projects.ApprovalDecisionScreen
import com.prashna.app.ui.screens.projects.AssessmentResultsScreen
import com.prashna.app.ui.screens.projects.CreateProjectScreen
import com.prashna.app.ui.screens.projects.EvidenceReviewScreen
import com.prashna.app.ui.screens.projects.EvidenceSubmissionScreen
import com.prashna.app.ui.screens.projects.FacultyApprovalDashboardScreen
import com.prashna.app.ui.screens.projects.FacultyEvaluationDashboardScreen
import com.prashna.app.ui.screens.projects.PeerAssessmentDashboardScreen
import com.prashna.app.ui.screens.projects.PeerEvaluationFormScreen
import com.prashna.app.ui.screens.projects.ProjectAssessmentViewModel
import com.prashna.app.ui.screens.projects.ProjectDashboardScreen
import com.prashna.app.ui.screens.projects.ProjectDetailsScreen
import com.prashna.app.ui.screens.projects.ProjectMilestonesScreen
import com.prashna.app.ui.screens.projects.ProjectProgressTimelineScreen
import com.prashna.app.ui.screens.projects.SubmissionHistoryScreen
import com.prashna.app.ui.screens.projects.TeamManagementScreen
import com.prashna.app.ui.screens.admin.AdminAndPlatformViewModel
import com.prashna.app.ui.screens.admin.AdminDashboardScreen
import com.prashna.app.ui.screens.admin.CollegeAndDomainManagementScreen
import com.prashna.app.ui.screens.admin.ContentModerationQueueScreen
import com.prashna.app.ui.screens.admin.FacultyApprovalQueueScreen
import com.prashna.app.ui.screens.admin.GlobalSearchScreen
import com.prashna.app.ui.screens.admin.ModerationHistoryScreen
import com.prashna.app.ui.screens.admin.PlatformSettingsScreen
import com.prashna.app.ui.screens.admin.SecurityAuditLogsScreen
import com.prashna.app.ui.screens.admin.UnifiedNotificationsScreen
import com.prashna.app.ui.screens.admin.UserModerationScreen

@Composable
fun PrashnaNavHost(isOnline: Boolean) {
    val navController = rememberNavController()
    val ecosystemViewModel: CollegeEcosystemViewModel = hiltViewModel()
    val communityViewModel: CommunityViewModel = hiltViewModel()
    val projectViewModel: ProjectAssessmentViewModel = hiltViewModel()
    val adminViewModel: AdminAndPlatformViewModel = hiltViewModel()
    var activeProfile by remember { mutableStateOf<UserProfile?>(null) }
    var chosenFlowRole by remember { mutableStateOf(AccountType.STUDENT) }
    var editingQuestionId by remember { mutableStateOf<String?>(null) }

    fun navigateClearingBackStack(route: PrashnaRoute) {
        navController.navigate(route.route) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = PrashnaRoute.Splash.route,
        enterTransition = {
            slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, animationSpec = tween(220))
        },
        exitTransition = {
            slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, animationSpec = tween(220))
        },
        popEnterTransition = {
            slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, animationSpec = tween(220))
        },
        popExitTransition = {
            slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, animationSpec = tween(220))
        },
    ) {
        composable(PrashnaRoute.Splash.route) {
            SplashScreen(
                onResolved = { session ->
                    val destination = when (session) {
                        is AuthSessionState.OnboardingRequired -> PrashnaRoute.Welcome
                        is AuthSessionState.Unauthenticated -> PrashnaRoute.Login
                        is AuthSessionState.VerificationRequired -> {
                            activeProfile = session.profile
                            PrashnaRoute.EmailVerification
                        }
                        is AuthSessionState.RoleSelectionRequired -> {
                            activeProfile = session.profile
                            PrashnaRoute.AccountType
                        }
                        is AuthSessionState.ProfileCreationRequired -> {
                            activeProfile = session.profile
                            PrashnaRoute.ProfileCreation
                        }
                        is AuthSessionState.FacultyApprovalPending -> {
                            activeProfile = session.profile
                            PrashnaRoute.VerificationStatus
                        }
                        is AuthSessionState.Authenticated -> {
                            activeProfile = session.profile
                            PrashnaRoute.Dashboard
                        }
                        AuthSessionState.Initializing -> PrashnaRoute.Login
                    }
                    navigateClearingBackStack(destination)
                },
            )
        }

        composable(PrashnaRoute.Welcome.route) {
            WelcomeScreen(onContinueToLogin = { navigateClearingBackStack(PrashnaRoute.Login) })
        }

        composable(PrashnaRoute.Login.route) {
            LoginScreen(
                onStartGoogleAuth = { navController.navigate(PrashnaRoute.GoogleAuth.route) },
                onViewOnboarding = { navController.navigate(PrashnaRoute.Welcome.route) },
            )
        }

        composable(PrashnaRoute.GoogleAuth.route) {
            GoogleAuthScreen(
                onBack = { navController.popBackStack() },
                onAuthenticated = { outcome ->
                    activeProfile = outcome.profile
                    val next = when {
                        outcome.isNewUser -> PrashnaRoute.Registration
                        !outcome.profile.isEmailVerified -> PrashnaRoute.EmailVerification
                        !outcome.profile.onboardingCompleted -> PrashnaRoute.AccountType
                        !outcome.profile.profileCompleted -> PrashnaRoute.ProfileCreation
                        else -> PrashnaRoute.Dashboard
                    }
                    navigateClearingBackStack(next)
                },
            )
        }

        composable(PrashnaRoute.Registration.route) {
            RegistrationScreen(
                displayName = activeProfile?.displayName ?: "Campus Member",
                googleEmail = "",
                onContinueToVerification = { navController.navigate(PrashnaRoute.EmailVerification.route) },
                onSwitchAccount = { navigateClearingBackStack(PrashnaRoute.GoogleAuth) },
            )
        }

        composable(PrashnaRoute.EmailVerification.route) {
            EmailVerificationScreen(
                isOnline = isOnline,
                onVerified = { profile ->
                    activeProfile = profile
                    val next = if (profile.hasActiveRole) PrashnaRoute.Dashboard else PrashnaRoute.AccountType
                    navigateClearingBackStack(next)
                },
                onSignOut = {
                    activeProfile = null
                    navigateClearingBackStack(PrashnaRoute.Login)
                },
            )
        }

        composable(PrashnaRoute.VerificationStatus.route) {
            VerificationStatusScreen(
                profile = activeProfile,
                onBack = {
                    if (!navController.popBackStack()) navigateClearingBackStack(PrashnaRoute.Dashboard)
                },
                onRetryVerification = { navigateClearingBackStack(PrashnaRoute.EmailVerification) },
                onContinueOnboarding = { navigateClearingBackStack(PrashnaRoute.AccountType) },
            )
        }

        composable(PrashnaRoute.AccountType.route) {
            AccountTypeScreen(
                onProceedAsStudent = {
                    chosenFlowRole = AccountType.STUDENT
                    navController.navigate(PrashnaRoute.CollegeSelection.route)
                },
                onProceedAsFaculty = {
                    chosenFlowRole = AccountType.FACULTY
                    navController.navigate(PrashnaRoute.CollegeSelection.route)
                },
            )
        }

        composable(PrashnaRoute.CollegeSelection.route) {
            CollegeSelectionScreen(
                viewModel = ecosystemViewModel,
                onBack = { navController.popBackStack() },
                onNext = { navController.navigate(PrashnaRoute.DepartmentSelection.route) },
            )
        }

        composable(PrashnaRoute.DepartmentSelection.route) {
            DepartmentSelectionScreen(
                viewModel = ecosystemViewModel,
                onBack = { navController.popBackStack() },
                onNext = {
                    if (chosenFlowRole == AccountType.FACULTY) {
                        navController.navigate(PrashnaRoute.FacultyOnboarding.route)
                    } else {
                        navController.navigate(PrashnaRoute.CourseSelection.route)
                    }
                },
            )
        }

        composable(PrashnaRoute.CourseSelection.route) {
            CourseSelectionScreen(
                viewModel = ecosystemViewModel,
                onBack = { navController.popBackStack() },
                onNext = { navController.navigate(PrashnaRoute.AcademicYearSelection.route) },
            )
        }

        composable(PrashnaRoute.AcademicYearSelection.route) {
            AcademicYearSelectionScreen(
                viewModel = ecosystemViewModel,
                onBack = { navController.popBackStack() },
                onNext = { navController.navigate(PrashnaRoute.StudentOnboarding.route) },
            )
        }

        composable(PrashnaRoute.StudentOnboarding.route) {
            StudentOnboardingScreen(
                isOnline = isOnline,
                viewModel = ecosystemViewModel,
                onBack = { navController.popBackStack() },
                onCompleted = { profile ->
                    activeProfile = profile
                    navigateClearingBackStack(PrashnaRoute.ProfileCreation)
                },
            )
        }

        composable(PrashnaRoute.FacultyOnboarding.route) {
            FacultyOnboardingScreen(
                isOnline = isOnline,
                viewModel = ecosystemViewModel,
                onBack = { navController.popBackStack() },
                onSubmitted = { profile ->
                    activeProfile = profile
                    if (profile.isAuthorizedFaculty) {
                        navigateClearingBackStack(PrashnaRoute.ProfileCreation)
                    } else {
                        navigateClearingBackStack(PrashnaRoute.VerificationStatus)
                    }
                },
            )
        }

        composable(PrashnaRoute.ProfileCreation.route) {
            ProfileCreationScreen(
                isOnline = isOnline,
                onCompleted = { navigateClearingBackStack(PrashnaRoute.Dashboard) },
            )
        }

        composable(PrashnaRoute.Dashboard.route) {
            DashboardPlaceholderScreen(
                isOnline = isOnline,
                onNavigate = { target ->
                    navController.navigate(target.route) {
                        popUpTo(PrashnaRoute.Dashboard.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }

        composable(PrashnaRoute.Profile.route) {
            ProfileScreen(
                isOnline = isOnline,
                onNavigate = { target ->
                    navController.navigate(target.route) {
                        popUpTo(PrashnaRoute.Dashboard.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onSignedOut = {
                    activeProfile = null
                    navigateClearingBackStack(PrashnaRoute.Login)
                },
            )
        }

        composable(PrashnaRoute.Settings.route) {
            SettingsScreen(
                onNavigate = { target ->
                    navController.navigate(target.route) {
                        popUpTo(PrashnaRoute.Dashboard.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onSignedOut = {
                    activeProfile = null
                    navigateClearingBackStack(PrashnaRoute.Login)
                },
            )
        }

        // ---------------------------------------------------------------------
        // Part 3: Anonymous Questions & Academic Community Screens
        // ---------------------------------------------------------------------
        composable(PrashnaRoute.QuestionFeed.route) {
            QuestionFeedScreen(
                isOnline = isOnline,
                viewModel = communityViewModel,
                onNavigate = { target ->
                    navController.navigate(target.route) {
                        popUpTo(PrashnaRoute.Dashboard.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onOpenQuestion = { qId -> navController.navigate(PrashnaRoute.QuestionDetail.createRoute(qId)) },
            )
        }

        composable(PrashnaRoute.AskQuestion.route) {
            AskQuestionScreen(
                viewModel = communityViewModel,
                editingQuestionId = editingQuestionId,
                onBack = {
                    editingQuestionId = null
                    navController.popBackStack()
                },
                onPublished = { qId ->
                    editingQuestionId = null
                    navController.navigate(PrashnaRoute.QuestionDetail.createRoute(qId)) {
                        popUpTo(PrashnaRoute.AskQuestion.route) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = PrashnaRoute.QuestionDetail.route,
            arguments = listOf(navArgument("questionId") { type = NavType.StringType }),
        ) { backStack ->
            val qId = backStack.arguments?.getString("questionId").orEmpty()
            QuestionDetailScreen(
                questionId = qId,
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onEditQuestion = { id ->
                    editingQuestionId = id
                    navController.navigate(PrashnaRoute.AskQuestion.route)
                },
                onWriteAnswer = { id -> navController.navigate(PrashnaRoute.SubmitAnswer.createRoute(id)) },
                onOpenComments = { id -> navController.navigate(PrashnaRoute.CommentsThread.createRoute(id)) },
                onReportContent = { navController.navigate(PrashnaRoute.ReportContent.route) },
            )
        }

        composable(
            route = PrashnaRoute.SubmitAnswer.route,
            arguments = listOf(navArgument("questionId") { type = NavType.StringType }),
        ) { backStack ->
            val qId = backStack.arguments?.getString("questionId").orEmpty()
            SubmitAnswerScreen(
                questionId = qId,
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onSubmitted = { navController.popBackStack() },
            )
        }

        composable(
            route = PrashnaRoute.CommentsThread.route,
            arguments = listOf(navArgument("questionId") { type = NavType.StringType }),
        ) { backStack ->
            val qId = backStack.arguments?.getString("questionId").orEmpty()
            CommentsThreadScreen(
                questionId = qId,
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onReportContent = { navController.navigate(PrashnaRoute.ReportContent.route) },
            )
        }

        composable(PrashnaRoute.SearchQuestions.route) {
            SearchQuestionsScreen(
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onOpenQuestion = { qId -> navController.navigate(PrashnaRoute.QuestionDetail.createRoute(qId)) },
            )
        }

        composable(PrashnaRoute.FilterQuestions.route) {
            FilterQuestionsScreen(
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onApplied = { navController.popBackStack() },
            )
        }

        composable(PrashnaRoute.Bookmarks.route) {
            BookmarksScreen(
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onOpenQuestion = { qId -> navController.navigate(PrashnaRoute.QuestionDetail.createRoute(qId)) },
            )
        }

        composable(PrashnaRoute.SubjectFeed.route) {
            SubjectFeedScreen(
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onOpenQuestion = { qId -> navController.navigate(PrashnaRoute.QuestionDetail.createRoute(qId)) },
            )
        }

        composable(PrashnaRoute.DepartmentFeed.route) {
            DepartmentFeedScreen(
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onOpenQuestion = { qId -> navController.navigate(PrashnaRoute.QuestionDetail.createRoute(qId)) },
            )
        }

        composable(PrashnaRoute.Notifications.route) {
            NotificationsScreen(
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onOpenQuestion = { qId -> navController.navigate(PrashnaRoute.QuestionDetail.createRoute(qId)) },
            )
        }

        composable(PrashnaRoute.ReportContent.route) {
            ReportContentScreen(
                viewModel = communityViewModel,
                onBack = { navController.popBackStack() },
                onSubmitted = { navController.popBackStack() },
            )
        }

        // ---------------------------------------------------------------------
        // Part 4: Project Assessment, Faculty Approval & Confidential Peer Eval
        // ---------------------------------------------------------------------
        composable(PrashnaRoute.ProjectDashboard.route) {
            ProjectDashboardScreen(
                isOnline = isOnline,
                viewModel = projectViewModel,
                onNavigate = { target ->
                    navController.navigate(target.route) {
                        popUpTo(PrashnaRoute.Dashboard.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onOpenProject = { pId -> navController.navigate(PrashnaRoute.ProjectDetails.createRoute(pId)) },
            )
        }

        composable(PrashnaRoute.CreateProject.route) {
            CreateProjectScreen(
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onCreated = { pId ->
                    navController.navigate(PrashnaRoute.ProjectDetails.createRoute(pId)) {
                        popUpTo(PrashnaRoute.CreateProject.route) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = PrashnaRoute.ProjectDetails.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            ProjectDetailsScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onOpenTeam = { id -> navController.navigate(PrashnaRoute.TeamManagement.createRoute(id)) },
                onOpenMilestones = { id -> navController.navigate(PrashnaRoute.ProjectMilestones.createRoute(id)) },
                onOpenSubmitEvidence = { id -> navController.navigate(PrashnaRoute.EvidenceSubmission.createRoute(id)) },
                onOpenHistory = { id -> navController.navigate(PrashnaRoute.SubmissionHistory.createRoute(id)) },
                onOpenResults = { id -> navController.navigate(PrashnaRoute.AssessmentResults.createRoute(id)) },
                onOpenTimeline = { id -> navController.navigate(PrashnaRoute.ProjectProgressTimeline.createRoute(id)) },
            )
        }

        composable(
            route = PrashnaRoute.TeamManagement.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            TeamManagementScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = PrashnaRoute.ProjectMilestones.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            ProjectMilestonesScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = PrashnaRoute.EvidenceSubmission.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            EvidenceSubmissionScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onSubmitted = { id ->
                    navController.navigate(PrashnaRoute.SubmissionHistory.createRoute(id)) {
                        popUpTo(PrashnaRoute.EvidenceSubmission.route) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = PrashnaRoute.SubmissionHistory.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            SubmissionHistoryScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onOpenEvidenceReview = { sId -> navController.navigate(PrashnaRoute.EvidenceReview.createRoute(sId)) },
                onResubmit = { id -> navController.navigate(PrashnaRoute.EvidenceSubmission.createRoute(id)) },
            )
        }

        composable(PrashnaRoute.FacultyApprovalDashboard.route) {
            FacultyApprovalDashboardScreen(
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onOpenReview = { pId -> navController.navigate(PrashnaRoute.SubmissionHistory.createRoute(pId)) },
                onOpenFacultyEvaluations = { pId -> navController.navigate(PrashnaRoute.FacultyEvaluationDashboard.createRoute(pId)) },
            )
        }

        composable(
            route = PrashnaRoute.EvidenceReview.route,
            arguments = listOf(navArgument("submissionId") { type = NavType.StringType }),
        ) { backStack ->
            val sId = backStack.arguments?.getString("submissionId").orEmpty()
            EvidenceReviewScreen(
                submissionId = sId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onOpenDecision = { id -> navController.navigate(PrashnaRoute.ApprovalDecision.createRoute(id)) },
            )
        }

        composable(
            route = PrashnaRoute.ApprovalDecision.route,
            arguments = listOf(navArgument("submissionId") { type = NavType.StringType }),
        ) { backStack ->
            val sId = backStack.arguments?.getString("submissionId").orEmpty()
            ApprovalDecisionScreen(
                submissionId = sId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onCompleted = { navController.popBackStack() },
            )
        }

        composable(PrashnaRoute.PeerAssessmentDashboard.route) {
            PeerAssessmentDashboardScreen(
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onStartEvaluation = { aId -> navController.navigate(PrashnaRoute.PeerEvaluationForm.createRoute(aId)) },
            )
        }

        composable(
            route = PrashnaRoute.PeerEvaluationForm.route,
            arguments = listOf(navArgument("assignmentId") { type = NavType.StringType }),
        ) { backStack ->
            val aId = backStack.arguments?.getString("assignmentId").orEmpty()
            PeerEvaluationFormScreen(
                assignmentId = aId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
                onSubmitted = { navController.popBackStack() },
            )
        }

        composable(
            route = PrashnaRoute.AssessmentResults.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            AssessmentResultsScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = PrashnaRoute.FacultyEvaluationDashboard.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            FacultyEvaluationDashboardScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = PrashnaRoute.ProjectProgressTimeline.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { backStack ->
            val pId = backStack.arguments?.getString("projectId").orEmpty()
            ProjectProgressTimelineScreen(
                projectId = pId,
                viewModel = projectViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        // ---------------------------------------------------------------------
        // Part 5: Platform Super Admin, Moderation, Global Search & Unified Hub
        // ---------------------------------------------------------------------
        composable(PrashnaRoute.AdminDashboard.route) {
            AdminDashboardScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
                onNavigate = { target -> navController.navigate(target.route) },
            )
        }
        composable(PrashnaRoute.AdminColleges.route) {
            CollegeAndDomainManagementScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(PrashnaRoute.AdminFacultyApprovals.route) {
            FacultyApprovalQueueScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(PrashnaRoute.AdminUserModeration.route) {
            UserModerationScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(PrashnaRoute.AdminContentModeration.route) {
            ContentModerationQueueScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(PrashnaRoute.AdminModerationHistory.route) {
            ModerationHistoryScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(PrashnaRoute.AdminSecurityLogs.route) {
            SecurityAuditLogsScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(PrashnaRoute.AdminPlatformSettings.route) {
            PlatformSettingsScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(PrashnaRoute.GlobalSearch.route) {
            GlobalSearchScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
                onOpenRoute = { route ->
                    runCatching { navController.navigate(route) }
                },
            )
        }
        composable(PrashnaRoute.UnifiedNotifications.route) {
            UnifiedNotificationsScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
                onOpenLegacyNotifications = { navController.navigate(PrashnaRoute.Notifications.route) },
            )
        }
    }
}
