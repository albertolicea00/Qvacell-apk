package com.qvacell.app.service

import android.content.Context
import androidx.room.withTransaction
import com.qvacell.app.data.QvacellDatabase
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceAnchor
import com.qvacell.app.model.SourceKind
import com.qvacell.app.parsing.ParseResult
import com.qvacell.app.parsing.ParsedDashboardValue
import com.qvacell.app.parsing.SmsParsers
import com.qvacell.app.parsing.UssdParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Reconciliation rule: a real (USSD/SMS-confirmed) value always wins over an estimate, regardless
 * of which is newer — estimates only fill a field that has no real value at all yet. This is a
 * deliberate simplification of "most-recent-wins across both": since estimates are heuristic
 * (call-log/SMS-log deltas), a confirmed reading should never be silently displaced by a guess.
 *
 * [database] is overridable so tests can pass an in-memory Room instance instead of the real
 * disk-backed singleton.
 */
class DashboardDataRepository(
    context: Context,
    private val database: QvacellDatabase = QvacellDatabase.get(context)
) {
    private val valueDao = database.dashboardValueSnapshotDao()
    private val anchorDao = database.sourceAnchorDao()

    fun observeCurrentValues(subscriptionId: Int? = null): Flow<Map<String, DashboardValueSnapshot>> =
        (subscriptionId?.let { valueDao.observeForSubscription("sim:$it:") }
            ?: valueDao.observeAll()).map(::reconcileDashboardReadings)
            .flowOn(Dispatchers.Default)

    fun observeHistory(fieldType: String): Flow<List<DashboardValueSnapshot>> =
        valueDao.observeHistory(fieldType)

    suspend fun getCurrentValues(subscriptionId: Int? = null): Map<String, DashboardValueSnapshot> =
        reconcileDashboardReadings(subscriptionId?.let { valueDao.getForSubscription("sim:$it:") }
            ?: valueDao.getAll())

    fun observeAnchors(): Flow<List<SourceAnchor>> = anchorDao.observeAll()

    suspend fun latestConfirmedAnchorTimestamp(): Long? = anchorDao.latestSuccessfulParseAt()

    /** Remove captured values, estimates, and retained raw-response anchors for all SIMs. */
    suspend fun clearCollectedData() {
        database.withTransaction {
            valueDao.deleteAll()
            anchorDao.deleteAll()
        }
    }

    suspend fun recordUssdParse(
        codeId: String,
        rawText: String,
        capturedAt: Long = System.currentTimeMillis(),
        subscriptionId: Int? = null
    ): Boolean {
        val signalId = if (subscriptionId == null) "ussd:$codeId" else "sim:$subscriptionId:ussd:$codeId"
        val result = UssdParsers.forCode(codeId).parse(rawText)
        return database.withTransaction {
            upsertAnchorSeen(signalId, "USSD", rawText, capturedAt)
            if (result is ParseResult.Success) {
                result.value.forEach { valueDao.insert(it.toSnapshot(signalId, SourceKind.USSD_REAL, capturedAt)) }
                upsertAnchorParsed(signalId, "USSD", rawText, capturedAt)
            }
            result is ParseResult.Success
        }
    }

    /** [messageTimestamp] MUST be the SMS's own timestamp (e.g. Telephony.Sms.DATE), never
     *  wall-clock "now" — a historical backfill import would otherwise collapse all history onto
     *  the import date, and freshness/reconciliation comparisons would be wrong. */
    suspend fun recordSmsBody(sender: String, rawBody: String, messageTimestamp: Long, subscriptionId: Int) {
        if (subscriptionId < 0 || messageTimestamp <= 0) return
        val values = SmsParsers.parse(sender, rawBody)
        val first = values.firstOrNull() ?: return
        val signal = "sim:$subscriptionId:sms:${first.fieldType}"
        database.withTransaction {
            if (valueDao.hasReading(signal, messageTimestamp)) return@withTransaction
            values.forEach { valueDao.insert(it.toSnapshot(signal, SourceKind.SMS_REAL, messageTimestamp)) }
            if ((anchorDao.get(signal)?.lastSeenAt ?: 0) < messageTimestamp) {
                // Keep the sender only. Transfer notices can contain other people's phone numbers.
                upsertAnchorSeen(signal, "SMS", sender, messageTimestamp)
                upsertAnchorParsed(signal, "SMS", sender, messageTimestamp)
            }
        }
    }

    /** Distinct write path from [recordUssdParse]/[recordSmsBody] — an estimate can never be
     *  mistaken for a confirmed reading by a caller. */
    suspend fun recordEstimate(values: List<ParsedDashboardValue>, estimatedAt: Long) {
        values.forEach { valueDao.insert(it.toSnapshot("estimation-engine", SourceKind.ESTIMATED, estimatedAt)) }
    }

    private suspend fun upsertAnchorSeen(signalId: String, kind: String, rawText: String, seenAt: Long) {
        val existing = anchorDao.get(signalId)
        anchorDao.upsert(
            SourceAnchor(
                signalId = signalId,
                signalKind = kind,
                lastSeenAt = seenAt,
                lastSeenRawText = rawText,
                lastSuccessfulParseAt = existing?.lastSuccessfulParseAt,
                lastSuccessfulRawText = existing?.lastSuccessfulRawText
            )
        )
    }

    private suspend fun upsertAnchorParsed(signalId: String, kind: String, rawText: String, parsedAt: Long) {
        val existing = anchorDao.get(signalId)
        anchorDao.upsert(
            SourceAnchor(
                signalId = signalId,
                signalKind = kind,
                lastSeenAt = existing?.lastSeenAt ?: parsedAt,
                lastSeenRawText = existing?.lastSeenRawText ?: rawText,
                lastSuccessfulParseAt = parsedAt,
                lastSuccessfulRawText = rawText
            )
        )
    }

    private fun ParsedDashboardValue.toSnapshot(sourceSignalId: String, sourceKind: String, capturedAt: Long) =
        DashboardValueSnapshot(
            fieldType = fieldType,
            numericValue = numericValue,
            textValue = textValue,
            dateValue = dateValue,
            unit = unit,
            capturedAt = capturedAt,
            sourceSignalId = sourceSignalId,
            sourceKind = sourceKind
        )
}
