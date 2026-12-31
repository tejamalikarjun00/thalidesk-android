package com.example.data.repository

import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.RestaurantInviteDoc
import com.example.data.firebase.RestaurantMemberDoc
import com.example.data.firebase.UserWorkspaceProfileDoc
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

private const val TEAM_TAG = "RestaurantTeamRepo"
private const val INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // Excludes confusing 0/O/1/I

data class WorkspaceSession(
    val restaurantId: String,
    val role: UserRole,
    val restaurantName: String,
    val inviteCodeUsed: String = "",
) {
    val isOwnerWorkspace: Boolean get() = role == UserRole.OWNER
}

class RestaurantTeamRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    private val random = SecureRandom()

    private fun invitesCol() = db.collection("restaurantInvites")
    private fun profilesCol() = db.collection("userProfiles")
    private fun membersCol(ownerUid: String) = db.collection("users").document(ownerUid).collection("members")

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google first.")

    fun observeMyWorkspaceProfile(
        uid: String,
        onError: (String) -> Unit,
    ): Flow<UserWorkspaceProfileDoc?> =
        profilesCol().document(uid)
            .snapshots()
            .map { snap -> snap.toObject(UserWorkspaceProfileDoc::class.java, estimate) }
            .catch { e ->
                if (e is CancellationException) throw e
                onError(handleFirestoreError(e, OperationType.GET, "userProfiles/$uid"))
            }

    fun observeRestaurantInvites(
        ownerUid: String,
        onError: (String) -> Unit,
    ): Flow<List<RestaurantInviteDoc>> =
        invitesCol()
            .whereEqualTo("restaurantId", ownerUid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(RestaurantInviteDoc::class.java, estimate) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                onError(handleFirestoreError(e, OperationType.LIST, "restaurantInvites"))
            }

    fun observeRestaurantMembers(
        ownerUid: String,
        onError: (String) -> Unit,
    ): Flow<List<RestaurantMemberDoc>> =
        membersCol(ownerUid)
            .orderBy("joinedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(RestaurantMemberDoc::class.java, estimate) }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                onError(handleFirestoreError(e, OperationType.LIST, "users/$ownerUid/members"))
            }

    suspend fun generateInvite(
        role: UserRole,
        restaurantName: String,
    ): Result<String> {
        if (role == UserRole.OWNER) {
            return Result.failure(IllegalArgumentException("Owner access cannot be shared via invite code."))
        }
        val ownerUid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in."))
        val safeName = restaurantName.trim().ifBlank { "ThaliDesk Restaurant" }.take(160)
        return try {
            val code = buildRandomCode(8)
            val data = mapOf(
                "restaurantId" to ownerUid,
                "restaurantName" to safeName,
                "role" to role.name,
                "createdBy" to ownerUid,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            invitesCol().document(code).set(data).await()
            Log.d(TEAM_TAG, "Created invite code for role=${role.name}")
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.CREATE, "restaurantInvites"), e))
        }
    }

    suspend fun setInviteActive(code: String, active: Boolean): Result<Unit> {
        val cleanCode = normalizeCode(code)
        return try {
            invitesCol().document(cleanCode).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, "restaurantInvites/$cleanCode"), e))
        }
    }

    suspend fun deleteInvite(code: String): Result<Unit> {
        val cleanCode = normalizeCode(code)
        return try {
            invitesCol().document(cleanCode).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.DELETE, "restaurantInvites/$cleanCode"), e))
        }
    }

    suspend fun setMemberActive(ownerUid: String, memberUid: String, active: Boolean): Result<Unit> =
        try {
            membersCol(ownerUid).document(memberUid).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, "users/$ownerUid/members/$memberUid"), e))
        }

    suspend fun removeMember(ownerUid: String, memberUid: String): Result<Unit> =
        try {
            membersCol(ownerUid).document(memberUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.DELETE, "users/$ownerUid/members/$memberUid"), e))
        }

    suspend fun lookupInvite(rawCode: String): Result<RestaurantInviteDoc> {
        val code = normalizeCode(rawCode)
        if (code.length < 6 || code.length > 16) {
            return Result.failure(IllegalArgumentException("Enter a valid 8-character invite code."))
        }
        return try {
            val snap = invitesCol().document(code).get().await()
            val invite = snap.toObject(RestaurantInviteDoc::class.java, estimate)
                ?: return Result.failure(IllegalStateException("Invite code not found. Double-check with the restaurant owner."))
            if (!invite.active) {
                return Result.failure(IllegalStateException("This invite code has been paused or revoked by the owner."))
            }
            Result.success(invite.copy(code = code))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.GET, "restaurantInvites/$code"), e))
        }
    }

    suspend fun joinRestaurantWithInvite(rawCode: String): Result<WorkspaceSession> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
        val myUid = user.uid
        val code = normalizeCode(rawCode)
        val inviteResult = lookupInvite(code)
        val invite = inviteResult.getOrElse { return Result.failure(it) }

        if (invite.restaurantId == myUid) {
            return Result.failure(IllegalStateException("This invite code belongs to your own restaurant."))
        }
        val role = UserRole.entries.firstOrNull { it.name == invite.role && it != UserRole.OWNER }
            ?: return Result.failure(IllegalStateException("Invalid invite role."))

        val memberName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: role.label
        val email = user.email.orEmpty().take(200)

        return try {
            val memberRef = membersCol(invite.restaurantId).document(myUid)
            val existingMember = memberRef.get().await()
            if (!existingMember.exists()) {
                memberRef.set(
                    mapOf(
                        "userId" to myUid,
                        "restaurantId" to invite.restaurantId,
                        "role" to role.name,
                        "displayName" to memberName.take(120),
                        "email" to email,
                        "inviteCode" to code,
                        "active" to true,
                        "joinedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val isActive = existingMember.getBoolean("active") == true
                if (!isActive) {
                    return Result.failure(IllegalStateException("Your access to this restaurant was revoked by the owner."))
                }
            }

            profilesCol().document(myUid).set(
                mapOf(
                    "userId" to myUid,
                    "activeRestaurantId" to invite.restaurantId,
                    "activeRole" to role.name,
                    "activeRestaurantName" to invite.restaurantName.take(160),
                    "inviteCodeUsed" to code,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(
                WorkspaceSession(
                    restaurantId = invite.restaurantId,
                    role = role,
                    restaurantName = invite.restaurantName,
                    inviteCodeUsed = code,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.WRITE, "users/${invite.restaurantId}/members/$myUid"), e))
        }
    }

    suspend fun leaveJoinedRestaurant(joinedRestaurantId: String): Result<Unit> {
        val myUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        return try {
            if (joinedRestaurantId.isNotBlank() && joinedRestaurantId != myUid) {
                runCatching { membersCol(joinedRestaurantId).document(myUid).delete().await() }
            }
            profilesCol().document(myUid).set(
                mapOf(
                    "userId" to myUid,
                    "activeRestaurantId" to myUid,
                    "activeRole" to UserRole.OWNER.name,
                    "activeRestaurantName" to "",
                    "inviteCodeUsed" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.WRITE, "userProfiles/$myUid"), e))
        }
    }

    suspend fun verifyMembershipStillActive(ownerUid: String): UserRole? {
        val myUid = auth.currentUser?.uid ?: return null
        if (ownerUid == myUid) return UserRole.OWNER
        return try {
            val doc = membersCol(ownerUid).document(myUid).get().await()
            if (!doc.exists() || doc.getBoolean("active") != true) return null
            val roleName = doc.getString("role") ?: return null
            UserRole.entries.firstOrNull { it.name == roleName && it != UserRole.OWNER }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildRandomCode(length: Int): String =
        buildString(length) {
            repeat(length) {
                append(INVITE_CHARS[random.nextInt(INVITE_CHARS.length)])
            }
        }

    companion object {
        fun normalizeCode(raw: String): String =
            raw.trim().removePrefix("THALIDESK_INVITE:").uppercase().filter { it.isLetterOrDigit() }
    }
}
