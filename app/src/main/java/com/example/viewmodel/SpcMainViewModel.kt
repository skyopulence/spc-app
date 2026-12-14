package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SpcAiTranslationService
import com.example.data.AcademyCurriculum
import com.example.data.CommunityMessage
import com.example.data.CountryLanguageCatalog
import com.example.data.CountryOption
import com.example.data.InterestTrack
import com.example.data.LanguageOption
import com.example.data.LocalizedAcademyModule
import com.example.data.LocalizedUiStrings
import com.example.data.MemberProfile
import com.example.data.QuickTranslationResult
import com.example.data.SpcChannel
import com.example.data.TrainingProgress
import com.example.data.TravelBooking
import com.example.firebase.SpcRepository
import com.example.network.SpcMembershipSyncManager
import com.example.network.SpcSyncException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SpcMainViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface MembershipSyncUiState {
    data object Idle : MembershipSyncUiState
    data object Syncing : MembershipSyncUiState
    data class Synced(val message: String) : MembershipSyncUiState
    data class NeedsReverification(val message: String) : MembershipSyncUiState
    data class Error(val message: String) : MembershipSyncUiState
}

sealed interface LessonTranslationState {
    data object Idle : LessonTranslationState
    data object Loading : LessonTranslationState
    data class Ready(val localized: LocalizedAcademyModule) : LessonTranslationState
    data class Error(val message: String) : LessonTranslationState
}

sealed interface InterpreterUiState {
    data object Idle : InterpreterUiState
    data object Loading : InterpreterUiState
    data class Success(val result: QuickTranslationResult) : InterpreterUiState
    data class Error(val message: String) : InterpreterUiState
}

