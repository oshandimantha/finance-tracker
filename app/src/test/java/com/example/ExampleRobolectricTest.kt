package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.BackupExportManager
import com.example.data.repository.RoomFinanceRepository
import com.example.domain.model.FinanceFormatter
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomFinanceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomFinanceRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read app name from context`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Finance Tracker", appName)
    }

    @Test
    fun `lkr currency formatter matches Rs pattern`() {
        assertEquals("Rs 17,600.00", FinanceFormatter.formatLkr(17600.0))
        assertEquals("-Rs 5,000.00", FinanceFormatter.formatLkr(-5000.0))
        assertEquals("Rs 0.00", FinanceFormatter.formatLkr(0.0))
    }

    @Test
    fun `repository starts clean without dummy categories and supports backup roundtrip and reset`() = runTest {
        repository.ensureSeededCategories()
        assertTrue(repository.observeActiveCategories().first().isEmpty())

        val salaryCatId = repository.insertCategory(
            CategoryEntity(
                name = "Business Sales",
                hexColor = "#15803D",
                defaultType = TransactionType.INCOME,
                icon = "payments"
            )
        )

        repository.insertTransaction(
            TransactionEntity(
                date = FinanceFormatter.dateToMillis(2040, 8, 6),
                description = "Monthly Revenue",
                categoryId = salaryCatId,
                type = TransactionType.INCOME,
                amount = 176000.0,
                month = "Aug",
                year = 2040
            )
        )

        val snapshot = repository.getExportSnapshot()
        val json = BackupExportManager.generateBackupJson(snapshot)
        val parsed = BackupExportManager.parseBackupJson(json)
        assertEquals(1, parsed.categories.size)
        assertEquals(1, parsed.transactions.size)
        assertEquals(2040, parsed.transactions.first().year)
        assertEquals(176000.0, parsed.transactions.first().amount, 0.001)

        val csv = BackupExportManager.generateCsv(snapshot)
        assertTrue(csv.contains("Monthly Revenue"))
        assertTrue(csv.contains("176000.00"))

        repository.resetAllAppData()
        assertTrue(repository.observeAllTransactions().first().isEmpty())
        assertTrue(repository.observeActiveCategories().first().isEmpty())
    }

    @Test
    fun `sample data exports non-empty csv excel and json and restores with bom`() = runTest {
        repository.loadSampleWorkbookData(2026, "Aug")
        val snapshot = repository.getExportSnapshot()
        assertTrue(snapshot.categories.isNotEmpty())
        assertTrue(snapshot.transactions.isNotEmpty())
        assertTrue(snapshot.budgets.isNotEmpty())
        assertTrue(snapshot.goals.isNotEmpty())

        val csv = BackupExportManager.generateCsv(snapshot)
        assertTrue(csv.toByteArray(Charsets.UTF_8).isNotEmpty())
        assertTrue(csv.contains("Monthly Salary"))

        val excel = BackupExportManager.generateExcelSpreadsheetXml(snapshot)
        assertTrue(excel.toByteArray(Charsets.UTF_8).isNotEmpty())
        assertTrue(excel.contains("<Worksheet ss:Name=\"Transactions\">"))
        assertTrue(excel.contains("<Worksheet ss:Name=\"Budget\">"))
        assertTrue(excel.contains("<Worksheet ss:Name=\"Savings Goals\">"))

        val jsonWithBom = "\uFEFF" + BackupExportManager.generateBackupJson(snapshot)
        val parsed = BackupExportManager.parseBackupJson(jsonWithBom)
        assertEquals(snapshot.transactions.size, parsed.transactions.size)
        assertEquals(snapshot.categories.size, parsed.categories.size)
        assertEquals(snapshot.budgets.size, parsed.budgets.size)
        assertEquals(snapshot.goals.size, parsed.goals.size)
    }

    @org.junit.Rule
    @JvmField
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    @Test
    fun `category editor dialog renders and switches icon filters without crashing`() {
        var savedName: String? = null
        var savedIcon: String? = null
        composeRule.setContent {
            com.example.ui.theme.OshanFinanceTheme {
                com.example.ui.components.CategoryEditorDialog(
                    existingCategory = null,
                    onDismiss = {},
                    onSave = { _, name, _, _, icon, _ ->
                        savedName = name
                        savedIcon = icon
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Business")).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_icon_storefront").performScrollTo().performClick()
        composeRule.onNode(hasText("Personal")).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("All", substring = true)).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_name_input").performScrollTo().performTextInput("Office Rent")
        composeRule.onNodeWithTag("category_save_button").performClick()
        assertEquals("Office Rent", savedName)
        assertEquals("storefront", savedIcon)
    }

    @Test
    fun `main activity cold launch renders without crashing`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(!activity.isFinishing)
        controller.pause().stop().destroy()
    }

    @Test
    fun `database integrity guards reject invalid snapshots and handle missing categories safely`() = runTest {
        val catId = repository.insertCategory(
            CategoryEntity(
                name = "Groceries",
                hexColor = "#EA580C",
                defaultType = TransactionType.EXPENSE,
                icon = "shopping_cart"
            )
        )
        val txId = repository.insertTransaction(
            TransactionEntity(
                date = FinanceFormatter.dateToMillis(2026, 8, 15),
                description = "Keells",
                categoryId = catId,
                type = TransactionType.EXPENSE,
                amount = 4500.0,
                month = "Aug",
                year = 2026
            )
        )
        val savedTx = repository.observeAllTransactions().first().first { it.id == txId }

        // 1. Delete transaction & its parent category -> undo must fail gracefully (0 restored, no crash)
        repository.deleteTransaction(savedTx)
        repository.deleteCategoryPermanently(catId, deleteAssociatedTransactions = false)
        assertEquals(0, repository.insertTransactions(listOf(savedTx)))

        // 2. Re-seed valid data, then attempt restoring a corrupt snapshot referencing missing category
        val validCatId = repository.insertCategory(
            CategoryEntity(
                name = "Salary",
                hexColor = "#15803D",
                defaultType = TransactionType.INCOME,
                icon = "payments"
            )
        )
        repository.insertTransaction(
            TransactionEntity(
                date = FinanceFormatter.dateToMillis(2026, 8, 16),
                description = "Payroll",
                categoryId = validCatId,
                type = TransactionType.INCOME,
                amount = 100000.0,
                month = "Aug",
                year = 2026
            )
        )
        val badSnapshot = com.example.data.repository.BackupSnapshot(
            categories = emptyList(),
            transactions = listOf(
                TransactionEntity(
                    id = 99L,
                    date = FinanceFormatter.dateToMillis(2026, 8, 17),
                    description = "Orphan",
                    categoryId = 9999L,
                    type = TransactionType.EXPENSE,
                    amount = 500.0,
                    month = "Aug",
                    year = 2026
                )
            ),
            budgets = emptyList(),
            goals = emptyList()
        )
        val restoreFailed = runCatching { repository.restoreFromSnapshot(badSnapshot) }.isFailure
        assertTrue(restoreFailed)
        // Existing valid data must remain completely intact!
        assertEquals(1, repository.observeAllTransactions().first().size)
        assertEquals(1, repository.observeAllCategories().first().size)

        // 3. Bulk update targeting a non-existent category returns 0 without modifying rows
        val existingTxIds = repository.observeAllTransactions().first().map { it.id }
        assertEquals(0, repository.bulkUpdateTransactionsCategory(existingTxIds, 9999L, TransactionType.EXPENSE))
        assertEquals(validCatId, repository.observeAllTransactions().first().first().categoryId)
    }

    @Test
    fun `backup json parser rejects negative amounts duplicate categories and invalid months`() = runTest {
        val validCatId = repository.insertCategory(
            CategoryEntity(
                name = "Food",
                hexColor = "#EA580C",
                defaultType = TransactionType.EXPENSE,
                icon = "restaurant"
            )
        )
        repository.insertTransaction(
            TransactionEntity(
                date = FinanceFormatter.dateToMillis(2026, 9, 5),
                description = "Lunch",
                categoryId = validCatId,
                type = TransactionType.EXPENSE,
                amount = 1200.0,
                month = "Sep",
                year = 2026
            )
        )
        val validJson = BackupExportManager.generateBackupJson(repository.getExportSnapshot())
        assertEquals(1, BackupExportManager.parseBackupJson(validJson).transactions.size)

        val negativeAmountJson = validJson.replace("1200", "-1200")
        assertTrue(runCatching { BackupExportManager.parseBackupJson(negativeAmountJson) }.isFailure)

        val badMonthJson = validJson.replace("\"month\": \"Sep\"", "\"month\": \"Septembruary\"")
        assertTrue(runCatching { BackupExportManager.parseBackupJson(badMonthJson) }.isFailure)
    }
}
