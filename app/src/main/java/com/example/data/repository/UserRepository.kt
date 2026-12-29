package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(private val db: FirebaseFirestore) {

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

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId).snapshots()
                .map { snapshot -> snapshot.toObject(UserProfile::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.GET, path)
                    emit(null)
                }
        )
    }

    suspend fun createOrUpdateProfile(profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)

        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "Creator_${uid.take(5)}" },
                    "email" to profile.email,
                    "avatarUrl" to profile.avatarUrl,
                    "channelHandle" to profile.channelHandle.ifBlank { "@creator_${uid.take(5)}" },
                    "bio" to profile.bio.ifBlank { "Welcome to my VidTube channel! Subscribe for new videos every week." },
                    "subscribersCount" to 0L,
                    "walletBalance" to 1250.0, // Initial creator bonus grant for monetization demo!
                    "totalEarnings" to 1250.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to profile.displayName,
                    "bio" to profile.bio,
                    "channelHandle" to profile.channelHandle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (profile.avatarUrl.isNotBlank()) {
                    updates["avatarUrl"] = profile.avatarUrl
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeWalletTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
        val path = "users/$userId/wallet_transactions"
        emitAll(
            db.collection("users").document(userId).collection("wallet_transactions")
                .snapshots()
                .map { snapshot -> snapshot.toObjects(WalletTransaction::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    suspend fun requestPayout(
        userId: String,
        amount: Double,
        method: String,
        accountDetails: String
    ): Result<Unit> {
        val userDoc = db.collection("users").document(userId)
        val txDoc = userDoc.collection("wallet_transactions").document()

        val txPayload = mapOf(
            "userId" to userId,
            "type" to "payout",
            "amount" to amount,
            "status" to "completed",
            "note" to "Payout via $method ($accountDetails)",
            "createdAt" to FieldValue.serverTimestamp()
        )

        return try {
            txDoc.set(txPayload).await()
            userDoc.update(
                mapOf(
                    "walletBalance" to FieldValue.increment(-amount),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, txDoc.path)
            Result.failure(e)
        }
    }

    suspend fun creditAdRevenue(userId: String, amount: Double) {
        val userDoc = db.collection("users").document(userId)
        val txDoc = userDoc.collection("wallet_transactions").document()

        val txPayload = mapOf(
            "userId" to userId,
            "type" to "ad_revenue",
            "amount" to amount,
            "status" to "completed",
            "note" to "Ad Revenue from Video Impressions",
            "createdAt" to FieldValue.serverTimestamp()
        )

        try {
            txDoc.set(txPayload).await()
            userDoc.update(
                mapOf(
                    "walletBalance" to FieldValue.increment(amount),
                    "totalEarnings" to FieldValue.increment(amount),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, txDoc.path)
        }
    }
}