class SpcMainViewModel(
    private val repository: SpcRepository,
    private val aiService: SpcAiTranslationService,
    private val syncManager: SpcMembershipSyncManager,
    val currentUserId: String
) : ViewModel() {

    // 1. Member Profile Stream (two-tier Flow error unwrapping)
    val profileState: StateFlow<UiState<MemberProfile?>> = repository.observeMemberProfile(currentUserId)
        .map<MemberProfile?, UiState<MemberProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing member profile", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to load member profile."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    // 2. Travel Bookings / Synced Travel Payments Stream (/users/{userId}/travel_bookings)
    val travelBookingsState: StateFlow<UiState<List<TravelBooking>>> =
        repository.observeTravelBookings(currentUserId)
            .map<List<TravelBooking>, UiState<List<TravelBooking>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing travel bookings", rootError)
                emit(UiState.Error(rootError.message ?: "Unable to load travel bookings."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    // 3. Training Progress Stream (two-tier Flow error unwrapping)
    val trainingProgressState: StateFlow<UiState<List<TrainingProgress>>> =
        repository.observeTrainingProgress(currentUserId)
            .map<List<TrainingProgress>, UiState<List<TrainingProgress>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing training progress", rootError)
                emit(UiState.Error(rootError.message ?: "Unable to load academy progress."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    // 4. Active Community Channel & Real-Time Messages Stream
    private val _selectedChannel = MutableStateFlow(SpcChannel.GLOBAL_LOUNGE)
    val selectedChannel: StateFlow<SpcChannel> = _selectedChannel.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val messagesState: StateFlow<UiState<List<CommunityMessage>>> = _selectedChannel
        .flatMapLatest { channel ->
            repository.observeChannelMessages(channel)
                .map<List<CommunityMessage>, UiState<List<CommunityMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing channel messages", rootError)
                    emit(UiState.Error(rootError.message ?: "Unable to load community messages."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    // 5. Website Membership Sync State
    private val _membershipSyncState = MutableStateFlow<MembershipSyncUiState>(MembershipSyncUiState.Idle)
    val membershipSyncState: StateFlow<MembershipSyncUiState> = _membershipSyncState.asStateFlow()

    // 6. Dynamic Native Language State (drives app-wide UI + chat + lesson conversion)
    private val _activeLanguage = MutableStateFlow(CountryLanguageCatalog.findLanguageByCode("en"))
    val activeLanguage: StateFlow<LanguageOption> = _activeLanguage.asStateFlow()

    private val _uiStrings = MutableStateFlow(LocalizedUiStrings())
    val uiStrings: StateFlow<LocalizedUiStrings> = _uiStrings.asStateFlow()

    private val _isTranslatingUi = MutableStateFlow(false)
    val isTranslatingUi: StateFlow<Boolean> = _isTranslatingUi.asStateFlow()

    private val _localizedCoursePreviews = MutableStateFlow<Map<String, Triple<String, String, String>>>(emptyMap())
    val localizedCoursePreviews: StateFlow<Map<String, Triple<String, String, String>>> =
        _localizedCoursePreviews.asStateFlow()

    private val _translatedMessages = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedMessages: StateFlow<Map<String, String>> = _translatedMessages.asStateFlow()

    private val _isTranslatingChat = MutableStateFlow(false)
    val isTranslatingChat: StateFlow<Boolean> = _isTranslatingChat.asStateFlow()

    private val _lessonState = MutableStateFlow<LessonTranslationState>(LessonTranslationState.Idle)
    val lessonState: StateFlow<LessonTranslationState> = _lessonState.asStateFlow()

    private val _interpreterState = MutableStateFlow<InterpreterUiState>(InterpreterUiState.Idle)
    val interpreterState: StateFlow<InterpreterUiState> = _interpreterState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private var uiTranslationJob: Job? = null
    private var chatTranslationJob: Job? = null
    private var lessonTranslationJob: Job? = null
    private val inFlightMessageKeys = mutableSetOf<String>()

    init {
        // Automatically complete linking if the user already verified their skyprosperityclub.com
        // credentials on AuthScreen before completing Google Sign-In.
        viewModelScope.launch {
            val pendingResult = syncManager.completePendingVerifiedSessionIfPresent()
            pendingResult?.fold(
                onSuccess = { synced ->
                    val lang = CountryLanguageCatalog.findLanguageByCode(synced.nativeLanguageCode)
                    applyLanguageConversion(lang)
                    val msg = "Synced verified SPC Member ${synced.membershipId} from skyprosperityclub.com."
                    _membershipSyncState.value = MembershipSyncUiState.Synced(msg)
                    _actionMessage.value = msg
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Could not complete verified SPC account link."
                    _membershipSyncState.value = MembershipSyncUiState.Error(msg)
                    _actionMessage.value = msg
                }
            )
        }

        viewModelScope.launch {
            profileState.collect { state ->
                if (state is UiState.Success && state.data != null) {
                    val profileLang = CountryLanguageCatalog.findLanguageByCode(state.data.nativeLanguageCode)
                    if (_activeLanguage.value.code != profileLang.code ||
                        _uiStrings.value.languageCode != profileLang.code
                    ) {
                        applyLanguageConversion(profileLang)
                    }
                }
            }
        }

        viewModelScope.launch {
            messagesState.collect { state ->
                if (state is UiState.Success) {
                    translatePendingMessages(state.data, _activeLanguage.value)
                }
            }
        }
    }

    fun selectChannel(channel: SpcChannel) {
        _selectedChannel.value = channel
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearSyncState() {
        _membershipSyncState.value = MembershipSyncUiState.Idle
    }

    fun onBeforeSignOut() {
        viewModelScope.launch {
            syncManager.clearWebsiteSession()
        }
    }

    // --- AUTHORITATIVE SKYPROSPERITYCLUB.COM (v90) LINKING, REGISTRATION & SYNC ---

    fun linkExistingWebsiteMember(email: String, password: String) {
        viewModelScope.launch {
            _isSaving.value = true
            _membershipSyncState.value = MembershipSyncUiState.Syncing
            val result = syncManager.verifyAndLinkExistingMember(email, password)
            _isSaving.value = false
            result.fold(
                onSuccess = { syncedProfile ->
                    val lang = CountryLanguageCatalog.findLanguageByCode(syncedProfile.nativeLanguageCode)
                    applyLanguageConversion(lang)
                    val msg = "Verified SPC Member ${syncedProfile.membershipId} synced from skyprosperityclub.com."
                    _membershipSyncState.value = MembershipSyncUiState.Synced(msg)
                    _actionMessage.value = msg
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Failed to verify existing SPC membership."
                    _membershipSyncState.value = MembershipSyncUiState.Error(msg)
                    _actionMessage.value = msg
                }
            )
        }
    }

    fun registerAuthoritativeWebsiteMember(
        displayName: String,
        email: String,
        password: String,
        mobileWithCountryCode: String,
        sponsorCode: String?,
        country: CountryOption,
        language: LanguageOption,
        track: InterestTrack
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _membershipSyncState.value = MembershipSyncUiState.Syncing
            val result = syncManager.registerNewAuthoritativeMember(
                displayName = displayName,
                email = email,
                password = password,
                mobileWithCountryCode = mobileWithCountryCode,
                sponsorCode = sponsorCode,
                country = country,
                language = language,
                track = track
            )
            _isSaving.value = false
            result.fold(
                onSuccess = { syncedProfile ->
                    val syncedLang = CountryLanguageCatalog.findLanguageByCode(syncedProfile.nativeLanguageCode)
                    applyLanguageConversion(syncedLang)
                    val msg = "Registered on skyprosperityclub.com (SPC ID: ${syncedProfile.membershipId})."
                    _membershipSyncState.value = MembershipSyncUiState.Synced(msg)
                    _actionMessage.value = msg
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Authoritative SPC registration failed."
                    _membershipSyncState.value = MembershipSyncUiState.Error(msg)
                    _actionMessage.value = msg
                }
            )
        }
    }

    fun completePendingMemberOnboarding(
        displayName: String,
        country: CountryOption,
        language: LanguageOption,
        track: InterestTrack
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createMemberProfile(displayName, country, language, track)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    applyLanguageConversion(language)
                    _actionMessage.value = "Profile created (unlinked). Link your skyprosperityclub.com account anytime in Passport."
                },
                onFailure = { error ->
                    _actionMessage.value = error.localizedMessage ?: "Failed to create member profile."
                }
            )
        }
    }

    fun refreshWebsiteMembershipSync() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _membershipSyncState.value = MembershipSyncUiState.Syncing
            val result = syncManager.refreshMemberFromWebsite(profile)
            result.fold(
                onSuccess = { synced ->
                    val lang = CountryLanguageCatalog.findLanguageByCode(synced.nativeLanguageCode)
                    if (lang.code != _activeLanguage.value.code) {
                        applyLanguageConversion(lang)
                    }
                    val msg = "Synced live SPC ID ${synced.membershipId}, card & travel payments."
                    _membershipSyncState.value = MembershipSyncUiState.Synced(msg)
                    _actionMessage.value = msg
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Could not sync with skyprosperityclub.com."
                    if (error is SpcSyncException.Unauthorized) {
                        _membershipSyncState.value = MembershipSyncUiState.NeedsReverification(msg)
                    } else {
                        _membershipSyncState.value = MembershipSyncUiState.Error(msg)
                    }
                    _actionMessage.value = msg
                }
            )
        }
    }

    // --- MEMBER PREFERENCE UPDATES ---

    fun updateMemberCountryAndLanguage(
        country: CountryOption,
        language: LanguageOption,
        displayNameOverride: String? = null,
        trackOverride: InterestTrack? = null
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val name = (displayNameOverride ?: profile.displayName).ifBlank { "SPC Member" }
        val track = trackOverride ?: InterestTrack.fromKey(profile.interestTrack)

        applyLanguageConversion(language)

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateMemberPreferences(name, country, language, track)
            _isSaving.value = false
            result.onFailure { error ->
                _actionMessage.value = error.localizedMessage ?: "Failed to save language preference."
            }
        }
    }

    fun switchNativeLanguageQuickly(language: LanguageOption) {
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile != null) {
            val country = CountryLanguageCatalog.findCountryByCode(profile.countryCode)
            updateMemberCountryAndLanguage(country = country, language = language)
        } else {
            applyLanguageConversion(language)
        }
    }

    private fun applyLanguageConversion(targetLang: LanguageOption) {
        _activeLanguage.value = targetLang
        uiTranslationJob?.cancel()
        uiTranslationJob = viewModelScope.launch {
            if (targetLang.code.equals("en", ignoreCase = true)) {
                _uiStrings.value = LocalizedUiStrings(languageCode = "en")
                _localizedCoursePreviews.value = emptyMap()
                _isTranslatingUi.value = false
            } else {
                _isTranslatingUi.value = true
                val uiResult = aiService.translateUiStrings(targetLang)
                uiResult.fold(
                    onSuccess = { localized ->
                        _uiStrings.value = localized
                    },
                    onFailure = { error ->
                        _actionMessage.value = error.localizedMessage
                            ?: "Could not translate interface into ${targetLang.englishName}."
                    }
                )
                val catalogResult = aiService.translateCourseCatalog(AcademyCurriculum.modules, targetLang)
                catalogResult.onSuccess { previews ->
                    _localizedCoursePreviews.value = previews
                }
                _isTranslatingUi.value = false
            }
            val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
            translatePendingMessages(currentMessages, targetLang)
        }
    }

    // --- GLOBAL COMMUNITY CHAT & REAL-TIME TRANSLATION ---

    fun sendCommunityMessage(text: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val channel = _selectedChannel.value
        val language = _activeLanguage.value
        if (text.isBlank()) return

        viewModelScope.launch {
            val result = repository.sendChannelMessage(channel, profile, language, text)
            result.onFailure { error ->
                _actionMessage.value = error.localizedMessage ?: "Failed to send message."
            }
        }
    }

    fun deleteOwnMessage(messageId: String) {
        val channel = _selectedChannel.value
        viewModelScope.launch {
            val result = repository.deleteChannelMessage(channel, messageId)
            result.onFailure { error ->
                _actionMessage.value = error.localizedMessage ?: "Failed to delete message."
            }
        }
    }

    private fun translatePendingMessages(messages: List<CommunityMessage>, targetLang: LanguageOption) {
        val existing = _translatedMessages.value
        val needsTranslation = messages.filter { msg ->
            msg.id.isNotBlank() &&
                !msg.sourceLanguageCode.equals(targetLang.code, ignoreCase = true) &&
                !existing.containsKey("${msg.id}_${targetLang.code}") &&
                !inFlightMessageKeys.contains("${msg.id}_${targetLang.code}")
        }
        if (needsTranslation.isEmpty()) return

        val keys = needsTranslation.map { "${it.id}_${targetLang.code}" }
        inFlightMessageKeys.addAll(keys)

        chatTranslationJob?.cancel()
        chatTranslationJob = viewModelScope.launch {
            _isTranslatingChat.value = true
            try {
                needsTranslation.chunked(12).forEach { batch ->
                    val result = aiService.translateMessagesBatch(batch, targetLang)
                    result.fold(
                        onSuccess = { map ->
                            val updated = _translatedMessages.value.toMutableMap()
                            map.forEach { (msgId, translatedText) ->
                                updated["${msgId}_${targetLang.code}"] = translatedText
                            }
                            _translatedMessages.value = updated
                        },
                        onFailure = { error ->
                            Log.e(TAG, "Failed translating chat batch", error)
                            _actionMessage.value = error.localizedMessage
                                ?: "Live translation error. Tap retry or check connection."
                        }
                    )
                }
            } finally {
                inFlightMessageKeys.removeAll(keys.toSet())
                _isTranslatingChat.value = false
            }
        }
    }

    // --- BUSINESS ACADEMY LOCALIZATION & PROGRESS ---

    fun loadAcademyModule(moduleId: String) {
        val module = AcademyCurriculum.findModule(moduleId)
        if (module == null) {
            _lessonState.value = LessonTranslationState.Error("Training module not found.")
            return
        }
        val targetLang = _activeLanguage.value
        val current = _lessonState.value
        if (current is LessonTranslationState.Ready &&
            current.localized.moduleId == moduleId &&
            current.localized.languageCode == targetLang.code
        ) {
            return
        }

        lessonTranslationJob?.cancel()
        lessonTranslationJob = viewModelScope.launch {
            _lessonState.value = LessonTranslationState.Loading
            val result = aiService.translateAcademyModule(module, targetLang)
            result.fold(
                onSuccess = { localized ->
                    _lessonState.value = LessonTranslationState.Ready(localized)
                },
                onFailure = { error ->
                    _lessonState.value = LessonTranslationState.Error(
                        error.localizedMessage ?: "Failed to translate training module."
                    )
                }
            )
        }
    }

    fun recordAudioListeningProgress(moduleId: String, percent: Int) {
        val module = AcademyCurriculum.findModule(moduleId) ?: return
        val allProgress = (trainingProgressState.value as? UiState.Success)?.data.orEmpty()
        val existing = allProgress.firstOrNull { it.moduleId == moduleId }
        val clamped = percent.coerceIn(0, 100)
        if (existing != null && clamped <= existing.audioProgressPercent && clamped < 100) return

        viewModelScope.launch {
            repository.saveTrainingProgress(
                moduleId = moduleId,
                completed = existing?.completed == true,
                audioProgressPercent = clamped,
                quizScorePercent = -1,
                xpRewardIfCompleted = module.xpReward,
                languageCode = _activeLanguage.value.code,
                existingProgress = existing,
                allExistingProgress = allProgress
            )
        }
    }

    fun recordQuizCompletion(moduleId: String, scorePercent: Int, audioPercent: Int) {
        val module = AcademyCurriculum.findModule(moduleId) ?: return
        val allProgress = (trainingProgressState.value as? UiState.Success)?.data.orEmpty()
        val existing = allProgress.firstOrNull { it.moduleId == moduleId }
        val passed = scorePercent >= 75

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveTrainingProgress(
                moduleId = moduleId,
                completed = passed,
                audioProgressPercent = audioPercent,
                quizScorePercent = scorePercent,
                xpRewardIfCompleted = module.xpReward,
                languageCode = _activeLanguage.value.code,
                existingProgress = existing,
                allExistingProgress = allProgress
            )
            _isSaving.value = false
            result.onFailure { error ->
                _actionMessage.value = error.localizedMessage ?: "Failed to save quiz progress."
            }
        }
    }

    // --- LIVE PHRASE INTERPRETER ---

    fun translateQuickPhrase(phrase: String, targetLang: LanguageOption) {
        viewModelScope.launch {
            _interpreterState.value = InterpreterUiState.Loading
            val result = aiService.translateQuickPhrase(phrase, targetLang)
            result.fold(
                onSuccess = { res ->
                    _interpreterState.value = InterpreterUiState.Success(res)
                },
                onFailure = { error ->
                    _interpreterState.value = InterpreterUiState.Error(
                        error.localizedMessage ?: "Phrase translation failed."
                    )
                }
            )
        }
    }

    fun resetInterpreter() {
        _interpreterState.value = InterpreterUiState.Idle
    }
}
