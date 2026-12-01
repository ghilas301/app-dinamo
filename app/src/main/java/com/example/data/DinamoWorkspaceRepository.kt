package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.*
import com.google.firebase.Firebase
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
import java.util.UUID

class DinamoWorkspaceRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("L'utilisateur doit être connecté avec Google.")

    fun currentUserDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "Associé"

    fun currentUserEmail(): String = auth.currentUser?.email.orEmpty()

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$userId")
                }
                throw error
            }

    fun observeWorkspaces(userId: String): Flow<List<Workspace>> =
        db.collection("workspaces")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { it.toObjects(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "workspaces")
                }
                throw error
            }

    fun observeSettings(workspaceId: String, userId: String): Flow<BusinessSettings?> = flow {
        require(workspaceId.isNotBlank() && userId.isNotBlank())
        val path = "workspaces/$workspaceId/settings"
        emitAll(
            db.collection("workspaces").document(workspaceId)
                .collection("settings")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BusinessSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .firstOrNull()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> = try {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val snap = userRef.get().await()
        if (!snap.exists()) {
            userRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to currentUserDisplayName(),
                    "email" to currentUserEmail(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    suspend fun createWorkspace(workspaceName: String, partnerName: String): Result<String> = try {
        val uid = requireUserId()
        val cleanWsName = workspaceName.trim().ifBlank { "DINAMO SPORT" }.take(100)
        val cleanPartnerName = partnerName.trim().ifBlank { currentUserDisplayName() }.take(120)
        val wsId = "ws_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val inviteCode = "DS${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"

        val batch = db.batch()
        val wsRef = db.collection("workspaces").document(wsId)
        batch.set(
            wsRef,
            mapOf(
                "name" to cleanWsName,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "inviteCode" to inviteCode,
                "partnerAName" to cleanPartnerName,
                "partnerAUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        val settingsRef = wsRef.collection("settings").document("config")
        batch.set(
            settingsRef,
            mapOf(
                "memberUids" to listOf(uid),
                "stockReservationStatus" to OrderStatus.CONFIRMEE.name,
                "stockDeductionStatus" to OrderStatus.EXPEDIEE.name,
                "allowNegativeStock" to false,
                "deliveredCountsAsPaid" to true,
                "returnShippingCostRule" to ReturnShippingRule.DEDUCT_FROM_PROFIT.name,
                "discountScope" to DiscountScope.ORDER_ONLY.name,
                "wilayas" to DEFAULT_ALGERIAN_WILAYAS,
                "expenseCategories" to DEFAULT_EXPENSE_CATEGORIES,
                "nextOrderSeq" to 1L,
                "updatedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        val inviteRef = db.collection("workspace_invites").document(inviteCode)
        batch.set(
            inviteRef,
            mapOf(
                "workspaceId" to wsId,
                "workspaceName" to cleanWsName,
                "ownerId" to uid,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        if (userSnap.exists()) {
            batch.update(
                userRef,
                mapOf(
                    "activeWorkspaceId" to wsId,
                    "displayName" to cleanPartnerName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        } else {
            batch.set(
                userRef,
                mapOf(
                    "userId" to uid,
                    "displayName" to cleanPartnerName,
                    "email" to currentUserEmail(),
                    "activeWorkspaceId" to wsId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }

        batch.commit().await()
        Result.success(wsId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces")
        Result.failure(e)
    }

    suspend fun joinWorkspaceByInviteCode(rawCode: String, partnerName: String): Result<String> = try {
        val uid = requireUserId()
        val code = rawCode.trim().uppercase()
        require(code.matches(Regex("^[a-zA-Z0-9_\\-]{4,32}$"))) {
            "Code d'invitation invalide."
        }
        val inviteSnap = db.collection("workspace_invites").document(code).get().await()
        if (!inviteSnap.exists() || inviteSnap.getBoolean("active") != true) {
            throw IllegalStateException("Code d'invitation introuvable ou inactif.")
        }
        val wsId = inviteSnap.getString("workspaceId")
            ?: throw IllegalStateException("Espace associé introuvable.")
        val cleanPartnerName = partnerName.trim().ifBlank { currentUserDisplayName() }.take(120)

        db.collection("workspaces").document(wsId).update(
            mapOf(
                "memberUids" to FieldValue.arrayUnion(uid),
                "partnerBName" to cleanPartnerName,
                "partnerBUid" to uid,
                "lastJoinCode" to code,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()

        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        if (userSnap.exists()) {
            userRef.update(
                mapOf(
                    "activeWorkspaceId" to wsId,
                    "displayName" to cleanPartnerName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            userRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to cleanPartnerName,
                    "email" to currentUserEmail(),
                    "activeWorkspaceId" to wsId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

        Result.success(wsId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces")
        Result.failure(e)
    }

    suspend fun syncWorkspaceMembersAcrossCollections(workspace: Workspace): Result<Int> = try {
        val uid = requireUserId()
        val members = workspace.memberUids
        if (members.size <= 1) return Result.success(0)

        val collections = listOf(
            "settings", "customers", "products", "variants", "orders",
            "order_items", "order_status_history", "carriers", "carrier_rates",
            "suppliers", "purchases", "purchase_items", "stock_movements",
            "expenses", "partner_transactions", "profit_distributions", "audit_logs"
        )
        val wsRef = db.collection("workspaces").document(workspace.id)
        var updatedCount = 0
        val batch = db.batch()
        for (col in collections) {
            val snap = wsRef.collection(col).whereArrayContains("memberUids", uid).get().await()
            for (doc in snap.documents) {
                @Suppress("UNCHECKED_CAST")
                val docMembers = (doc.get("memberUids") as? List<String>).orEmpty()
                if (!docMembers.containsAll(members)) {
                    val payload = mutableMapOf<String, Any>("memberUids" to members)
                    if (doc.contains("updatedAt")) {
                        payload["updatedAt"] = FieldValue.serverTimestamp()
                    }
                    batch.update(doc.reference, payload)
                    updatedCount++
                }
            }
        }
        if (updatedCount > 0) batch.commit().await()
        Result.success(updatedCount)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces/${workspace.id}")
        Result.failure(e)
    }

    suspend fun updateBusinessSettings(workspaceId: String, settings: BusinessSettings): Result<Unit> = try {
        val uid = requireUserId()
        val docRef = db.collection("workspaces").document(workspaceId)
            .collection("settings").document(settings.id.ifBlank { "config" })
        docRef.update(
            mapOf(
                "stockReservationStatus" to settings.stockReservationStatus,
                "stockDeductionStatus" to settings.stockDeductionStatus,
                "allowNegativeStock" to settings.allowNegativeStock,
                "deliveredCountsAsPaid" to settings.deliveredCountsAsPaid,
                "returnShippingCostRule" to settings.returnShippingCostRule,
                "discountScope" to settings.discountScope,
                "wilayas" to settings.wilayas,
                "expenseCategories" to settings.expenseCategories,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId/settings/config")
        Result.failure(e)
    }

    suspend fun updatePartnerNames(
        workspaceId: String,
        partnerAName: String,
        partnerBName: String,
    ): Result<Unit> = try {
        requireUserId()
        val payload = mutableMapOf<String, Any>(
            "partnerAName" to partnerAName.trim().ifBlank { "Associé A" }.take(120),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (partnerBName.isNotBlank()) {
            payload["partnerBName"] = partnerBName.trim().take(120)
        }
        db.collection("workspaces").document(workspaceId).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId")
        Result.failure(e)
    }
}
