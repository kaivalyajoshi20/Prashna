package com.prashna.app.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.prashna.app.core.config.AppConfig
import com.prashna.app.data.repository.FirebaseCollegeEcosystemRepository
import com.prashna.app.data.repository.FirebaseProfileStorageRepository
import com.prashna.app.data.repository.FirebaseAuthRepository
import com.prashna.app.data.repository.FirebaseAnswerCommentRepository
import com.prashna.app.data.repository.FirebaseAttachmentStorageRepository
import com.prashna.app.data.repository.FirebaseCommunityNotificationRepository
import com.prashna.app.data.repository.FirebaseCommunityQuestionRepository
import com.prashna.app.data.repository.FirebaseEngagementRepository
import com.prashna.app.data.repository.FirebaseNotificationRepository
import com.prashna.app.data.repository.FirebasePeerEvaluationRepository
import com.prashna.app.data.repository.FirebaseProjectEvidenceSubmissionRepository
import com.prashna.app.data.repository.FirebaseProjectManagementRepository
import com.prashna.app.data.repository.FirebaseUserRepository
import com.prashna.app.data.repository.FirebaseVerificationRepository
import com.prashna.app.domain.repository.AnswerCommentRepository
import com.prashna.app.domain.repository.AttachmentStorageRepository
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.CollegeEcosystemRepository
import com.prashna.app.domain.repository.CommunityNotificationRepository
import com.prashna.app.domain.repository.CommunityQuestionRepository
import com.prashna.app.domain.repository.EngagementRepository
import com.prashna.app.domain.repository.NotificationRepository
import com.prashna.app.domain.repository.PeerEvaluationRepository
import com.prashna.app.domain.repository.ProfileStorageRepository
import com.prashna.app.domain.repository.ProjectEvidenceSubmissionRepository
import com.prashna.app.domain.repository.ProjectManagementRepository
import com.prashna.app.data.repository.FirebaseGlobalSearchRepository
import com.prashna.app.data.repository.FirebasePlatformAdminRepository
import com.prashna.app.domain.repository.GlobalSearchRepository
import com.prashna.app.domain.repository.PlatformAdminRepository
import com.prashna.app.domain.repository.UserRepository
import com.prashna.app.domain.repository.VerificationRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore {
        val dbId = AppConfig.firebaseDatabaseId
        return if (dbId.isBlank() || dbId == "(default)") {
            FirebaseFirestore.getInstance()
        } else {
            FirebaseFirestore.getInstance(dbId)
        }
    }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = FirebaseStorage.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseMessaging(): FirebaseMessaging = FirebaseMessaging.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFunctions(): FirebaseFunctions =
        FirebaseFunctions.getInstance(AppConfig.cloudFunctionsRegion)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: FirebaseUserRepository): UserRepository

    @Binds
    @Singleton
    abstract fun bindVerificationRepository(impl: FirebaseVerificationRepository): VerificationRepository

    @Binds
    @Singleton
    abstract fun bindCollegeEcosystemRepository(impl: FirebaseCollegeEcosystemRepository): CollegeEcosystemRepository

    @Binds
    @Singleton
    abstract fun bindProfileStorageRepository(impl: FirebaseProfileStorageRepository): ProfileStorageRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: FirebaseNotificationRepository): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindCommunityQuestionRepository(impl: FirebaseCommunityQuestionRepository): CommunityQuestionRepository

    @Binds
    @Singleton
    abstract fun bindAnswerCommentRepository(impl: FirebaseAnswerCommentRepository): AnswerCommentRepository

    @Binds
    @Singleton
    abstract fun bindEngagementRepository(impl: FirebaseEngagementRepository): EngagementRepository

    @Binds
    @Singleton
    abstract fun bindCommunityNotificationRepository(impl: FirebaseCommunityNotificationRepository): CommunityNotificationRepository

    @Binds
    @Singleton
    abstract fun bindAttachmentStorageRepository(impl: FirebaseAttachmentStorageRepository): AttachmentStorageRepository

    @Binds
    @Singleton
    abstract fun bindProjectManagementRepository(impl: FirebaseProjectManagementRepository): ProjectManagementRepository

    @Binds
    @Singleton
    abstract fun bindProjectEvidenceSubmissionRepository(impl: FirebaseProjectEvidenceSubmissionRepository): ProjectEvidenceSubmissionRepository

    @Binds
    @Singleton
    abstract fun bindPeerEvaluationRepository(impl: FirebasePeerEvaluationRepository): PeerEvaluationRepository

    @Binds
    @Singleton
    abstract fun bindPlatformAdminRepository(impl: FirebasePlatformAdminRepository): PlatformAdminRepository

    @Binds
    @Singleton
    abstract fun bindGlobalSearchRepository(impl: FirebaseGlobalSearchRepository): GlobalSearchRepository
}
