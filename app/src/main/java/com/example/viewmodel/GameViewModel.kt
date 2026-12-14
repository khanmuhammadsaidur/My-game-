package com.example.viewmodel

import android.app.Application
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.HapticManager
import com.example.audio.SoundEngine
import com.example.auth.PlayerAccount
import com.example.auth.performGoogleSignOut
import com.example.auth.toPlayerAccount
import com.example.data.CloudSaveRepository
import com.example.data.CloudUserSave
import com.example.data.GameDatabase
import com.example.data.GameRepository
import com.example.data.GameUiState
import com.example.model.CameraMode
import com.example.model.CarPaintColor
import com.example.model.DailyRewardDay
import com.example.model.GraphicsQuality
import com.example.model.MilestoneSpec
import com.example.model.RimStyle
import com.example.model.SpinSegment
import com.example.model.SpoilerStyle
import com.example.model.SteeringMode
import com.example.model.TrackId
import com.example.model.UpgradeType
import com.example.shop.MockShopService
import com.example.shop.PurchaseOutcome
import com.example.shop.ShopService
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class AuthSessionMode {
    UNDECIDED,
    GUEST,
    SIGNED_IN
}

enum class CloudSyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE,
    ERROR
}

data class MergePromptState(
    val uid: String,
    val displayName: String?,
    val photoUrl: String?,
    val localSummary: CloudUserSave,
    val cloudSummary: CloudUserSave,
    val mergedPreview: CloudUserSave
)

data class AuthUiState(
    val sessionMode: AuthSessionMode = AuthSessionMode.UNDECIDED,
    val currentUser: PlayerAccount? = null,
    val isAuthBusy: Boolean = false,
    val authError: String? = null,
    val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.IDLE,
    val cloudSyncError: String? = null,
    val pendingMerge: MergePromptState? = null
)

