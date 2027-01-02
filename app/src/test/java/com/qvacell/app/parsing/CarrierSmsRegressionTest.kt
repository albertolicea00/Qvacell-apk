package com.qvacell.app.parsing

import com.qvacell.app.data.FieldTypes
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Sanitized Android examples. Each row is an independent expectation, including ignored SMS. */
@RunWith(Parameterized::class)
class CarrierSmsRegressionTest(
    private val sender: String,
    private val body: String,
    private val expected: String
) {
    @Test fun exactFieldsAmountsUnitsAndDates() {
        val actual = SmsParsers.parse(sender, body).map { value ->
            val zone = if (value.fieldType == FieldTypes.DATA_EXPIRY_SMS) ZoneOffset.UTC else ZoneId.systemDefault()
            val date = value.dateValue?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            val rendered = listOfNotNull(value.numericValue, value.textValue, date, value.unit).joinToString(" ")
            value.fieldType + "=" + rendered
        }
        val fields = if (expected == "-") emptyList() else expected.split('|')
        assertEquals(body, fields.sorted(), actual.sorted())
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index} {0}")
        fun examples(): List<Array<String>> {
            val resource = checkNotNull(CarrierSmsRegressionTest::class.java.getResourceAsStream("/carrier-sms.tsv"))
            val rows = resource.bufferedReader().use { it.readLines() }.drop(1)
            require(rows.size >= 65)
            return rows.map { it.split('\t').toTypedArray() }
        }
    }
}
