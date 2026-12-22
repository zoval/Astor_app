package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Debt
import com.example.data.model.DebtCategory
import com.example.data.model.DebtDirection
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class DebtDraft(
    val id: String? = null,
    val title: String,
    val counterparty: String,
    val direction: DebtDirection,
    val category: DebtCategory,
    val totalAmountCents: Long,
    val initialPaidAmountCents: Long = 0L,
    val dueDateMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val reminderDaysBefore: Int = 1,
    val notes: String = "",
)

data class PaymentDraft(
    val debtId: String,
    val amountCents: Long,
    val paidAtMillis: Long,
    val method: PaymentMethod,
    val note: String,
)

class LedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(firestoreForContext(context))

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your ledger.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in account changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun debtsCollection(userId: String) =
        db.collection("users").document(userId).collection("debts")

    private fun paymentsCollection(userId: String) =
        db.collection("users").document(userId).collection("payments")

    fun observeDebts(userId: String): Flow<List<Debt>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/debts"
        emitAll(
            debtsCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Debt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<Debt> { it.settled }
                            .thenBy { it.dueDateMillis ?: Long.MAX_VALUE }
                            .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    )
                }
                .catchListErrors(uid, path)
        )
    }

    fun observePayments(userId: String): Flow<List<Payment>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/payments"
        emitAll(
            paymentsCollection(uid)
                .orderBy("paidAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Payment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catchListErrors(uid, path)
        )
    }

    private fun <T> Flow<T>.catchListErrors(uid: String, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            // Signing out immediately revokes Firestore read access; complete cleanly so
            // the exiting screen does not flash an error banner during sign-out fade-out.
            if (auth.currentUser?.uid != uid) return@catch
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null) {
                handleFirestoreError(exceptionToLog, OperationType.LIST, path)
            }
            throw error
        }

    suspend fun saveDebt(userId: String, draft: DebtDraft): Result<String> {
        val isCreate = draft.id.isNullOrBlank()
        var docPath = "users/$userId/debts/${draft.id ?: "new"}"
        return try {
            val uid = requireUserId(userId)
            val trimmedTitle = draft.title.trim()
            val trimmedCounterparty = draft.counterparty.trim()
            val trimmedNotes = draft.notes.trim()

            require(trimmedTitle.length in 1..120) { "Title must be 1 to 120 characters." }
            require(trimmedCounterparty.length in 1..100) { "Counterparty must be 1 to 100 characters." }
            require(draft.totalAmountCents in 1L..100_000_000_000L) { "Amount must be greater than ₱0.00." }
            require(trimmedNotes.length <= 500) { "Notes cannot exceed 500 characters." }

            val validReminderDays = if (draft.reminderDaysBefore in ALLOWED_REMINDER_DAYS) {
                draft.reminderDaysBefore
            } else {
                1
            }
            val effectiveReminderEnabled = draft.reminderEnabled && draft.dueDateMillis != null
            val safeDueDate = draft.dueDateMillis?.takeIf { it > 0L }

            if (isCreate) {
                val safePaid = draft.initialPaidAmountCents.coerceIn(0L, draft.totalAmountCents)
                val isSettled = safePaid >= draft.totalAmountCents
                val docRef = debtsCollection(uid).document()
                docPath = docRef.path

                val rawPayload = mapOf<String, Any?>(
                    "userId" to uid,
                    "title" to trimmedTitle,
                    "counterparty" to trimmedCounterparty,
                    "direction" to draft.direction.name,
                    "category" to draft.category.name,
                    "totalAmountCents" to draft.totalAmountCents,
                    "paidAmountCents" to safePaid,
                    "dueDateMillis" to safeDueDate,
                    "reminderEnabled" to (effectiveReminderEnabled && !isSettled),
                    "reminderDaysBefore" to validReminderDays,
                    "notes" to trimmedNotes,
                    "settled" to isSettled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }

                docRef.set(rawPayload).await()
                Result.success(docRef.id)
            } else {
                val debtId = draft.id!!
                val docRef = debtsCollection(uid).document(debtId)
                docPath = docRef.path

                db.runTransaction { tx ->
                    val existingSnap = tx.get(docRef)
                    check(existingSnap.exists()) { "Debt entry no longer exists." }
                    val existingPaid = (existingSnap.getLong("paidAmountCents") ?: 0L)
                        .coerceIn(0L, draft.totalAmountCents)
                    val isSettled = existingPaid >= draft.totalAmountCents

                    val updates = mutableMapOf<String, Any>(
                        "title" to trimmedTitle,
                        "counterparty" to trimmedCounterparty,
                        "direction" to draft.direction.name,
                        "category" to draft.category.name,
                        "totalAmountCents" to draft.totalAmountCents,
                        "paidAmountCents" to existingPaid,
                        "dueDateMillis" to (safeDueDate ?: FieldValue.delete()),
                        "reminderEnabled" to (effectiveReminderEnabled && !isSettled),
                        "reminderDaysBefore" to validReminderDays,
                        "notes" to trimmedNotes,
                        "settled" to isSettled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.update(docRef, updates)
                }.await()
                Result.success(debtId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isCreate) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun updateReminderSettings(
        userId: String,
        debtId: String,
        enabled: Boolean,
        daysBefore: Int
    ): Result<Unit> {
        val docPath = "users/$userId/debts/$debtId"
        return try {
            val uid = requireUserId(userId)
            require(debtId.isNotBlank()) { "Debt ID is required." }
            val safeDays = if (daysBefore in ALLOWED_REMINDER_DAYS) daysBefore else 1
            debtsCollection(uid).document(debtId).update(
                mapOf(
                    "reminderEnabled" to enabled,
                    "reminderDaysBefore" to safeDays,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(userId: String, draft: PaymentDraft): Result<Boolean> {
        val debtPath = "users/$userId/debts/${draft.debtId}"
        return try {
            val uid = requireUserId(userId)
            require(draft.debtId.isNotBlank()) { "Debt ID is required." }
            require(draft.amountCents in 1L..100_000_000_000L) { "Payment must be greater than ₱0.00." }
            require(draft.paidAtMillis > 0L) { "Payment date is invalid." }
            val trimmedNote = draft.note.trim()
            require(trimmedNote.length <= 300) { "Payment note cannot exceed 300 characters." }

            val debtRef = debtsCollection(uid).document(draft.debtId)
            val paymentRef = paymentsCollection(uid).document()

            val becameSettled = db.runTransaction { tx ->
                val debtSnap = tx.get(debtRef)
                check(debtSnap.exists()) { "Debt entry not found." }
                val totalCents = debtSnap.getLong("totalAmountCents") ?: 0L
                val paidCents = debtSnap.getLong("paidAmountCents") ?: 0L
                val remaining = (totalCents - paidCents).coerceAtLeast(0L)
                require(draft.amountCents <= remaining) {
                    "Payment exceeds the remaining balance."
                }
                val newPaid = paidCents + draft.amountCents
                val isNowSettled = newPaid >= totalCents

                val paymentPayload = mapOf(
                    "userId" to uid,
                    "debtId" to draft.debtId,
                    "debtTitle" to (debtSnap.getString("title") ?: "Debt"),
                    "counterparty" to (debtSnap.getString("counterparty") ?: "Counterparty"),
                    "direction" to (debtSnap.getString("direction") ?: DebtDirection.OWED_BY_ME.name),
                    "amountCents" to draft.amountCents,
                    "paidAtMillis" to draft.paidAtMillis,
                    "method" to draft.method.name,
                    "note" to trimmedNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                )

                tx.set(paymentRef, paymentPayload)
                tx.update(
                    debtRef,
                    mapOf(
                        "paidAmountCents" to newPaid,
                        "settled" to isNowSettled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                isNowSettled
            }.await()

            Result.success(becameSettled)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, debtPath)
            Result.failure(e)
        }
    }

    suspend fun deletePayment(userId: String, payment: Payment): Result<Unit> {
        val paymentPath = "users/$userId/payments/${payment.id}"
        return try {
            val uid = requireUserId(userId)
            require(payment.id.isNotBlank()) { "Payment ID is required." }

            val paymentRef = paymentsCollection(uid).document(payment.id)
            val debtRef = debtsCollection(uid).document(payment.debtId)

            db.runTransaction { tx ->
                val paymentSnap = tx.get(paymentRef)
                if (!paymentSnap.exists()) return@runTransaction
                val actualAmount = paymentSnap.getLong("amountCents") ?: payment.amountCents
                val debtSnap = if (payment.debtId.isNotBlank()) tx.get(debtRef) else null

                tx.delete(paymentRef)

                if (debtSnap != null && debtSnap.exists()) {
                    val totalCents = debtSnap.getLong("totalAmountCents") ?: 0L
                    val currentPaid = debtSnap.getLong("paidAmountCents") ?: 0L
                    val newPaid = (currentPaid - actualAmount).coerceIn(0L, totalCents)
                    val isSettled = newPaid >= totalCents
                    tx.update(
                        debtRef,
                        mapOf(
                            "paidAmountCents" to newPaid,
                            "settled" to isSettled,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, paymentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDebt(userId: String, debtId: String): Result<Unit> {
        val debtPath = "users/$userId/debts/$debtId"
        return try {
            val uid = requireUserId(userId)
            require(debtId.isNotBlank()) { "Debt ID is required." }

            val linkedPayments = paymentsCollection(uid)
                .whereEqualTo("debtId", debtId)
                .get()
                .await()

            val refsToDelete = buildList {
                linkedPayments.documents.forEach { doc -> add(doc.reference) }
                add(debtsCollection(uid).document(debtId))
            }

            refsToDelete.chunked(MAX_DELETE_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, debtPath)
            Result.failure(e)
        }
    }

    companion object {
        val ALLOWED_REMINDER_DAYS = setOf(0, 1, 3, 7)
        private const val MAX_DELETE_BATCH_OPS = 450

        fun firestoreForContext(context: Context): FirebaseFirestore {
            val databaseId = context.applicationContext
                .getString(R.string.firestore_database_id)
                .trim()
            return if (databaseId.isEmpty() || databaseId == "(default)") {
                FirebaseFirestore.getInstance()
            } else {
                FirebaseFirestore.getInstance(databaseId)
            }
        }
    }
}
