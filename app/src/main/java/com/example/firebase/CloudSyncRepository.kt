package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.CarConfigEntity
import com.example.data.LevelRecordEntity
import com.example.data.PlayerProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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

data class CloudSaveSnapshot(
    val profile: PlayerProfileEntity?,
    val cars: List<CarConfigEntity>,
    val records: List<LevelRecordEntity>
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google hesabı ile giriş yapılmadan bulut işlemi yapılamaz.")

    fun observeProfile(expectedUid: String): Flow<PlayerCloudProfile?> = flow {
        val uid = requireUserId()
        check(uid == expectedUid) { "Kullanıcı oturumu değişti." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        PlayerCloudProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pullCloudSnapshot(): Result<CloudSaveSnapshot> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path
            val profileSnap = userRef.get().await()
            val profile = if (profileSnap.exists()) {
                profileSnap.toObject(
                    PlayerCloudProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toEntity()
            } else {
                null
            }

            currentPath = "users/$uid/cars"
            val carsSnap = userRef.collection("cars").get().await()
            val cars = carsSnap.toObjects(
                CarCloudConfig::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).filter { it.carId.isNotBlank() }.map { it.toEntity() }

            currentPath = "users/$uid/records"
            val recordsSnap = userRef.collection("records").get().await()
            val records = recordsSnap.toObjects(
                LevelCloudRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toEntity() }

            Result.success(CloudSaveSnapshot(profile = profile, cars = cars, records = records))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    suspend fun upsertProfile(displayName: String, entity: PlayerProfileEntity): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val model = PlayerCloudProfile.fromEntity(uid, displayName, entity)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(model.toUpdateMap()).await()
            } else {
                docRef.set(model.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCarConfig(entity: CarConfigEntity): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cars/${entity.carId}"
        return try {
            val uid = requireUserId()
            require(entity.carId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Geçersiz araç ID: ${entity.carId}"
            }
            val docRef = db.collection("users").document(uid).collection("cars").document(entity.carId)
            path = docRef.path
            val model = CarCloudConfig.fromEntity(uid, entity)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(model.toUpdateMap()).await()
            } else {
                docRef.set(model.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertLevelRecord(entity: LevelRecordEntity): Result<Unit> {
        val docId = entity.levelId.toString()
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/records/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("records").document(docId)
            path = docRef.path
            val model = LevelCloudRecord.fromEntity(uid, entity)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(model.toUpdateMap()).await()
            } else {
                docRef.set(model.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
