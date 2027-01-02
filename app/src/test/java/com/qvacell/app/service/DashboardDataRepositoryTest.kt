package com.qvacell.app.service

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.qvacell.app.data.FieldTypes
import com.qvacell.app.data.QvacellDatabase
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceAnchor
import com.qvacell.app.model.SourceKind
import com.qvacell.app.parsing.ParsedDashboardValue
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DashboardDataRepositoryTest {
    private lateinit var db: QvacellDatabase
    private lateinit var repository: DashboardDataRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, QvacellDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DashboardDataRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `an estimate fills a field that has no real value yet`() = runTest {
        repository.recordEstimate(
            listOf(ParsedDashboardValue(fieldType = "calls_made_estimate", numericValue = 3.0)),
            estimatedAt = 1000L
        )

        repository.observeCurrentValues().test {
            val values = awaitItem()
            assertEquals(3.0, values["calls_made_estimate"]?.numericValue)
        }
    }

    @Test
    fun `a real value always wins over an estimate, even an older real over a newer estimate`() = runTest {
        db.dashboardValueSnapshotDao().insert(
            DashboardValueSnapshot(
                fieldType = "main_balance", numericValue = 99.0, capturedAt = 1000L,
                sourceSignalId = "ussd:main-balance", sourceKind = SourceKind.USSD_REAL
            )
        )
        repository.recordEstimate(
            listOf(ParsedDashboardValue(fieldType = "main_balance", numericValue = 1.0)),
            estimatedAt = 9000L // newer than the real snapshot, but must not win
        )

        repository.observeCurrentValues().test {
            val values = awaitItem()
            assertEquals(99.0, values["main_balance"]?.numericValue)
        }
    }

    @Test
    fun `recordUssdParse against a stub parser advances the seen anchor but not the parsed anchor`() = runTest {
        repository.recordUssdParse("main-balance", "raw ussd text", capturedAt = 4000L)

        lateinit var anchor: List<SourceAnchor>
        repository.observeAnchors().test {
            anchor = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        val mainBalanceAnchor = anchor.single { it.signalId == "ussd:main-balance" }
        assertEquals(4000L, mainBalanceAnchor.lastSeenAt)
        assertNull(mainBalanceAnchor.lastSuccessfulParseAt)
    }

    @Test
    fun `dashboard values stay on their own subscription`() = runTest {
        val response = "Saldo: 23.50 CUP"
        assertEquals(true, repository.recordUssdParse("main-balance", response, capturedAt = 1000L, subscriptionId = 41))
        assertEquals(true, repository.recordUssdParse("main-balance", "Saldo: 80 CUP", capturedAt = 2000L, subscriptionId = 42))

        assertEquals(23.5, repository.getCurrentValues(41)["main_balance"]?.numericValue)
        assertEquals(80.0, repository.getCurrentValues(42)["main_balance"]?.numericValue)
        assertEquals(80.0, repository.getCurrentValues()["main_balance"]?.numericValue)
    }

    @Test
    fun `individual card replies update the open dashboard for the queried SIM`() = runTest {
        val replies = listOf(
            Triple("main-balance", "Saldo: 23.50 CUP", FieldTypes.MAIN_BALANCE),
            Triple(
                "national-recharge-limit",
                "Ud puede recargar un monto de 360,00CUP en un plazo de 30 dias",
                FieldTypes.NATIONAL_RECHARGE_LIMIT_AMOUNT
            ),
            Triple("data-plan", "Tarifa: No activa. Datos: 4.03 GB validos 21 dias.", FieldTypes.DATA_DATOS_MB),
            Triple("voice-balance", "Usted dispone de 00:45:00 MIN NAC validos por 19 dias", FieldTypes.VOICE_MINUTES_REMAINING),
            Triple("sms-balance", "Usted dispone de 57 SMS validos por 19 dias", FieldTypes.SMS_COUNT_REMAINING),
            Triple("bonus-usd-plans", "Datos.cu: 287 MB vence 31-10-26.", FieldTypes.BONUS_DATOS_CU_MB)
        )

        repository.observeCurrentValues(41).test {
            assertEquals(emptyMap<String, DashboardValueSnapshot>(), awaitItem())
            replies.forEachIndexed { index, (codeId, response, fieldType) ->
                val timestamp = 1000L + index
                assertEquals(true, repository.recordUssdParse(codeId, response, timestamp, subscriptionId = 41))
                val reading = awaitItem().getValue(fieldType)
                assertEquals("sim:41:ussd:$codeId", reading.sourceSignalId)
                assertEquals(timestamp, reading.capturedAt)
            }
            assertEquals(emptyMap<String, DashboardValueSnapshot>(), repository.getCurrentValues(42))
        }
    }

    @Test
    fun `balance without packages clears previous allowances for that SIM and keeps their history`() = runTest {
        val withPackages = "Saldo: 30 CUP. Datos: 4 GB. Voz: 00:45:00. SMS: 57."
        repository.recordUssdParse("main-balance", withPackages, capturedAt = 1000L, subscriptionId = 41)
        repository.recordUssdParse("main-balance", withPackages, capturedAt = 1000L, subscriptionId = 42)
        repository.recordUssdParse(
            "voice-balance", "Usted dispone de 00:45:00 MIN NAC validos por 19 dias",
            capturedAt = 2000L, subscriptionId = 41
        )
        val noPackages = "Saldo: 30 CUP. Linea activa hasta 13-08-27 vence 09-02-28."
        repository.recordUssdParse("main-balance", noPackages, capturedAt = 3000L, subscriptionId = 41)

        repository.observeCurrentValues(41).test {
            val values = awaitItem()
            assertEquals(30.0, values[FieldTypes.MAIN_BALANCE]?.numericValue)
            assertNull(values[FieldTypes.DATA_DATOS_MB])
            assertNull(values[FieldTypes.VOICE_MINUTES_REMAINING])
            assertNull(values[FieldTypes.VOICE_DAYS_REMAINING])
            assertNull(values[FieldTypes.SMS_COUNT_REMAINING])

            repository.recordUssdParse(
                "main-balance", "Saldo: 30 CUP. Voz: 00:15:00.",
                capturedAt = 4000L, subscriptionId = 41
            )
            val renewed = awaitItem()
            assertEquals(15.0, renewed[FieldTypes.VOICE_MINUTES_REMAINING]?.numericValue)
            assertNull(renewed[FieldTypes.VOICE_DAYS_REMAINING])
        }
        assertEquals(4096.0, repository.getCurrentValues(42)[FieldTypes.DATA_DATOS_MB]?.numericValue)
        repository.observeHistory(FieldTypes.VOICE_DAYS_REMAINING).test {
            assertEquals(19.0, awaitItem().single().numericValue)
        }
    }

    @Test
    fun `dedicated replies remove missing or inactive packages but a failed reply preserves them`() = runTest {
        suspend fun save(code: String, raw: String, at: Long) =
            repository.recordUssdParse(code, raw, capturedAt = at, subscriptionId = 41)

        save("main-balance", "Saldo: 30 CUP. Datos: 4 GB. Voz: 00:45:00. SMS: 57.", 1000L)
        save("data-plan", "Tarifa: No activa. Datos: 4 GB validos 21 dias. toDus: 80 MB validos 3 dias.", 2000L)
        save("bonus-usd-plans", "Datos.cu: 300 MB vence 29-10-26.", 2000L)
        assertEquals(false, save("data-plan", "Servicio no disponible", 3000L))
        assertEquals(4096.0, repository.getCurrentValues(41)[FieldTypes.DATA_DATOS_MB]?.numericValue)

        save("voice-balance", "Usted debe adquirir un plan de minutos", 4000L)
        save("sms-balance", "Usted debe adquirir un plan de SMS", 4000L)
        save("bonus-usd-plans", "Usted no dispone de bonos activos.", 4000L)
        save("data-plan", "Tarifa: No activa. Datos: 4 GB no activos. Diaria: 195 MB validos 24 horas.", 4000L)

        val values = repository.getCurrentValues(41)
        assertNull(values[FieldTypes.VOICE_MINUTES_REMAINING])
        assertNull(values[FieldTypes.SMS_COUNT_REMAINING])
        assertNull(values[FieldTypes.BONUS_DATOS_CU_MB])
        assertNull(values[FieldTypes.DATA_DATOS_MB])
        assertNull(values[FieldTypes.DATA_DATOS_DAYS])
        assertNull(values[FieldTypes.DATA_TODUS_MB])
        assertEquals(195.0, values[FieldTypes.DATA_DIARIA_MB]?.numericValue)

        save("data-plan", "Tarifa: No activa. Ud debe adquirir una oferta.", 5000L)
        assertNull(repository.getCurrentValues(41)[FieldTypes.DATA_DIARIA_MB])
    }

    @Test
    fun `clearCollectedData removes values estimates and raw response anchors`() = runTest {
        assertEquals(true, repository.recordUssdParse("main-balance", "Saldo: 23.50 CUP", subscriptionId = 41))
        repository.recordEstimate(
            listOf(ParsedDashboardValue(fieldType = "calls_made_estimate", numericValue = 3.0)),
            estimatedAt = 2000L
        )
        assertEquals(2, repository.getCurrentValues().size)

        repository.clearCollectedData()

        assertEquals(0, repository.getCurrentValues().size)
        repository.observeAnchors().test {
            assertEquals(emptyList<SourceAnchor>(), awaitItem())
        }
    }

    @Test
    fun `unrecognized corporate response does not count as parsed`() = runTest {
        assertEquals(false, repository.recordUssdParse("corp-balance", "respuesta pendiente", subscriptionId = 41))
        assertEquals(null, repository.getCurrentValues(41)["main_balance"])
    }

    @Test
    fun `recordSmsBody uses the message's own timestamp, not wall-clock now`() = runTest {
        repository.recordSmsBody("12345", "cualquier cuerpo de SMS", messageTimestamp = 123L, subscriptionId = 1)

        repository.observeCurrentValues().test {
            val values = awaitItem()
            assertEquals(0, values.size)
        }
    }

    @Test fun smsBackfillIsIdempotentAndScoped() = runTest {
        repeat(2) {
            repository.recordSmsBody("Cubacel", "Saldo actual 5.00 CUP", 300L, 1)
            repository.recordSmsBody("ETECSA", "Saldo actual 12 CUP", 100L, 1)
        }
        assertEquals(2, db.dashboardValueSnapshotDao().getAll().size)
        assertEquals(300L, repository.getCurrentValues(1)[FieldTypes.MAIN_BALANCE]?.capturedAt)
        assertNull(repository.getCurrentValues(2)[FieldTypes.MAIN_BALANCE])
    }

    @Test fun olderImportCannotReplaceUssdAndNewSmsPreservesPackages() = runTest {
        val reply = "Saldo: 80 CUP. Datos: 57.50 MB. Voz: 00:45:00. SMS: 57"
        repository.recordUssdParse("main-balance", reply, capturedAt = 200L, subscriptionId = 2)
        repository.recordSmsBody("Cubacel", "Saldo actual 25 CUP", 100L, 2)
        assertEquals(80.0, repository.getCurrentValues(2)[FieldTypes.MAIN_BALANCE]?.numericValue)
        repository.recordSmsBody("ETECSA", "Saldo actual 9.05 CUP", 300L, 2)
        val updated = repository.getCurrentValues(2)
        assertEquals(9.05, updated[FieldTypes.MAIN_BALANCE]?.numericValue)
        assertEquals(SourceKind.SMS_REAL, updated[FieldTypes.MAIN_BALANCE]?.sourceKind)
        assertEquals(57.0, updated[FieldTypes.SMS_COUNT_REMAINING]?.numericValue)
        assertEquals(57.5, updated[FieldTypes.DATA_DATOS_MB]?.numericValue)
        assertEquals("00:45:00", updated[FieldTypes.VOICE_MINUTES_REMAINING]?.textValue)
    }
}
