package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.CarPaintColor
import com.example.model.CarProgress
import com.example.model.CarSpec
import com.example.model.GameCatalog
import com.example.model.PurchaseRecord
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.model.TrackId
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = FirebaseAuth.getInstance().currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

data class CloudCarState(
    val carId: String,
    val unlocked: Boolean,
    val engineLevel: Int,
    val nitroLevel: Int,
    val handlingLevel: Int,
    val tiresLevel: Int,
    val paintId: String,
    val rimId: String,
    val spoilerId: String
)

data class CloudUserSave(
    val userId: String = "",
    val displayName: String? = null,
    val photoUrl: String? = null,
    val coins: Int = 500,
    val gems: Int = 30,
    val selectedCarId: String = "pulse",
    val selectedTrackId: String = TrackId.COASTAL_HIGHWAY.name,
    val bestScore: Int = 0,
    val totalDistanceMeters: Int = 0,
    val totalNearMisses: Int = 0,
    val totalCoinsCollected: Int = 0,
    val racesCompleted: Int = 0,
    val dailyStreakDay: Int = 0,
    val lastDailyClaimEpochDay: Long = -1L,
    val lastFreeSpinEpochDay: Long = -1L,
    val cars: Map<String, CloudCarState> = emptyMap(),
    val unlockedTracks: List<String> = listOf(TrackId.COASTAL_HIGHWAY.name),
    val claimedMilestones: List<String> = emptyList(),
    val purchaseHistory: List<PurchaseRecord> = emptyList()
) {
    val unlockedCarsCount: Int
        get() = cars.values.count { it.unlocked }.coerceAtLeast(1)
}

class CloudSaveRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun fetchUserSave(uid: String): Result<CloudUserSave?> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            require(activeUid == uid && uid.isNotBlank()) { "Authenticated UID mismatch" }
            val snapshot = db.collection("users").document(uid).get().await()
            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                Result.success(snapshotToCloudSave(snapshot, uid))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    fun observeUserSave(uid: String): Flow<CloudUserSave?> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid && uid.isNotBlank()) { "Authenticated UID mismatch" }
        val docPath = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists() || snapshot.metadata.hasPendingWrites()) {
                        null
                    } else {
                        snapshotToCloudSave(snapshot, uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    suspend fun createUserSave(uid: String, save: CloudUserSave): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            require(activeUid == uid && uid.isNotBlank()) { "Authenticated UID mismatch" }
            val payload = buildCreatePayload(uid, save)
            db.collection("users").document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserSave(uid: String, save: CloudUserSave): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            require(activeUid == uid && uid.isNotBlank()) { "Authenticated UID mismatch" }
            val docRef = db.collection("users").document(uid)
            val updateMap = buildUpdatePayload(save)
            try {
                docRef.update(updateMap).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    docRef.set(buildCreatePayload(uid, save)).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun friendlyErrorMessage(error: Throwable): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when (firestoreError?.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "You appear to be offline. Cloud sync will resume once connected."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied while syncing your cloud save. Please sign in again."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Cloud sync timed out. Please check your connection and try again."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                "Cloud sync quota reached for today. Progress remains saved locally."
            else -> {
                if (error is FirebaseNetworkException ||
                    error.message?.contains("offline", ignoreCase = true) == true
                ) {
                    "You appear to be offline. Check your connection and try again."
                } else {
                    error.localizedMessage ?: "Failed to sync cloud progress."
                }
            }
        }
    }

    fun isOfflineError(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            error is FirebaseNetworkException ||
            error.message?.contains("offline", ignoreCase = true) == true
    }

    private fun buildCreatePayload(uid: String, save: CloudUserSave): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "userId" to uid,
            "displayName" to save.displayName?.takeIf { it.isNotBlank() }?.take(100),
            "photoUrl" to save.photoUrl?.takeIf { it.isNotBlank() }?.take(1000),
            "createdAt" to FieldValue.serverTimestamp()
        )
        map.putAll(buildMutableFieldsMap(save))
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun buildUpdatePayload(save: CloudUserSave): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "displayName" to save.displayName?.takeIf { it.isNotBlank() }?.take(100),
            "photoUrl" to save.photoUrl?.takeIf { it.isNotBlank() }?.take(1000)
        )
        map.putAll(buildMutableFieldsMap(save))
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun buildMutableFieldsMap(save: CloudUserSave): Map<String, Any> {
        val clampedCars = save.cars.entries.take(20).associate { (carId, state) ->
            carId to mapOf(
                "unlocked" to state.unlocked,
                "engineLevel" to state.engineLevel.coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL),
                "nitroLevel" to state.nitroLevel.coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL),
                "handlingLevel" to state.handlingLevel.coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL),
                "tiresLevel" to state.tiresLevel.coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL),
                "paintId" to state.paintId.take(40),
                "rimId" to state.rimId.take(40),
                "spoilerId" to state.spoilerId.take(40)
            )
        }
        val clampedTracks = save.unlockedTracks
            .distinct()
            .ifEmpty { listOf(TrackId.COASTAL_HIGHWAY.name) }
            .take(10)
        val clampedMilestones = save.claimedMilestones.distinct().take(30)
        val clampedPurchases = save.purchaseHistory
            .sortedByDescending { it.purchasedAtMillis }
            .take(100)
            .map { rec ->
                mapOf(
                    "productId" to rec.productId.take(64),
                    "gemsAdded" to rec.gemsAdded.coerceIn(0, 100_000_000),
                    "priceDisplay" to rec.priceDisplay.take(32),
                    "purchasedAtMillis" to rec.purchasedAtMillis.coerceAtLeast(0L)
                )
            }

        return mapOf(
            "coins" to save.coins.coerceIn(0, 100_000_000),
            "gems" to save.gems.coerceIn(0, 100_000_000),
            "selectedCarId" to save.selectedCarId.ifBlank { "pulse" }.take(64),
            "selectedTrackId" to save.selectedTrackId.ifBlank { TrackId.COASTAL_HIGHWAY.name }.take(64),
            "bestScore" to save.bestScore.coerceIn(0, 100_000_000),
            "totalDistanceMeters" to save.totalDistanceMeters.coerceIn(0, 1_000_000_000),
            "totalNearMisses" to save.totalNearMisses.coerceIn(0, 100_000_000),
            "totalCoinsCollected" to save.totalCoinsCollected.coerceIn(0, 1_000_000_000),
            "racesCompleted" to save.racesCompleted.coerceIn(0, 10_000_000),
            "dailyStreakDay" to save.dailyStreakDay.coerceIn(0, 30),
            "lastDailyClaimEpochDay" to save.lastDailyClaimEpochDay.coerceAtLeast(-1L),
            "lastFreeSpinEpochDay" to save.lastFreeSpinEpochDay.coerceAtLeast(-1L),
            "cars" to clampedCars,
            "unlockedTracks" to clampedTracks,
            "claimedMilestones" to clampedMilestones,
            "purchaseHistory" to clampedPurchases,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun snapshotToCloudSave(snapshot: DocumentSnapshot, fallbackUid: String): CloudUserSave {
        val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: emptyMap()

        val rawCars = data["cars"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
        val parsedCars = GameCatalog.cars.associate { spec ->
            val rawEntry = rawCars[spec.id] as? Map<*, *>
            val unlocked = (rawEntry?.get("unlocked") as? Boolean) ?: (spec.gemPrice == 0)
            val engineLevel = ((rawEntry?.get("engineLevel") as? Number)?.toInt() ?: 0)
                .coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL)
            val nitroLevel = ((rawEntry?.get("nitroLevel") as? Number)?.toInt() ?: 0)
                .coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL)
            val handlingLevel = ((rawEntry?.get("handlingLevel") as? Number)?.toInt() ?: 0)
                .coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL)
            val tiresLevel = ((rawEntry?.get("tiresLevel") as? Number)?.toInt() ?: 0)
                .coerceIn(0, CarSpec.MAX_UPGRADE_LEVEL)
            val paintId = (rawEntry?.get("paintId") as? String)
                ?.takeIf { id -> CarPaintColor.entries.any { it.id == id } }
                ?: spec.defaultPaint.id
            val rimId = (rawEntry?.get("rimId") as? String)
                ?.takeIf { id -> RimStyle.entries.any { it.id == id } }
                ?: RimStyle.SILVER_5.id
            val defaultSpoiler = if (spec.tier >= 4) SpoilerStyle.CARBON_GT.id else SpoilerStyle.STOCK.id
            val spoilerId = (rawEntry?.get("spoilerId") as? String)
                ?.takeIf { id -> SpoilerStyle.entries.any { it.id == id } }
                ?: defaultSpoiler

            spec.id to CloudCarState(
                carId = spec.id,
                unlocked = unlocked || (spec.gemPrice == 0),
                engineLevel = engineLevel,
                nitroLevel = nitroLevel,
                handlingLevel = handlingLevel,
                tiresLevel = tiresLevel,
                paintId = paintId,
                rimId = rimId,
                spoilerId = spoilerId
            )
        }

        val rawTracks = (data["unlockedTracks"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { name -> TrackId.entries.any { it.name == name } }
            ?.distinct()
            ?.ifEmpty { listOf(TrackId.COASTAL_HIGHWAY.name) }
            ?: listOf(TrackId.COASTAL_HIGHWAY.name)

        val rawMilestones = (data["claimedMilestones"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.distinct()
            ?: emptyList()

        val rawPurchases = (data["purchaseHistory"] as? List<*>)
            ?.mapIndexedNotNull { idx, item ->
                val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
                val productId = map["productId"] as? String ?: return@mapIndexedNotNull null
                val gemsAdded = (map["gemsAdded"] as? Number)?.toInt() ?: 0
                val priceDisplay = map["priceDisplay"] as? String ?: "$0.00"
                val purchasedAtMillis = (map["purchasedAtMillis"] as? Number)?.toLong() ?: 0L
                PurchaseRecord(
                    id = idx.toLong() + 1L,
                    productId = productId,
                    gemsAdded = gemsAdded,
                    priceDisplay = priceDisplay,
                    purchasedAtMillis = purchasedAtMillis
                )
            }
            ?.sortedByDescending { it.purchasedAtMillis }
            ?: emptyList()

        val selectedCarId = (data["selectedCarId"] as? String)
            ?.takeIf { id -> parsedCars[id]?.unlocked == true }
            ?: "pulse"

        val selectedTrackId = (data["selectedTrackId"] as? String)
            ?.takeIf { id -> id in rawTracks }
            ?: TrackId.COASTAL_HIGHWAY.name

        return CloudUserSave(
            userId = (data["userId"] as? String) ?: fallbackUid,
            displayName = data["displayName"] as? String,
            photoUrl = data["photoUrl"] as? String,
            coins = ((data["coins"] as? Number)?.toInt() ?: 500).coerceAtLeast(0),
            gems = ((data["gems"] as? Number)?.toInt() ?: 30).coerceAtLeast(0),
            selectedCarId = selectedCarId,
            selectedTrackId = selectedTrackId,
            bestScore = ((data["bestScore"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            totalDistanceMeters = ((data["totalDistanceMeters"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            totalNearMisses = ((data["totalNearMisses"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            totalCoinsCollected = ((data["totalCoinsCollected"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            racesCompleted = ((data["racesCompleted"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            dailyStreakDay = ((data["dailyStreakDay"] as? Number)?.toInt() ?: 0).coerceIn(0, 30),
            lastDailyClaimEpochDay = ((data["lastDailyClaimEpochDay"] as? Number)?.toLong() ?: -1L).coerceAtLeast(-1L),
            lastFreeSpinEpochDay = ((data["lastFreeSpinEpochDay"] as? Number)?.toLong() ?: -1L).coerceAtLeast(-1L),
            cars = parsedCars,
            unlockedTracks = rawTracks,
            claimedMilestones = rawMilestones,
            purchaseHistory = rawPurchases
        )
    }
}
