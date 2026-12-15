package com.gymapp.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymapp.data.AppLanguage
import com.gymapp.data.GymDatabase
import com.gymapp.data.TelemetryLevel
import com.gymapp.data.UsageLogger
import com.gymapp.data.UserPreferencesEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Spike de harness JVM: Robolectric + Compose UI test + Room in-memory.
 * Porta dos comportamientos que hoy cuestan minutos en emulador:
 *  - Home de usuario nuevo sin deficit (#19).
 *  - Card de sesion activa: completar serie persiste en Room y abre descanso (#35).
 * Convive con :e2e sin tocarlo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RobolectricUiHarnessTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: GymDatabase
    private lateinit var vm: GymViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        UsageLogger.markPromptSeen(context, TelemetryLevel.NONE)
        db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.seedIfEmpty()
            val dao = db.gymDao()
            val prefs = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            dao.upsertPreferences(
                prefs.copy(
                    language = AppLanguage.ES,
                    onboardingCompleted = true,
                    trackingStartEpochDay = LocalDate.now().toEpochDay()
                )
            )
        }
        vm = GymViewModel(db.gymDao(), db, appContext = context)
        compose.setContent {
            GymTheme { GymApp(viewModel = vm) }
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun homeUsuarioNuevoSinDeficit() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Rutina de Hoy").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Rutina de Hoy").assertIsDisplayed()
        compose.onNodeWithText("Iniciar").assertIsDisplayed()
        compose.onAllNodesWithText("déficit", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onAllNodesWithText("faltan", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onAllNodesWithText("Imposible completar", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun cardActivaCompletaSerieYPersisteEnRoom() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Iniciar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Iniciar").performClick()

        // La hoja "Antes de arrancar" aparece al iniciar rutina; se omite como en el E2E.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Omitir").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Omitir").performClick()

        compose.waitUntil(15_000) {
            compose.onAllNodesWithContentDescription("Alternativa").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Alternativa").assertIsDisplayed()
        compose.onNodeWithContentDescription("Completar serie").performClick()

        compose.waitUntil(10_000) {
            runBlocking { db.gymDao().observeAllSets().first().any { it.isCompleted } }
        }
        val completed = runBlocking { db.gymDao().observeAllSets().first().filter { it.isCompleted } }
        assertTrue("Debe haber una serie completada en Room", completed.size == 1)
        assertTrue("La serie completada debe tener completedAt", completed.first().completedAt != null)

        // Completar la serie dispara el descanso tambien en el harness JVM.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Saltar descanso").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Saltar descanso").assertIsDisplayed()
    }

}