class GameViewModel(
    application: Application
) : AndroidViewModel(application) {
    private val dao = GameDatabase.getInstance(application).gameDao()
    private val repository = GameRepository(dao)
    private val isFirebaseAvailable = FirebaseApp.getApps(application).isNotEmpty()
    private val cloudRepository: CloudSaveRepository? = if (isFirebaseAvailable) {
        CloudSaveRepository(application)
    } else {
        null
    }
    val shopService: ShopService = MockShopService(repository)
    val soundEngine = SoundEngine()
    val hapticManager = HapticManager(application)

    private val auth: FirebaseAuth? = if (isFirebaseAvailable) Firebase.auth else null
    private val cloudSyncMutex = Mutex()
    private var cloudObserverJob: Job? = null
    private var hasCompletedInitialCloudFetch = false
    private var lastSyncedSignature: Int? = null

    val uiState: StateFlow<GameUiState> = repository.gameStateFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GameUiState()
        )

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        if (user == null && _authState.value.sessionMode == AuthSessionMode.SIGNED_IN) {
            viewModelScope.launch {
                cloudObserverJob?.cancelAndJoin()
                cloudObserverJob = null
                hasCompletedInitialCloudFetch = false
                _authState.update {
                    it.copy(
                        sessionMode = AuthSessionMode.GUEST,
                        currentUser = null,
                        cloudSyncStatus = CloudSyncStatus.IDLE,
                        pendingMerge = null
                    )
                }
            }
        } else if (user != null) {
            _authState.update {
                it.copy(currentUser = user.toPlayerAccount())
            }
        }
    }

    init {
        auth?.addAuthStateListener(authListener)
        viewModelScope.launch {
            repository.ensureInitialized()
            val existingUser = auth?.currentUser
            if (existingUser != null) {
                syncOnSignIn(existingUser, offerMergePrompt = false)
            }
        }
        viewModelScope.launch {
            uiState.collect { state ->
                if (state.isLoaded) {
                    soundEngine.updateSettings(
                        sound = state.soundEnabled,
                        engine = state.engineAudioEnabled
                    )
                }
            }
        }
    }

    fun setAuthBusy(busy: Boolean) {
        _authState.update {
            it.copy(
                isAuthBusy = busy,
                authError = if (busy) null else it.authError
            )
        }
    }

    fun setAuthError(message: String?) {
        _authState.update {
            it.copy(
                isAuthBusy = false,
                authError = message
            )
        }
    }

    fun playAsGuest() {
        soundEngine.playClick()
        _authState.update {
            it.copy(
                sessionMode = AuthSessionMode.GUEST,
                currentUser = null,
                isAuthBusy = false,
                authError = null,
                cloudSyncStatus = CloudSyncStatus.IDLE,
                cloudSyncError = null,
                pendingMerge = null
            )
        }
    }

    fun onGoogleSignInSuccess(firebaseUser: FirebaseUser) {
        val wasGuest = _authState.value.sessionMode == AuthSessionMode.GUEST
        viewModelScope.launch {
            syncOnSignIn(firebaseUser, offerMergePrompt = wasGuest)
        }
    }

    fun retryCloudSync() {
        val user = auth?.currentUser ?: return
        viewModelScope.launch {
            syncOnSignIn(user, offerMergePrompt = !hasCompletedInitialCloudFetch)
        }
    }

    private suspend fun syncOnSignIn(
        firebaseUser: FirebaseUser,
        offerMergePrompt: Boolean
    ) {
        val repo = cloudRepository ?: run {
            _authState.update {
                it.copy(
                    isAuthBusy = false,
                    authError = "Firebase is not configured in this build. You can Play as Guest."
                )
            }
            return
        }
        val account = firebaseUser.toPlayerAccount()
        val uid = account.uid
        _authState.update {
            it.copy(
                sessionMode = AuthSessionMode.SIGNED_IN,
                currentUser = account,
                isAuthBusy = true,
                authError = null,
                cloudSyncStatus = CloudSyncStatus.SYNCING,
                cloudSyncError = null
            )
        }

        cloudObserverJob?.cancelAndJoin()
        cloudObserverJob = null
        hasCompletedInitialCloudFetch = false

        val fetchResult = repo.fetchUserSave(uid)
        fetchResult.fold(
            onSuccess = { cloudSave ->
                val hasLocal = repository.hasMeaningfulLocalProgress()
                if (cloudSave == null) {
                    val localSnap = repository.exportLocalSnapshot(
                        uid = uid,
                        displayName = account.displayName,
                        photoUrl = account.photoUrl
                    )
                    val createRes = repo.createUserSave(uid, localSnap)
                    createRes.fold(
                        onSuccess = {
                            lastSyncedSignature = localSnap.copy(displayName = null, photoUrl = null).hashCode()
                            hasCompletedInitialCloudFetch = true
                            startCloudObserver(uid)
                            _authState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    cloudSyncStatus = CloudSyncStatus.SYNCED,
                                    cloudSyncError = null
                                )
                            }
                            if (offerMergePrompt && hasLocal) {
                                _toastEvents.tryEmit("Guest progress synced to ${account.displayName}!")
                            } else {
                                _toastEvents.tryEmit("Signed in as ${account.displayName}")
                            }
                        },
                        onFailure = { error ->
                            val msg = repo.friendlyErrorMessage(error)
                            _authState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    cloudSyncStatus = if (repo.isOfflineError(error)) {
                                        CloudSyncStatus.OFFLINE
                                    } else {
                                        CloudSyncStatus.ERROR
                                    },
                                    cloudSyncError = msg
                                )
                            }
                            _toastEvents.tryEmit(msg)
                        }
                    )
                } else if (offerMergePrompt && hasLocal) {
                    val localSnap = repository.exportLocalSnapshot(
                        uid = uid,
                        displayName = account.displayName,
                        photoUrl = account.photoUrl
                    )
                    val merged = repository.mergeLocalAndCloud(
                        local = localSnap,
                        cloud = cloudSave,
                        uid = uid,
                        displayName = account.displayName,
                        photoUrl = account.photoUrl
                    )
                    _authState.update {
                        it.copy(
                            isAuthBusy = false,
                            cloudSyncStatus = CloudSyncStatus.SYNCING,
                            pendingMerge = MergePromptState(
                                uid = uid,
                                displayName = account.displayName,
                                photoUrl = account.photoUrl,
                                localSummary = localSnap,
                                cloudSummary = cloudSave,
                                mergedPreview = merged
                            )
                        )
                    }
                } else {
                    repository.applyCloudSnapshot(cloudSave)
                    lastSyncedSignature = cloudSave.copy(displayName = null, photoUrl = null).hashCode()
                    hasCompletedInitialCloudFetch = true
                    startCloudObserver(uid)
                    _authState.update {
                        it.copy(
                            isAuthBusy = false,
                            cloudSyncStatus = CloudSyncStatus.SYNCED,
                            cloudSyncError = null
                        )
                    }
                    // Keep profile displayName / photoUrl up to date in cloud if changed
                    if (cloudSave.displayName != account.displayName || cloudSave.photoUrl != account.photoUrl) {
                        scheduleCloudSync()
                    }
                }
            },
            onFailure = { error ->
                val msg = repo.friendlyErrorMessage(error)
                _authState.update {
                    it.copy(
                        isAuthBusy = false,
                        cloudSyncStatus = if (repo.isOfflineError(error)) {
                            CloudSyncStatus.OFFLINE
                        } else {
                            CloudSyncStatus.ERROR
                        },
                        cloudSyncError = msg
                    )
                }
                _toastEvents.tryEmit(msg)
            }
        )
    }

    fun resolveMergeChoice(mergeLocalAndCloud: Boolean) {
        val pending = _authState.value.pendingMerge ?: return
        val repo = cloudRepository ?: return
        viewModelScope.launch {
            _authState.update {
                it.copy(
                    pendingMerge = null,
                    cloudSyncStatus = CloudSyncStatus.SYNCING,
                    cloudSyncError = null
                )
            }
            val chosen = if (mergeLocalAndCloud) pending.mergedPreview else pending.cloudSummary
            repository.applyCloudSnapshot(chosen)

            if (mergeLocalAndCloud) {
                val res = repo.updateUserSave(pending.uid, chosen)
                res.fold(
                    onSuccess = {
                        lastSyncedSignature = chosen.copy(displayName = null, photoUrl = null).hashCode()
                        hasCompletedInitialCloudFetch = true
                        startCloudObserver(pending.uid)
                        _authState.update {
                            it.copy(cloudSyncStatus = CloudSyncStatus.SYNCED, cloudSyncError = null)
                        }
                        soundEngine.playReward()
                        _toastEvents.tryEmit("Guest & cloud progress merged!")
                    },
                    onFailure = { error ->
                        val msg = repo.friendlyErrorMessage(error)
                        hasCompletedInitialCloudFetch = true
                        _authState.update {
                            it.copy(
                                cloudSyncStatus = if (repo.isOfflineError(error)) {
                                    CloudSyncStatus.OFFLINE
                                } else {
                                    CloudSyncStatus.ERROR
                                },
                                cloudSyncError = msg
                            )
                        }
                        _toastEvents.tryEmit(msg)
                    }
                )
            } else {
                lastSyncedSignature = chosen.copy(displayName = null, photoUrl = null).hashCode()
                hasCompletedInitialCloudFetch = true
                startCloudObserver(pending.uid)
                _authState.update {
                    it.copy(cloudSyncStatus = CloudSyncStatus.SYNCED, cloudSyncError = null)
                }
                soundEngine.playClick()
                _toastEvents.tryEmit("Loaded cloud save!")
            }
        }
    }

    private fun startCloudObserver(uid: String) {
        val repo = cloudRepository ?: return
        cloudObserverJob?.cancel()
        cloudObserverJob = viewModelScope.launch {
            repo.observeUserSave(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    if (auth?.currentUser?.uid == uid) {
                        val msg = repo.friendlyErrorMessage(rootError)
                        _authState.update {
                            it.copy(
                                cloudSyncStatus = if (repo.isOfflineError(rootError)) {
                                    CloudSyncStatus.OFFLINE
                                } else {
                                    CloudSyncStatus.ERROR
                                },
                                cloudSyncError = msg
                            )
                        }
                    }
                }
                .collect { remoteSave ->
                    if (remoteSave != null && auth?.currentUser?.uid == uid && _authState.value.pendingMerge == null) {
                        val sig = remoteSave.copy(displayName = null, photoUrl = null).hashCode()
                        if (sig != lastSyncedSignature) {
                            lastSyncedSignature = sig
                            repository.applyCloudSnapshot(remoteSave)
                        }
                        _authState.update {
                            it.copy(cloudSyncStatus = CloudSyncStatus.SYNCED, cloudSyncError = null)
                        }
                    }
                }
        }
    }

    private fun scheduleCloudSync() {
        val repo = cloudRepository ?: return
        val currentAuth = _authState.value
        val account = currentAuth.currentUser ?: return
        if (currentAuth.sessionMode != AuthSessionMode.SIGNED_IN ||
            !hasCompletedInitialCloudFetch ||
            currentAuth.pendingMerge != null
        ) {
            return
        }
        val uid = account.uid
        if (auth?.currentUser?.uid != uid) return

        viewModelScope.launch {
            cloudSyncMutex.withLock {
                if (auth.currentUser?.uid != uid || !hasCompletedInitialCloudFetch) return@withLock
                val snapshot = repository.exportLocalSnapshot(
                    uid = uid,
                    displayName = account.displayName,
                    photoUrl = account.photoUrl
                )
                lastSyncedSignature = snapshot.copy(displayName = null, photoUrl = null).hashCode()
                _authState.update { it.copy(cloudSyncStatus = CloudSyncStatus.SYNCING) }
                val res = repo.updateUserSave(uid, snapshot)
                res.fold(
                    onSuccess = {
                        _authState.update {
                            it.copy(cloudSyncStatus = CloudSyncStatus.SYNCED, cloudSyncError = null)
                        }
                    },
                    onFailure = { error ->
                        val msg = repo.friendlyErrorMessage(error)
                        _authState.update {
                            it.copy(
                                cloudSyncStatus = if (repo.isOfflineError(error)) {
                                    CloudSyncStatus.OFFLINE
                                } else {
                                    CloudSyncStatus.ERROR
                                },
                                cloudSyncError = msg
                            )
                        }
                    }
                )
            }
        }
    }

    fun signOut(credentialManager: CredentialManager) {
        soundEngine.playClick()
        viewModelScope.launch {
            withContext(NonCancellable) {
                hasCompletedInitialCloudFetch = false
                lastSyncedSignature = null
                cloudObserverJob?.cancelAndJoin()
                cloudObserverJob = null

                performGoogleSignOut(credentialManager = credentialManager)
                repository.resetGameplayDataKeepSettings()

                _authState.update {
                    AuthUiState(
                        sessionMode = AuthSessionMode.GUEST,
                        currentUser = null,
                        isAuthBusy = false,
                        authError = null,
                        cloudSyncStatus = CloudSyncStatus.IDLE,
                        cloudSyncError = null,
                        pendingMerge = null
                    )
                }
                _toastEvents.tryEmit("Signed out. Your cloud progress remains safely saved.")
            }
        }
    }

    fun selectOrBuyCar(carId: String) {
        viewModelScope.launch {
            val state = uiState.value
            val isUnlocked = state.carProgress(carId).isUnlocked
            if (isUnlocked) {
                if (repository.selectCar(carId)) {
                    soundEngine.playClick()
                    scheduleCloudSync()
                }
            } else {
                if (repository.buyCar(carId)) {
                    soundEngine.playReward()
                    _toastEvents.tryEmit("New vehicle unlocked and selected!")
                    scheduleCloudSync()
                } else {
                    soundEngine.playClick()
                    _toastEvents.tryEmit("Not enough Gems to unlock this vehicle")
                }
            }
        }
    }

    fun customizeCar(
        carId: String,
        paint: CarPaintColor? = null,
        rim: RimStyle? = null,
        spoiler: SpoilerStyle? = null
    ) {
        viewModelScope.launch {
            repository.updateCarCustomization(carId, paint, rim, spoiler)
            soundEngine.playClick()
            scheduleCloudSync()
        }
    }

    fun buyUpgrade(carId: String, type: UpgradeType) {
        viewModelScope.launch {
            if (repository.buyUpgrade(carId, type)) {
                soundEngine.playCoin()
                _toastEvents.tryEmit("${type.displayName} upgraded!")
                scheduleCloudSync()
            } else {
                soundEngine.playClick()
                _toastEvents.tryEmit("Insufficient funds for upgrade")
            }
        }
    }

    fun selectOrUnlockTrack(trackId: TrackId) {
        viewModelScope.launch {
            val alreadyUnlocked = trackId in uiState.value.unlockedTracks
            if (repository.selectOrUnlockTrack(trackId)) {
                if (alreadyUnlocked) {
                    soundEngine.playClick()
                } else {
                    soundEngine.playReward()
                    _toastEvents.tryEmit("Circuit unlocked!")
                }
                scheduleCloudSync()
            } else {
                soundEngine.playClick()
                _toastEvents.tryEmit("Not enough Gems to unlock circuit")
            }
        }
    }

    fun buyGemPack(productId: String, onOutcome: (PurchaseOutcome) -> Unit = {}) {
        viewModelScope.launch {
            val outcome = shopService.purchaseGemPack(productId)
            when (outcome) {
                is PurchaseOutcome.Success -> {
                    soundEngine.playGem()
                    scheduleCloudSync()
                    onOutcome(outcome)
                }
                is PurchaseOutcome.Failure -> {
                    soundEngine.playClick()
                    _toastEvents.tryEmit(outcome.reason)
                    onOutcome(outcome)
                }
            }
        }
    }

    fun spendGemsForRevive(gemCost: Int, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.spendGemsForRevive(gemCost)
            if (ok) {
                soundEngine.playReward()
                _toastEvents.tryEmit("Revived! -$gemCost Gems")
                scheduleCloudSync()
            } else {
                soundEngine.playClick()
                _toastEvents.tryEmit("Not enough Gems to revive")
            }
            onResult(ok)
        }
    }

    fun exchangeGemsForCoins(gemCost: Int, coinGrant: Int) {
        viewModelScope.launch {
            if (repository.exchangeGemsForCoins(gemCost, coinGrant)) {
                soundEngine.playCoin()
                _toastEvents.tryEmit("+$coinGrant Coins added!")
                scheduleCloudSync()
            } else {
                _toastEvents.tryEmit("Not enough Gems")
            }
        }
    }

    fun claimDailyReward(onClaimed: (DailyRewardDay) -> Unit) {
        viewModelScope.launch {
            val reward = repository.claimDailyReward()
            if (reward != null) {
                soundEngine.playReward()
                scheduleCloudSync()
                onClaimed(reward)
            } else {
                _toastEvents.tryEmit("Today's reward already claimed!")
            }
        }
    }

    fun spinWheel(useCoinsIfNotFree: Boolean, onResult: (Int, SpinSegment) -> Unit) {
        viewModelScope.launch {
            val result = repository.performSpinWheel(useCoinsIfNotFree)
            if (result != null) {
                scheduleCloudSync()
                onResult(result.first, result.second)
            } else {
                _toastEvents.tryEmit("Need 150 Coins for another spin")
            }
        }
    }

    fun claimMilestone(spec: MilestoneSpec) {
        viewModelScope.launch {
            val claimed = repository.claimMilestone(spec.id)
            if (claimed != null) {
                soundEngine.playGem()
                scheduleCloudSync()
                _toastEvents.tryEmit("Milestone claimed! +${claimed.gemReward} Gems")
            }
        }
    }

    fun recordRaceResult(
        score: Int,
        distanceMeters: Int,
        coinsEarned: Int,
        gemsEarned: Int,
        nearMisses: Int,
        incrementRaceCount: Boolean = true
    ) {
        viewModelScope.launch {
            repository.recordRaceResult(
                score = score,
                distanceMeters = distanceMeters,
                coinsEarned = coinsEarned,
                gemsEarned = gemsEarned,
                nearMisses = nearMisses,
                incrementRaceCount = incrementRaceCount
            )
            scheduleCloudSync()
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings(soundEnabled = enabled) }
    }

    fun setEngineAudioEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings(engineAudioEnabled = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings(hapticsEnabled = enabled) }
    }

    fun setRainEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings(rainEnabled = enabled) }
    }

    fun setSteeringMode(mode: SteeringMode) {
        viewModelScope.launch {
            repository.updateSettings(steeringMode = mode)
            soundEngine.playClick()
        }
    }

    fun setSteeringSensitivity(sensitivity: Float) {
        viewModelScope.launch {
            repository.updateSettings(steeringSensitivity = sensitivity)
        }
    }

    fun setAutoGasEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(autoGasEnabled = enabled)
        }
    }

    fun setLandscapeRaceDefault(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(landscapeRaceDefault = enabled)
        }
    }

    fun grantTiltPermissionAndCalibrate(offset: Float) {
        viewModelScope.launch {
            repository.updateSettings(
                steeringMode = SteeringMode.TILT,
                tiltPermissionGranted = true,
                tiltCalibrationOffset = offset
            )
            soundEngine.playClick()
            _toastEvents.tryEmit("Tilt steering enabled & calibrated")
        }
    }

    fun calibrateTilt(offset: Float) {
        viewModelScope.launch {
            repository.updateSettings(tiltCalibrationOffset = offset)
            soundEngine.playClick()
            _toastEvents.tryEmit("Tilt center calibrated")
        }
    }

    fun setCameraMode(mode: CameraMode) {
        viewModelScope.launch {
            repository.updateSettings(cameraMode = mode)
            soundEngine.playClick()
        }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch {
            repository.updateSettings(graphicsQuality = quality)
            soundEngine.playClick()
        }
    }

    fun resetProgress() {
        viewModelScope.launch {
            repository.resetAllProgress()
            soundEngine.playClick()
            scheduleCloudSync()
            _toastEvents.tryEmit(
                if (_authState.value.sessionMode == AuthSessionMode.SIGNED_IN) {
                    "Progress reset and synced to cloud"
                } else {
                    "All local progress reset"
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        auth?.removeAuthStateListener(authListener)
        soundEngine.stopEngine()
    }
}
