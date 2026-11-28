package com.example

import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.BackupExportManager
import com.example.data.repository.BackupSnapshot
import com.example.domain.model.FinanceFormatter
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ExampleUnitTest {

    @Test
    fun `csv and excel exports neutralize spreadsheet formula injection`() {
        val category = CategoryEntity(
            id = 1L,
            name = "=HYPERLINK(\"http://evil.example\")",
            hexColor = "#15803D",
            defaultType = TransactionType.EXPENSE
        )
        val tx = TransactionEntity(
            id = 10L,
            date = FinanceFormatter.dateToMillis(2026, 9, 1),
            description = "+1+1",
            categoryId = 1L,
            type = TransactionType.EXPENSE,
            amount = 500.0,
            notes = "@SUM(A1:A2)",
            month = "Sep",
            year = 2026
        )
        val goal = SavingsGoalEntity(
            id = 3L,
            title = "-2+3",
            targetAmount = 10000.0,
            savedAmount = 2500.0,
            targetDate = FinanceFormatter.dateToMillis(2026, 12, 31)
        )
        val snapshot = BackupSnapshot(
            categories = listOf(category),
            transactions = listOf(tx),
            budgets = emptyList(),
            goals = listOf(goal)
        )

        val csv = BackupExportManager.generateCsv(snapshot)
        assertTrue(csv.contains("'+1+1"))
        assertTrue(csv.contains("'=HYPERLINK("))
        assertTrue(csv.contains("'@SUM(A1:A2)"))
        assertFalse(csv.contains(",+1+1,"))

        val excel = BackupExportManager.generateExcelSpreadsheetXml(snapshot)
        assertTrue(excel.contains("<Data ss:Type=\"String\">&apos;+1+1</Data>"))
        assertTrue(excel.contains("<Data ss:Type=\"String\">&apos;-2+3</Data>"))
        assertTrue(excel.contains("<Data ss:Type=\"Number\">500.0</Data>"))
    }

    @Test
    fun `utc date picker midnight converts to local calendar day without previous-month shift`() {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.SEPTEMBER, 1, 0, 0, 0)
        }
        val pstZone = TimeZone.getTimeZone("America/Los_Angeles")
        val normalizedLocal = FinanceFormatter.utcDatePickerMillisToLocalNoon(
            utcMillis = utcCal.timeInMillis,
            localTimeZone = pstZone
        )
        val verifyCal = Calendar.getInstance(pstZone).apply { timeInMillis = normalizedLocal }
        assertEquals(2026, verifyCal.get(Calendar.YEAR))
        assertEquals(Calendar.SEPTEMBER, verifyCal.get(Calendar.MONTH))
        assertEquals(1, verifyCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `formatter guards against infinite and NaN numbers`() {
        assertEquals("Rs 0.00", FinanceFormatter.formatLkr(Double.POSITIVE_INFINITY))
        assertEquals("Rs 0.00", FinanceFormatter.formatLkr(Double.NaN))
        assertEquals("0.0%", FinanceFormatter.formatPercent(Double.NaN))
    }

    @Test
    fun `spreadsheet cell sanitizer neutralizes leading formula prefixes`() {
        assertEquals("'=1+1", BackupExportManager.sanitizeSpreadsheetCell("=1+1"))
        assertEquals("'+cmd", BackupExportManager.sanitizeSpreadsheetCell("+cmd"))
        assertEquals("'-2+3", BackupExportManager.sanitizeSpreadsheetCell("-2+3"))
        assertEquals("'@SUM(A1)", BackupExportManager.sanitizeSpreadsheetCell("@SUM(A1)"))
        assertEquals("' =1+1", BackupExportManager.sanitizeSpreadsheetCell(" =1+1"))
        assertEquals("Monthly Salary", BackupExportManager.sanitizeSpreadsheetCell("Monthly Salary"))
    }
}
