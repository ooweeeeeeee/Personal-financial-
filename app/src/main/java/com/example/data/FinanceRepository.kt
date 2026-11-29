package com.example.data

import android.content.Context
import com.example.R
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
import java.security.SecureRandom
import kotlin.math.roundToLong

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUid(expectedMyUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedMyUid != null && uid != expectedMyUid) {
            throw IllegalStateException("Signed-in user changed; refusing stale session operation.")
        }
        return uid
    }

    private fun requireLedgerUid(ledgerUid: String): String {
        requireSignedInUid()
        require(ledgerUid.isNotBlank()) { "Target ledger ID must not be blank." }
        return ledgerUid
    }

    private fun cleanActorName(raw: String): String =
        raw.trim().take(60)

    private fun householdInvitesCol() =
        db.collection("household_invites")

    private fun householdConfigDoc(uid: String) =
        db.collection("users").document(uid).collection("household_config").document("main")

    private fun partnersCol(hostUid: String) =
        db.collection("users").document(hostUid).collection("partners")

    private fun profileDoc(uid: String) =
        db.collection("users").document(uid).collection("finance_profile").document("main")

    private fun payStreamsCol(uid: String) =
        db.collection("users").document(uid).collection("pay_streams")

    private fun extraIncomesCol(uid: String) =
        db.collection("users").document(uid).collection("extra_incomes")

    private fun billsCol(uid: String) =
        db.collection("users").document(uid).collection("bills")

    private fun savingsGoalsCol(uid: String) =
        db.collection("users").document(uid).collection("savings_goals")

    private fun monthlySnapshotsCol(uid: String) =
        db.collection("users").document(uid).collection("monthly_snapshots")

    private fun dailySpendsCol(uid: String) =
        db.collection("users").document(uid).collection("daily_spends")

    // --- Household Partner Sync Observers & Actions ---

    fun observeHouseholdConfig(myUid: String): Flow<HouseholdConfig?> = flow {
        val signedUid = requireSignedInUid(myUid)
        val path = "users/$signedUid/household_config/main"
        emitAll(
            householdConfigDoc(signedUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            HouseholdConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observePartners(ledgerUid: String): Flow<List<HouseholdPartner>> = flow {
        val targetUid = requireLedgerUid(ledgerUid)
        val path = "users/$targetUid/partners"
        emitAll(
            partnersCol(targetUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        HouseholdPartner::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMyPartnerMembership(hostUid: String, myUid: String): Flow<HouseholdPartner?> = flow {
        val signedUid = requireSignedInUid(myUid)
        require(hostUid.isNotBlank()) { "Host UID must not be blank" }
        val path = "users/$hostUid/partners/$signedUid"
        emitAll(
            partnersCol(hostUid)
                .document(signedUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            HouseholdPartner::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun generatePartnerInviteCode(
        myUid: String,
        hostDisplayName: String,
        hostEmail: String
    ): Result<String> {
        var path = "household_invites/new"
        return try {
            val signedUid = requireSignedInUid(myUid)
            val cleanName = cleanActorName(hostDisplayName).ifBlank { "Partner" }
            val cleanEmail = hostEmail.trim().take(120)

            val existingConfigSnap = householdConfigDoc(signedUid).get().await()
            val existingConfig = if (existingConfigSnap.exists()) {
                existingConfigSnap.toObject(HouseholdConfig::class.java)
            } else null

            // Generate an unambiguous 6-character code and verify it is unused
            var code = randomInviteCode()
            repeat(4) {
                val candidate = randomInviteCode()
                val check = householdInvitesCol().document(candidate).get().await()
                if (!check.exists()) {
                    code = candidate
                    return@repeat
                }
            }

            path = "household_invites/$code"
            val expiresAtMillis = System.currentTimeMillis() + INVITE_TTL_MILLIS
            val batch = db.batch()

            // Clean up previous active code if rotating
            val oldCode = existingConfig?.activeInviteCode.orEmpty()
            if (oldCode.length == 6 && oldCode != code && INVITE_CODE_REGEX.matches(oldCode)) {
                val oldInviteSnap = householdInvitesCol().document(oldCode).get().await()
                if (oldInviteSnap.exists() && oldInviteSnap.getString("hostUid") == signedUid) {
                    batch.delete(householdInvitesCol().document(oldCode))
                }
            }

            batch.set(
                householdInvitesCol().document(code),
                mapOf(
                    "code" to code,
                    "hostUid" to signedUid,
                    "hostName" to cleanName,
                    "hostEmail" to cleanEmail,
                    "expiresAtMillis" to expiresAtMillis,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            if (existingConfigSnap.exists()) {
                batch.update(
                    householdConfigDoc(signedUid),
                    mapOf(
                        "mode" to HouseholdSyncMode.HOST.name,
                        "activeHostUid" to signedUid,
                        "hostName" to cleanName,
                        "displayName" to cleanName,
                        "activeInviteCode" to code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    householdConfigDoc(signedUid),
                    mapOf(
                        "userId" to signedUid,
                        "mode" to HouseholdSyncMode.HOST.name,
                        "activeHostUid" to signedUid,
                        "hostName" to cleanName,
                        "displayName" to cleanName,
                        "activeInviteCode" to code,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokePartnerInviteCode(
        myUid: String,
        inviteCode: String
    ): Result<Unit> {
        val cleanCode = normalizeInviteCode(inviteCode)
        val path = "household_invites/$cleanCode"
        return try {
            val signedUid = requireSignedInUid(myUid)
            val batch = db.batch()
            if (INVITE_CODE_REGEX.matches(cleanCode)) {
                val snap = householdInvitesCol().document(cleanCode).get().await()
                if (snap.exists() && snap.getString("hostUid") == signedUid) {
                    batch.delete(householdInvitesCol().document(cleanCode))
                }
            }
            val configSnap = householdConfigDoc(signedUid).get().await()
            if (configSnap.exists()) {
                batch.update(
                    householdConfigDoc(signedUid),
                    mapOf(
                        "activeInviteCode" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun joinHouseholdWithCode(
        myUid: String,
        rawCode: String,
        partnerDisplayName: String,
        partnerEmail: String
    ): Result<String> {
        val code = normalizeInviteCode(rawCode)
        var path = "household_invites/$code"
        return try {
            val signedUid = requireSignedInUid(myUid)
            require(INVITE_CODE_REGEX.matches(code)) {
                "Enter the 6-character invite code shown on your partner's phone."
            }
            val cleanPartnerName = cleanActorName(partnerDisplayName).ifBlank { "Partner" }
            val cleanPartnerEmail = partnerEmail.trim().take(120)

            val inviteSnap = householdInvitesCol().document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(
                    IllegalArgumentException("Invite code not found or already used. Ask your partner to tap New Code.")
                )
            }
            val invite = inviteSnap.toObject(HouseholdInvite::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid invite code record."))

            if (invite.hostUid.isBlank()) {
                return Result.failure(IllegalArgumentException("Invite code is missing host details."))
            }
            if (invite.hostUid == signedUid) {
                return Result.failure(
                    IllegalArgumentException("That's your own invite code! Enter this code on your partner's phone signed into their Google account.")
                )
            }
            if (invite.isExpired()) {
                return Result.failure(
                    IllegalArgumentException("This invite code has expired. Ask your partner to generate a fresh code.")
                )
            }

            val hostUid = invite.hostUid
            val hostName = cleanActorName(invite.hostName).ifBlank { "Partner" }
            val existingMyConfig = householdConfigDoc(signedUid).get().await()

            path = "users/$hostUid/partners/$signedUid"
            val batch = db.batch()
            batch.set(
                partnersCol(hostUid).document(signedUid),
                mapOf(
                    "hostUid" to hostUid,
                    "partnerUid" to signedUid,
                    "partnerName" to cleanPartnerName,
                    "partnerEmail" to cleanPartnerEmail,
                    "hostName" to hostName,
                    "inviteCode" to code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (existingMyConfig.exists()) {
                batch.update(
                    householdConfigDoc(signedUid),
                    mapOf(
                        "mode" to HouseholdSyncMode.PARTNER.name,
                        "activeHostUid" to hostUid,
                        "hostName" to hostName,
                        "displayName" to cleanPartnerName,
                        "activeInviteCode" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    householdConfigDoc(signedUid),
                    mapOf(
                        "userId" to signedUid,
                        "mode" to HouseholdSyncMode.PARTNER.name,
                        "activeHostUid" to hostUid,
                        "hostName" to hostName,
                        "displayName" to cleanPartnerName,
                        "activeInviteCode" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.delete(householdInvitesCol().document(code))
            batch.commit().await()

            Result.success(hostName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unlinkPartner(
        myUid: String,
        hostUid: String,
        partnerUidToRemove: String,
        fallbackDisplayName: String
    ): Result<Unit> {
        val path = "users/$hostUid/partners/$partnerUidToRemove"
        return try {
            val signedUid = requireSignedInUid(myUid)
            val cleanFallback = cleanActorName(fallbackDisplayName).ifBlank { "Me" }
            val batch = db.batch()

            batch.delete(partnersCol(hostUid).document(partnerUidToRemove))

            if (signedUid == partnerUidToRemove) {
                val myConfigSnap = householdConfigDoc(signedUid).get().await()
                if (myConfigSnap.exists()) {
                    batch.update(
                        householdConfigDoc(signedUid),
                        mapOf(
                            "mode" to HouseholdSyncMode.SOLO.name,
                            "activeHostUid" to signedUid,
                            "hostName" to "",
                            "displayName" to cleanFallback,
                            "activeInviteCode" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()

            if (signedUid == partnerUidToRemove) {
                seedBaselineIfEmpty(signedUid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun resetStalePartnerConfigToSolo(
        myUid: String,
        fallbackDisplayName: String
    ): Result<Unit> {
        val path = "users/$myUid/household_config/main"
        return try {
            val signedUid = requireSignedInUid(myUid)
            val cleanFallback = cleanActorName(fallbackDisplayName).ifBlank { "Me" }
            val snap = householdConfigDoc(signedUid).get().await()
            if (snap.exists()) {
                householdConfigDoc(signedUid).update(
                    mapOf(
                        "mode" to HouseholdSyncMode.SOLO.name,
                        "activeHostUid" to signedUid,
                        "hostName" to "",
                        "displayName" to cleanFallback,
                        "activeInviteCode" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            seedBaselineIfEmpty(signedUid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHouseholdDisplayName(
        myUid: String,
        status: HouseholdSyncStatus,
        newDisplayName: String
    ): Result<Unit> {
        val path = "users/$myUid/household_config/main"
        return try {
            val signedUid = requireSignedInUid(myUid)
            val cleanName = cleanActorName(newDisplayName)
            require(cleanName.length in 1..60) { "Display name must be between 1 and 60 characters." }

            val configSnap = householdConfigDoc(signedUid).get().await()
            val batch = db.batch()
            val resolvedMode = status.mode
            val resolvedActiveHost = if (status.isPartnerGuest) status.activeLedgerUid else signedUid
            val resolvedHostName = if (status.isPartnerGuest) status.hostName else cleanName

            if (configSnap.exists()) {
                batch.update(
                    householdConfigDoc(signedUid),
                    mapOf(
                        "mode" to resolvedMode.name,
                        "activeHostUid" to resolvedActiveHost,
                        "hostName" to resolvedHostName,
                        "displayName" to cleanName,
                        "activeInviteCode" to status.activeInviteCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    householdConfigDoc(signedUid),
                    mapOf(
                        "userId" to signedUid,
                        "mode" to resolvedMode.name,
                        "activeHostUid" to resolvedActiveHost,
                        "hostName" to resolvedHostName,
                        "displayName" to cleanName,
                        "activeInviteCode" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (status.isPartnerGuest) {
                batch.update(
                    partnersCol(status.activeLedgerUid).document(signedUid),
                    mapOf(
                        "partnerName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (status.partners.isNotEmpty()) {
                status.partners.forEach { partner ->
                    if (partner.partnerUid.isNotBlank()) {
                        batch.update(
                            partnersCol(signedUid).document(partner.partnerUid),
                            mapOf(
                                "hostName" to cleanName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun randomInviteCode(): String {
        val chars = CharArray(6) { INVITE_ALPHABET[secureRandom.nextInt(INVITE_ALPHABET.length)] }
        return String(chars)
    }

    // --- Real-time Financial Observers ---

    fun observeProfile(userId: String): Flow<FinanceProfile?> = flow {
        val uid = requireLedgerUid(userId)
        val path = "users/$uid/finance_profile/main"
        emitAll(
            profileDoc(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            FinanceProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observePayStreams(userId: String): Flow<List<PayStream>> = flow {
        val uid = requireLedgerUid(userId)
        val path = "users/$uid/pay_streams"
        emitAll(
            payStreamsCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PayStream::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeBills(userId: String): Flow<List<MonthlyBill>> = flow {
        val uid = requireLedgerUid(userId)
        val path = "users/$uid/bills"
        emitAll(
            billsCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MonthlyBill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeExtraIncomes(userId: String): Flow<List<ExtraIncomeItem>> = flow {
        val uid = requireLedgerUid(userId)
        val path = "users/$uid/extra_incomes"
        emitAll(
            extraIncomesCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ExtraIncomeItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        val uid = requireLedgerUid(userId)
        val path = "users/$uid/savings_goals"
        emitAll(
            savingsGoalsCol(uid)
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SavingsGoal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMonthlySnapshots(userId: String): Flow<List<MonthlySnapshot>> = flow {
        val uid = requireLedgerUid(userId)
        val path = "users/$uid/monthly_snapshots"
        emitAll(
            monthlySnapshotsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MonthlySnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDailySpends(userId: String): Flow<List<DailySpend>> = flow {
        val uid = requireLedgerUid(userId)
        val path = "users/$uid/daily_spends"
        emitAll(
            dailySpendsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DailySpend::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser != null) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- Initial Seeding & Reset ---

    suspend fun seedBaselineIfEmpty(userId: String): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        return try {
            val signedInUid = requireSignedInUid()
            // Never seed default spreadsheet data into a partner's shared ledger
            if (userId != signedInUid) {
                return Result.success(Unit)
            }
            val existingProfile = profileDoc(userId).get().await()
            if (existingProfile.exists()) {
                return Result.success(Unit)
            }
            writeBaselineBatch(userId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resetToSpreadsheetBaseline(userId: String): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        return try {
            val uid = requireLedgerUid(userId)
            // Delete existing bills and pay streams first so no stale records remain
            val existingBills = billsCol(uid).get().await()
            val existingStreams = payStreamsCol(uid).get().await()
            val existingExtras = extraIncomesCol(uid).get().await()
            val deleteBatch = db.batch()
            existingBills.documents.forEach { deleteBatch.delete(it.reference) }
            existingStreams.documents.forEach { deleteBatch.delete(it.reference) }
            existingExtras.documents.forEach { deleteBatch.delete(it.reference) }
            val existingProfile = profileDoc(uid).get().await()
            if (existingProfile.exists()) {
                deleteBatch.delete(profileDoc(uid))
            }
            deleteBatch.commit().await()

            writeBaselineBatch(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeBaselineBatch(uid: String) {
        val batch = db.batch()
        batch.set(
            profileDoc(uid),
            mapOf(
                "userId" to uid,
                "bankBalance" to SpreadsheetBaseline.INITIAL_BANK_BALANCE,
                "expectedInflow" to SpreadsheetBaseline.INITIAL_EXPECTED_INFLOW,
                "monthlyExtra" to 0.0,
                "monthlyExtraDescription" to SpreadsheetBaseline.INITIAL_MONTHLY_EXTRA_DESCRIPTION,
                "calcExtra" to SpreadsheetBaseline.INITIAL_CALC_EXTRA,
                "dailyPayAdvanceTotal" to 0.0,
                "dailyPayFeesTotal" to 0.0,
                "dailyPayTransferCount" to 0L,
                "dailyPayDefaultFee" to SpreadsheetBaseline.INITIAL_DAILYPAY_DEFAULT_FEE,
                "seeded" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            extraIncomesCol(uid).document("extra_baseline"),
            mapOf(
                "userId" to uid,
                "title" to "Monthly Extra",
                "amount" to SpreadsheetBaseline.INITIAL_MONTHLY_EXTRA,
                "sourceNote" to "Spreadsheet monthly buffer",
                "sortOrder" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        SpreadsheetBaseline.payStreams.forEach { stream ->
            batch.set(
                payStreamsCol(uid).document(stream.docId),
                mapOf(
                    "userId" to uid,
                    "personName" to stream.personName,
                    "payAmount" to stream.payAmount,
                    "frequency" to stream.frequency.name,
                    "sortOrder" to stream.sortOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        SpreadsheetBaseline.bills.forEach { bill ->
            batch.set(
                billsCol(uid).document(bill.docId),
                mapOf(
                    "userId" to uid,
                    "name" to bill.name,
                    "amount" to bill.amount,
                    "dueDay" to bill.dueDay,
                    "paid" to bill.paid,
                    "debtBalance" to bill.debtBalance,
                    "debtType" to bill.debtType.name,
                    "apr" to bill.apr,
                    "autoUpdateDebt" to bill.autoUpdateDebt,
                    "lastAutoUpdatedCycle" to "",
                    "sortOrder" to bill.sortOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    // --- Profile / Current Calc Mutations ---

    suspend fun updateCurrentCalc(
        userId: String,
        bankBalance: Double,
        expectedInflow: Double,
        calcExtra: Double,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        return try {
            val uid = requireLedgerUid(userId)
            require(bankBalance in -100_000_000.0..100_000_000.0) { "Bank balance out of range" }
            require(expectedInflow in -100_000_000.0..100_000_000.0) { "Expected amount out of range" }
            require(calcExtra in -100_000_000.0..100_000_000.0) { "Extra amount out of range" }

            val updates = mutableMapOf<String, Any>(
                "bankBalance" to bankBalance,
                "expectedInflow" to expectedInflow,
                "calcExtra" to calcExtra,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) {
                updates["updatedByName"] = cleanActor
                updates["lastActionSummary"] = "Updated Current Calc (${formatUsdCompact(bankBalance)} bank)".take(120)
            }
            profileDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun quickUpdateBankBalance(
        userId: String,
        bankBalance: Double,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        return try {
            val uid = requireLedgerUid(userId)
            require(bankBalance in -100_000_000.0..100_000_000.0) { "Bank balance out of range" }
            val updates = mutableMapOf<String, Any>(
                "bankBalance" to bankBalance,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) {
                updates["updatedByName"] = cleanActor
                updates["lastActionSummary"] = "Updated Bank to ${formatUsdCompact(bankBalance)}".take(120)
            }
            profileDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMonthlyExtra(
        userId: String,
        monthlyExtra: Double,
        monthlyExtraDescription: String,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        val trimmedDescription = monthlyExtraDescription.trim()
        return try {
            val uid = requireLedgerUid(userId)
            require(monthlyExtra in 0.0..100_000_000.0) { "Monthly extra must be non-negative" }
            require(trimmedDescription.length <= 120) { "Description must be 120 characters or fewer" }

            val updates = mutableMapOf<String, Any>(
                "monthlyExtra" to monthlyExtra,
                "monthlyExtraDescription" to trimmedDescription,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) {
                updates["updatedByName"] = cleanActor
            }
            profileDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DailyPay Advance Mutations (Expected-only deduction) ---

    private fun roundCurrency(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    suspend fun logDailyPayAdvance(
        userId: String,
        currentProfile: FinanceProfile,
        advanceAmount: Double,
        feeAmount: Double,
        saveAsDefaultFee: Boolean,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        return try {
            val uid = requireLedgerUid(userId)
            require(advanceAmount > 0.0 && advanceAmount <= 100_000_000.0) { "Advance amount must be positive" }
            require(feeAmount in 0.0..10_000.0) { "Fee must be between $0 and $10,000" }

            val nextAdvance = roundCurrency(
                (currentProfile.dailyPayAdvanceTotal + advanceAmount).coerceIn(0.0, 100_000_000.0)
            )
            val nextFees = roundCurrency(
                (currentProfile.dailyPayFeesTotal + feeAmount).coerceIn(0.0, 100_000_000.0)
            )
            val nextCount = (currentProfile.dailyPayTransferCount + 1L).coerceIn(0L, 1000L)
            val nextDefaultFee = if (saveAsDefaultFee) {
                roundCurrency(feeAmount.coerceIn(0.0, 10_000.0))
            } else {
                roundCurrency(currentProfile.dailyPayDefaultFee.coerceIn(0.0, 10_000.0))
            }

            val updates = mutableMapOf<String, Any>(
                "dailyPayAdvanceTotal" to nextAdvance,
                "dailyPayFeesTotal" to nextFees,
                "dailyPayTransferCount" to nextCount,
                "dailyPayDefaultFee" to nextDefaultFee,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) {
                updates["updatedByName"] = cleanActor
                updates["lastActionSummary"] = "Logged DailyPay advance (${formatUsdCompact(advanceAmount + feeAmount)})".take(120)
            }
            profileDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDailyPayTotals(
        userId: String,
        advanceTotal: Double,
        feesTotal: Double,
        transferCount: Long,
        defaultFee: Double,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        return try {
            val uid = requireLedgerUid(userId)
            require(advanceTotal in 0.0..100_000_000.0) { "Advance total must be non-negative" }
            require(feesTotal in 0.0..100_000_000.0) { "Fees total must be non-negative" }
            require(defaultFee in 0.0..10_000.0) { "Default fee must be between $0 and $10,000" }

            val cleanAdvance = roundCurrency(advanceTotal)
            val cleanFees = roundCurrency(feesTotal)
            val cleanCount = if (cleanAdvance <= 0.004 && cleanFees <= 0.004) {
                0L
            } else {
                transferCount.coerceIn(1L, 1000L)
            }

            val updates = mutableMapOf<String, Any>(
                "dailyPayAdvanceTotal" to cleanAdvance,
                "dailyPayFeesTotal" to cleanFees,
                "dailyPayTransferCount" to cleanCount,
                "dailyPayDefaultFee" to roundCurrency(defaultFee),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) {
                updates["updatedByName"] = cleanActor
                updates["lastActionSummary"] = "Updated DailyPay settings".take(120)
            }
            profileDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearDailyPayAdvances(
        userId: String,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/finance_profile/main"
        return try {
            val uid = requireLedgerUid(userId)
            val updates = mutableMapOf<String, Any>(
                "dailyPayAdvanceTotal" to 0.0,
                "dailyPayFeesTotal" to 0.0,
                "dailyPayTransferCount" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) {
                updates["updatedByName"] = cleanActor
                updates["lastActionSummary"] = "Reset DailyPay for payday".take(120)
            }
            profileDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Monthly Bill Mutations ---

    suspend fun toggleBillPaid(
        userId: String,
        bill: MonthlyBill,
        paid: Boolean,
        actorName: String = ""
    ): Result<Double?> {
        val path = "users/$userId/bills/${bill.id}"
        return try {
            val uid = requireLedgerUid(userId)
            require(bill.id.isNotBlank()) { "Bill ID must not be blank" }
            val cleanActor = cleanActorName(actorName)

            val cycleKey = currentBillingCycleKey()
            val shouldAutoUpdate = paid &&
                bill.autoUpdateDebt &&
                bill.debtBalance > 0.004 &&
                bill.amount > 0.004 &&
                bill.lastAutoUpdatedCycle != cycleKey

            if (shouldAutoUpdate) {
                val estimate = bill.payoffEstimate
                val nextBalance = estimate.nextCycleBalanceAfterPayment.coerceIn(0.0, 100_000_000.0)
                val nextDebtType = if (nextBalance <= 0.004) DebtType.NONE else bill.resolvedDebtType
                val updates = mutableMapOf<String, Any>(
                    "paid" to true,
                    "debtBalance" to nextBalance,
                    "debtType" to nextDebtType.name,
                    "lastAutoUpdatedCycle" to cycleKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                billsCol(uid).document(bill.id).update(updates).await()
                Result.success(nextBalance)
            } else {
                val updates = mutableMapOf<String, Any>(
                    "paid" to paid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                billsCol(uid).document(bill.id).update(updates).await()
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun quickUpdateDebtAccount(
        userId: String,
        bill: MonthlyBill,
        debtBalance: Double,
        apr: Double,
        monthlyPayment: Double,
        autoUpdateDebt: Boolean,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/bills/${bill.id}"
        return try {
            val uid = requireLedgerUid(userId)
            require(bill.id.isNotBlank()) { "Bill ID must not be blank" }
            require(debtBalance in 0.0..100_000_000.0) { "Debt balance must be non-negative" }
            require(apr in 0.0..100.0) { "APR must be between 0% and 100%" }
            require(monthlyPayment in 0.0..100_000_000.0) { "Monthly payment must be non-negative" }

            val resolvedType = when {
                debtBalance <= 0.004 -> DebtType.NONE
                bill.resolvedDebtType == DebtType.NONE -> DebtType.SOFT
                else -> bill.resolvedDebtType
            }

            val updates = mutableMapOf<String, Any>(
                "amount" to monthlyPayment,
                "debtBalance" to debtBalance,
                "debtType" to resolvedType.name,
                "apr" to apr,
                "autoUpdateDebt" to autoUpdateDebt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor

            billsCol(uid).document(bill.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetAllBillsUnpaid(
        userId: String,
        billIds: List<String>,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/bills"
        return try {
            val uid = requireLedgerUid(userId)
            if (billIds.isEmpty()) return Result.success(Unit)
            val cleanActor = cleanActorName(actorName)
            val batch = db.batch()
            billIds.filter { it.isNotBlank() }.forEach { id ->
                val updates = mutableMapOf<String, Any>(
                    "paid" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                batch.update(billsCol(uid).document(id), updates)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBill(
        userId: String,
        existingBillId: String?,
        name: String,
        amount: Double,
        dueDay: Long,
        paid: Boolean,
        debtBalance: Double,
        debtType: DebtType,
        apr: Double,
        autoUpdateDebt: Boolean,
        sortOrder: Long,
        actorName: String = ""
    ): Result<Unit> {
        val trimmedName = name.trim()
        val resolvedDebtType = if (debtBalance > 0.0 && debtType == DebtType.NONE) DebtType.SOFT else if (debtBalance <= 0.0) DebtType.NONE else debtType
        val clampedApr = if (resolvedDebtType == DebtType.NONE) 0.0 else apr.coerceIn(0.0, 100.0)
        val resolvedAutoUpdate = resolvedDebtType != DebtType.NONE && autoUpdateDebt
        var path = "users/$userId/bills/${existingBillId ?: "new"}"
        return try {
            val uid = requireLedgerUid(userId)
            require(trimmedName.length in 1..80) { "Bill name must be between 1 and 80 characters" }
            require(amount in 0.0..100_000_000.0) { "Amount must be non-negative" }
            require(dueDay in 0L..31L) { "Due day must be between 0 and 31" }
            require(debtBalance in 0.0..100_000_000.0) { "Debt balance must be non-negative" }
            require(clampedApr in 0.0..100.0) { "APR must be between 0% and 100%" }
            val clampedOrder = sortOrder.coerceIn(0L, 10000L)
            val cleanActor = cleanActorName(actorName)

            if (existingBillId.isNullOrBlank()) {
                val docRef = billsCol(uid).document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to trimmedName,
                    "amount" to amount,
                    "dueDay" to dueDay,
                    "paid" to paid,
                    "debtBalance" to debtBalance,
                    "debtType" to resolvedDebtType.name,
                    "apr" to clampedApr,
                    "autoUpdateDebt" to resolvedAutoUpdate,
                    "lastAutoUpdatedCycle" to "",
                    "sortOrder" to clampedOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) payload["updatedByName"] = cleanActor
                docRef.set(payload).await()
            } else {
                val docRef = billsCol(uid).document(existingBillId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "name" to trimmedName,
                    "amount" to amount,
                    "dueDay" to dueDay,
                    "paid" to paid,
                    "debtBalance" to debtBalance,
                    "debtType" to resolvedDebtType.name,
                    "apr" to clampedApr,
                    "autoUpdateDebt" to resolvedAutoUpdate,
                    "sortOrder" to clampedOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingBillId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun logDebtPayment(
        userId: String,
        bill: MonthlyBill,
        paymentAmount: Double,
        markBillPaid: Boolean,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/bills/${bill.id}"
        return try {
            val uid = requireLedgerUid(userId)
            require(bill.id.isNotBlank()) { "Bill ID must not be blank" }
            require(paymentAmount > 0.0 && paymentAmount <= 100_000_000.0) { "Payment must be positive" }
            val newBalance = (bill.debtBalance - paymentAmount).coerceAtLeast(0.0)
            val newDebtType = if (newBalance <= 0.004) DebtType.NONE else bill.resolvedDebtType
            val docRef = billsCol(uid).document(bill.id)
            val cleanActor = cleanActorName(actorName)

            if (markBillPaid && !bill.paid) {
                val updates = mutableMapOf<String, Any>(
                    "name" to bill.name,
                    "amount" to bill.amount,
                    "dueDay" to bill.dueDay,
                    "paid" to true,
                    "debtBalance" to newBalance,
                    "debtType" to newDebtType.name,
                    "sortOrder" to bill.sortOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                docRef.update(updates).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "debtBalance" to newBalance,
                    "debtType" to newDebtType.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBill(userId: String, billId: String): Result<Unit> {
        val path = "users/$userId/bills/$billId"
        return try {
            val uid = requireLedgerUid(userId)
            require(billId.isNotBlank()) { "Bill ID must not be blank" }
            billsCol(uid).document(billId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Pay Stream Mutations ---

    suspend fun savePayStream(
        userId: String,
        existingStreamId: String?,
        personName: String,
        payAmount: Double,
        frequency: PayFrequency,
        sortOrder: Long,
        actorName: String = ""
    ): Result<Unit> {
        val trimmedName = personName.trim()
        var path = "users/$userId/pay_streams/${existingStreamId ?: "new"}"
        return try {
            val uid = requireLedgerUid(userId)
            require(trimmedName.length in 1..60) { "Name must be between 1 and 60 characters" }
            require(payAmount in 0.0..100_000_000.0) { "Pay amount must be non-negative" }
            val clampedOrder = sortOrder.coerceIn(0L, 10000L)
            val cleanActor = cleanActorName(actorName)

            if (existingStreamId.isNullOrBlank()) {
                val docRef = payStreamsCol(uid).document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "personName" to trimmedName,
                    "payAmount" to payAmount,
                    "frequency" to frequency.name,
                    "sortOrder" to clampedOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) payload["updatedByName"] = cleanActor
                docRef.set(payload).await()
            } else {
                val docRef = payStreamsCol(uid).document(existingStreamId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "personName" to trimmedName,
                    "payAmount" to payAmount,
                    "frequency" to frequency.name,
                    "sortOrder" to clampedOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingStreamId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun deletePayStream(userId: String, streamId: String): Result<Unit> {
        val path = "users/$userId/pay_streams/$streamId"
        return try {
            val uid = requireLedgerUid(userId)
            require(streamId.isNotBlank()) { "Pay stream ID must not be blank" }
            payStreamsCol(uid).document(streamId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Itemized Monthly Extra Income Mutations ---

    suspend fun saveExtraIncome(
        userId: String,
        existingItemId: String?,
        title: String,
        amount: Double,
        sourceNote: String,
        sortOrder: Long,
        clearLegacyProfileExtra: Boolean = false,
        actorName: String = ""
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedNote = sourceNote.trim()
        var path = "users/$userId/extra_incomes/${existingItemId ?: "new"}"
        return try {
            val uid = requireLedgerUid(userId)
            require(trimmedTitle.length in 1..60) { "Title must be between 1 and 60 characters" }
            require(amount in 0.0..100_000_000.0) { "Amount must be non-negative" }
            require(trimmedNote.length <= 120) { "Source note must be 120 characters or fewer" }
            val clampedOrder = sortOrder.coerceIn(0L, 10000L)
            val cleanActor = cleanActorName(actorName)

            val batch = db.batch()
            if (existingItemId.isNullOrBlank()) {
                val docRef = extraIncomesCol(uid).document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to trimmedTitle,
                    "amount" to roundCurrency(amount),
                    "sourceNote" to trimmedNote,
                    "sortOrder" to clampedOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) payload["updatedByName"] = cleanActor
                batch.set(docRef, payload)
            } else {
                val docRef = extraIncomesCol(uid).document(existingItemId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "title" to trimmedTitle,
                    "amount" to roundCurrency(amount),
                    "sourceNote" to trimmedNote,
                    "sortOrder" to clampedOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                batch.update(docRef, updates)
            }

            if (clearLegacyProfileExtra) {
                batch.update(
                    profileDoc(uid),
                    mapOf(
                        "monthlyExtra" to 0.0,
                        "monthlyExtraDescription" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingItemId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun deleteExtraIncome(
        userId: String,
        itemId: String,
        alsoClearLegacyProfileExtra: Boolean = false
    ): Result<Unit> {
        val path = "users/$userId/extra_incomes/$itemId"
        return try {
            val uid = requireLedgerUid(userId)
            require(itemId.isNotBlank()) { "Extra income ID must not be blank" }
            val batch = db.batch()
            batch.delete(extraIncomesCol(uid).document(itemId))
            if (alsoClearLegacyProfileExtra) {
                batch.update(
                    profileDoc(uid),
                    mapOf(
                        "monthlyExtra" to 0.0,
                        "monthlyExtraDescription" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Savings Goals & Sinking Funds Mutations ---

    suspend fun saveSavingsGoal(
        userId: String,
        existingGoalId: String?,
        name: String,
        category: SavingsCategory,
        note: String,
        currentAmount: Double,
        targetAmount: Double,
        monthlyContribution: Double,
        sortOrder: Long,
        actorName: String = ""
    ): Result<Unit> {
        val trimmedName = name.trim()
        val trimmedNote = note.trim()
        var path = "users/$userId/savings_goals/${existingGoalId ?: "new"}"
        return try {
            val uid = requireLedgerUid(userId)
            require(trimmedName.length in 1..60) { "Goal name must be between 1 and 60 characters" }
            require(trimmedNote.length <= 120) { "Note must be 120 characters or fewer" }
            require(currentAmount in 0.0..100_000_000.0) { "Current saved amount must be non-negative" }
            require(targetAmount in 0.0..100_000_000.0) { "Target goal must be non-negative" }
            require(monthlyContribution in 0.0..100_000_000.0) { "Monthly plan must be non-negative" }
            val clampedOrder = sortOrder.coerceIn(0L, 10000L)
            val cleanActor = cleanActorName(actorName)

            if (existingGoalId.isNullOrBlank()) {
                val docRef = savingsGoalsCol(uid).document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to trimmedName,
                    "category" to category.name,
                    "note" to trimmedNote,
                    "currentAmount" to roundCurrency(currentAmount),
                    "targetAmount" to roundCurrency(targetAmount),
                    "monthlyContribution" to roundCurrency(monthlyContribution),
                    "sortOrder" to clampedOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) payload["updatedByName"] = cleanActor
                docRef.set(payload).await()
            } else {
                val docRef = savingsGoalsCol(uid).document(existingGoalId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "name" to trimmedName,
                    "category" to category.name,
                    "note" to trimmedNote,
                    "currentAmount" to roundCurrency(currentAmount),
                    "targetAmount" to roundCurrency(targetAmount),
                    "monthlyContribution" to roundCurrency(monthlyContribution),
                    "sortOrder" to clampedOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingGoalId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun adjustSavingsGoalAmount(
        userId: String,
        goal: SavingsGoal,
        deltaAmount: Double,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/savings_goals/${goal.id}"
        return try {
            val uid = requireLedgerUid(userId)
            require(goal.id.isNotBlank()) { "Goal ID must not be blank" }
            val nextAmount = roundCurrency((goal.currentAmount + deltaAmount).coerceIn(0.0, 100_000_000.0))
            val updates = mutableMapOf<String, Any>(
                "currentAmount" to nextAmount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanActor = cleanActorName(actorName)
            if (cleanActor.isNotBlank()) updates["updatedByName"] = cleanActor
            savingsGoalsCol(uid).document(goal.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> {
        val path = "users/$userId/savings_goals/$goalId"
        return try {
            val uid = requireLedgerUid(userId)
            require(goalId.isNotBlank()) { "Goal ID must not be blank" }
            savingsGoalsCol(uid).document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- New Month Snapshot Archive & Wipe ---

    suspend fun archiveAndWipeMonth(
        userId: String,
        summary: FinanceSummary,
        options: WipeMonthOptions,
        actorName: String = ""
    ): Result<Unit> {
        val path = "users/$userId/monthly_snapshots"
        return try {
            val uid = requireLedgerUid(userId)
            val cleanActor = cleanActorName(actorName)
            val label = options.monthLabel.trim().ifBlank { currentBillingCycleKey() }.take(40)
            val note = options.note.trim().take(200)
            val cycleKey = currentBillingCycleKey().take(16)

            val billsRecap = summary.bills
                .joinToString(" • ") { b ->
                    val status = if (b.paid) "Paid" else "To Go"
                    "${b.name} ${formatUsdCompact(b.amount)} ($status)"
                }
                .take(1500)

            val extraRecap = if (summary.extraIncomes.isNotEmpty()) {
                summary.extraIncomes
                    .joinToString(" • ") { e -> "${e.title} ${formatUsdCompact(e.amount)}" }
                    .take(600)
            } else if (summary.monthlyExtra > 0.004) {
                val desc = summary.monthlyExtraDescription.ifBlank { "Monthly Extra" }
                "$desc ${formatUsdCompact(summary.monthlyExtra)}".take(600)
            } else {
                ""
            }

            val batch = db.batch()

            // 1. Save full immutable monthly snapshot to log if enabled
            if (options.saveSnapshot) {
                val snapRef = monthlySnapshotsCol(uid).document()
                val snapPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "monthLabel" to label,
                    "cycleKey" to cycleKey,
                    "bankBalance" to roundCurrency(summary.profile.bankBalance),
                    "expectedInflow" to roundCurrency(summary.netExpectedInflow),
                    "calcExtra" to roundCurrency(summary.profile.calcExtra),
                    "dailyPayDeduction" to roundCurrency(summary.dailyPayTotalDeduction),
                    "leftForMonth" to roundCurrency(summary.currentCalcLeft),
                    "combinedIncome" to roundCurrency(summary.combinedMonthlyIncome),
                    "extraIncomeTotal" to roundCurrency(summary.monthlyExtra),
                    "totalBills" to roundCurrency(summary.totalMonthlyBills),
                    "billsPaidTotal" to roundCurrency(summary.billsPaidTotal),
                    "billsToGoTotal" to roundCurrency(summary.billsToGoTotal),
                    "paidBillCount" to summary.paidCount.toLong().coerceIn(0L, 10000L),
                    "totalBillCount" to summary.totalBillCount.toLong().coerceIn(0L, 10000L),
                    "monthlyNetDiff" to roundCurrency(summary.monthlyDiff),
                    "totalDebt" to roundCurrency(summary.totalDebt),
                    "totalSavings" to roundCurrency(summary.totalSavingsCurrent),
                    "note" to note,
                    "billsSummary" to billsRecap,
                    "extraIncomeSummary" to extraRecap,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) snapPayload["updatedByName"] = cleanActor
                batch.set(snapRef, snapPayload)
            }

            // 2. Wipe bills paid status if selected
            if (options.resetBillsUnpaid) {
                summary.bills
                    .filter { it.paid && it.id.isNotBlank() }
                    .forEach { bill ->
                        val billUpdates = mutableMapOf<String, Any>(
                            "paid" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (cleanActor.isNotBlank()) billUpdates["updatedByName"] = cleanActor
                        batch.update(billsCol(uid).document(bill.id), billUpdates)
                    }
            }

            // 3. Wipe profile monthly fields (DailyPay, Expected/Calc Extra, optional Bank)
            val profileUpdates = mutableMapOf<String, Any>()
            if (options.clearDailyPay) {
                profileUpdates["dailyPayAdvanceTotal"] = 0.0
                profileUpdates["dailyPayFeesTotal"] = 0.0
                profileUpdates["dailyPayTransferCount"] = 0L
            }
            if (options.resetExpectedAndExtra) {
                profileUpdates["expectedInflow"] = 0.0
                profileUpdates["calcExtra"] = 0.0
            }
            if (options.resetBankBalance) {
                profileUpdates["bankBalance"] = 0.0
            }
            if (options.clearExtraIncomes) {
                profileUpdates["monthlyExtra"] = 0.0
                profileUpdates["monthlyExtraDescription"] = ""
                summary.extraIncomes
                    .filter { it.id.isNotBlank() }
                    .forEach { extra ->
                        batch.delete(extraIncomesCol(uid).document(extra.id))
                    }
            }
            if (options.clearDailySpends) {
                summary.dailySpends
                    .filter { it.id.isNotBlank() }
                    .forEach { spend ->
                        batch.delete(dailySpendsCol(uid).document(spend.id))
                    }
            }
            if (profileUpdates.isNotEmpty()) {
                if (cleanActor.isNotBlank()) {
                    profileUpdates["updatedByName"] = cleanActor
                    profileUpdates["lastActionSummary"] = "Started new month ($label)".take(120)
                }
                profileUpdates["updatedAt"] = FieldValue.serverTimestamp()
                batch.update(profileDoc(uid), profileUpdates)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMonthlySnapshot(userId: String, snapshotId: String): Result<Unit> {
        val path = "users/$userId/monthly_snapshots/$snapshotId"
        return try {
            val uid = requireLedgerUid(userId)
            require(snapshotId.isNotBlank()) { "Snapshot ID must not be blank" }
            monthlySnapshotsCol(uid).document(snapshotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Daily Spending Log (Impulse vs Necessity) Mutations ---

    suspend fun saveDailySpend(
        userId: String,
        existingSpendId: String?,
        amount: Double,
        itemName: String,
        importance: SpendImportance,
        spendDate: String,
        deductFromDailySafe: Boolean,
        actorUid: String = "",
        actorName: String = ""
    ): Result<Unit> {
        val trimmedItem = itemName.trim()
        val cleanDate = spendDate.trim().ifBlank { currentDateKey() }
        var path = "users/$userId/daily_spends/${existingSpendId ?: "new"}"
        return try {
            val signedInUid = requireSignedInUid()
            val uid = requireLedgerUid(userId)
            require(amount > 0.0 && amount <= 100_000_000.0) { "Spending amount must be greater than $0" }
            require(trimmedItem.length in 1..80) { "Item description must be between 1 and 80 characters" }
            require(DATE_KEY_REGEX.matches(cleanDate)) { "Spend date must use YYYY-MM-DD format" }

            val roundedAmount = roundCurrency(amount)
            require(roundedAmount > 0.0) { "Spending amount must be at least $0.01" }
            val cleanActor = cleanActorName(actorName)
            val resolvedActorUid = actorUid.ifBlank { signedInUid }.take(128)

            if (existingSpendId.isNullOrBlank()) {
                val docRef = dailySpendsCol(uid).document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "amount" to roundedAmount,
                    "itemName" to trimmedItem,
                    "importance" to importance.name,
                    "spendDate" to cleanDate,
                    "deductFromDailySafe" to deductFromDailySafe,
                    "loggedByUid" to resolvedActorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) {
                    payload["loggedByName"] = cleanActor
                    payload["updatedByName"] = cleanActor
                }
                docRef.set(payload).await()
            } else {
                val docRef = dailySpendsCol(uid).document(existingSpendId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "amount" to roundedAmount,
                    "itemName" to trimmedItem,
                    "importance" to importance.name,
                    "spendDate" to cleanDate,
                    "deductFromDailySafe" to deductFromDailySafe,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanActor.isNotBlank()) {
                    updates["updatedByName"] = cleanActor
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingSpendId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun deleteDailySpend(userId: String, spendId: String): Result<Unit> {
        val path = "users/$userId/daily_spends/$spendId"
        return try {
            val uid = requireLedgerUid(userId)
            require(spendId.isNotBlank()) { "Spend ID must not be blank" }
            dailySpendsCol(uid).document(spendId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun formatUsdCompact(amount: Double): String =
        String.format(java.util.Locale.US, "$%,.2f", amount)

    private companion object {
        val DATE_KEY_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        val INVITE_CODE_REGEX = Regex("^[A-Z2-9]{6}$")
        const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        const val INVITE_TTL_MILLIS = 48L * 60L * 60L * 1000L
        val secureRandom = SecureRandom()
    }
}
