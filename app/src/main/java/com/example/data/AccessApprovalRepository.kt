package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "AccessApprovalRepo"
const val OWNER_ADMIN_EMAIL = "vasantharaidu@gmail.com"

enum class AccessStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun safeValueOf(raw: String?): AccessStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class AccessRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val note: String = "",
    val status: String = AccessStatus.PENDING.name,
    val reviewedBy: String = "",
    val adminNote: String = "",
    val requestedAtMs: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: AccessStatus
        get() = AccessStatus.safeValueOf(status)

    fun formattedDate(): String {
        val ms = when {
            requestedAtMs > 0L -> requestedAtMs
            createdAt != null -> createdAt.toDate().time
            else -> 0L
        }
        if (ms <= 0L) return "Just now"
        return runCatching {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(ms))
        }.getOrDefault("Recently")
    }
}

sealed interface AccessGateState {
    data object Loading : AccessGateState
    data object NeedsRequest : AccessGateState
    data class Pending(val request: AccessRequest) : AccessGateState
    data class Rejected(val request: AccessRequest) : AccessGateState
    data class Approved(val isAdmin: Boolean) : AccessGateState
    data class Error(val message: String) : AccessGateState
}

/**
 * Owner-approval gate (Pangu-style) backed by Firestore `/access_requests/{userId}`.
 * Only the verified owner admin (vasantharaidu@gmail.com) can list requests or approve/reject users.
 * Zero-trust Firestore rules also require APPROVED status before any user data read/write.
 */
class AccessApprovalRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        fun isAdminUser(user: FirebaseUser?): Boolean {
            if (user == null) return false
            val email = user.email?.trim().orEmpty()
            return user.isEmailVerified && email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)
        }
    }

    fun observeAccessGate(user: FirebaseUser): Flow<AccessGateState> {
        if (isAdminUser(user)) {
            return flowOf(AccessGateState.Approved(isAdmin = true))
        }
        val uid = user.uid
        if (uid.isBlank()) {
            return flowOf(AccessGateState.Error("Invalid signed-in account."))
        }
        return callbackFlow {
            trySend(AccessGateState.Loading)
            val docRef = db.collection("access_requests").document(uid)
            val reg = docRef.addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Error observing access gate for $uid", err)
                    trySend(AccessGateState.Error(err.localizedMessage ?: "Could not verify approval status."))
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(AccessGateState.NeedsRequest)
                    return@addSnapshotListener
                }
                val req = snap.toObject(
                    AccessRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (req == null) {
                    trySend(AccessGateState.NeedsRequest)
                    return@addSnapshotListener
                }
                when (req.statusEnum) {
                    AccessStatus.APPROVED -> trySend(AccessGateState.Approved(isAdmin = false))
                    AccessStatus.REJECTED -> trySend(AccessGateState.Rejected(req))
                    AccessStatus.PENDING -> trySend(AccessGateState.Pending(req))
                }
            }
            awaitClose { reg.remove() }
        }
    }

    suspend fun refreshAccessGateOnce(user: FirebaseUser): AccessGateState {
        if (isAdminUser(user)) return AccessGateState.Approved(isAdmin = true)
        return try {
            val snap = db.collection("access_requests").document(user.uid).get().await()
            if (!snap.exists()) return AccessGateState.NeedsRequest
            val req = snap.toObject(
                AccessRequest::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return AccessGateState.NeedsRequest
            when (req.statusEnum) {
                AccessStatus.APPROVED -> AccessGateState.Approved(isAdmin = false)
                AccessStatus.REJECTED -> AccessGateState.Rejected(req)
                AccessStatus.PENDING -> AccessGateState.Pending(req)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AccessGateState.Error(e.localizedMessage ?: "Could not check approval status.")
        }
    }

    suspend fun submitAccessRequest(user: FirebaseUser, note: String): Result<Unit> {
        val path = "access_requests/${user.uid}"
        return try {
            val uid = user.uid
            val email = user.email?.trim().orEmpty().take(160)
            if (uid.isBlank() || email.length < 3) {
                return Result.failure(IllegalStateException("A valid Google email is required to request access."))
            }
            val displayName = user.displayName?.trim().orEmpty().ifBlank {
                email.substringBefore("@")
            }.take(100)
            val photoUrl = user.photoUrl?.toString()?.trim()?.take(500)?.takeIf { it.startsWith("https://") }
            val cleanNote = note.trim().take(300)

            val docRef = db.collection("access_requests").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("email", email)
                    put("displayName", displayName)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    put("note", cleanNote)
                    put("status", AccessStatus.PENDING.name)
                    put("requestedAtMs", System.currentTimeMillis())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val currentStatus = AccessStatus.safeValueOf(existing.getString("status"))
                if (currentStatus == AccessStatus.APPROVED) {
                    return Result.success(Unit)
                }
                val updates = buildMap<String, Any> {
                    put("displayName", displayName)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    put("note", cleanNote)
                    put("status", AccessStatus.PENDING.name)
                    put("requestedAtMs", System.currentTimeMillis())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllRequests(): Flow<List<AccessRequest>> {
        val current = auth.currentUser
        if (!isAdminUser(current)) {
            return flowOf(emptyList())
        }
        return callbackFlow {
            val reg = db.collection("access_requests")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Error observing access_requests list", err)
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    val list = snap?.toObjects(
                        AccessRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).orEmpty().sortedWith(
                        compareBy<AccessRequest> {
                            when (it.statusEnum) {
                                AccessStatus.PENDING -> 0
                                AccessStatus.APPROVED -> 1
                                AccessStatus.REJECTED -> 2
                            }
                        }.thenByDescending { it.requestedAtMs }
                    )
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun reviewRequest(
        targetUserId: String,
        newStatus: AccessStatus,
        adminNote: String = ""
    ): Result<Unit> {
        val path = "access_requests/$targetUserId"
        return try {
            val admin = auth.currentUser
            if (!isAdminUser(admin)) {
                return Result.failure(IllegalStateException("Only owner admin can review access requests."))
            }
            val updates = mapOf<String, Any>(
                "status" to newStatus.name,
                "reviewedBy" to (admin?.email?.trim().orEmpty().ifBlank { OWNER_ADMIN_EMAIL }.take(160)),
                "adminNote" to adminNote.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("access_requests").document(targetUserId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRequest(targetUserId: String): Result<Unit> {
        val path = "access_requests/$targetUserId"
        return try {
            val admin = auth.currentUser
            if (!isAdminUser(admin) && admin?.uid != targetUserId) {
                return Result.failure(IllegalStateException("Not authorized to delete this request."))
            }
            db.collection("access_requests").document(targetUserId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
