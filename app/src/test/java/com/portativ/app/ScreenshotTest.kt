package com.portativ.app

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.portativ.app.data.Repository
import com.portativ.app.data.local.AppDatabase
import com.portativ.app.data.prefs.SettingsRepo
import com.portativ.app.data.remote.PortativApi
import com.portativ.app.domain.Platforms
import com.portativ.app.ui.AppViewModel
import com.portativ.app.ui.DetailViewModel
import com.portativ.app.ui.screens.*
import com.portativ.app.ui.theme.LocalReduceMotion
import com.portativ.app.ui.theme.PortativTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class TestApp : Application()

/** Скриншоты ключевых экранов: 3 языка × 2 темы (Roborazzi + Robolectric, без эмулятора). */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = TestApp::class)
class ScreenshotTest(private val lang: String, private val theme: String) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-{1}")
        fun params() = listOf("ru", "en", "zh-rCN").flatMap { l -> listOf(arrayOf<Any>(l, "light"), arrayOf<Any>(l, "dark")) }
    }
    @get:Rule val rule = createComposeRule()

    private fun setup(): Triple<AppViewModel, Repository, SettingsRepo> {
        RuntimeEnvironment.setQualifiers("+$lang-w411dp-h891dp-xxhdpi")
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }
        val api = Retrofit.Builder().baseUrl("http://127.0.0.1:9/").addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(PortativApi::class.java)
        val repo = Repository(ctx, api, Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build(), json)
        val settings = SettingsRepo(ctx)
        runBlocking {
            repo.load()
            settings.update { it.copy(onboarded = true, compare = listOf("steam-deck-oled", "rog-xbox-ally-x", "ayn-odin-3"), currency = if (lang == "en") "USD" else if (lang.startsWith("zh")) "CNY" else "KZT") }
        }
        return Triple(AppViewModel(repo, settings), repo, settings)
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                PortativTheme(theme) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("../docs/screenshots/${name}_${lang}_$theme.png")
    }

    @Test fun home() { val (vm) = setup(); shot("home") { HomeScreen(vm, rememberNavController()) } }
    @Test fun catalog() { val (vm) = setup(); shot("catalog") { CatalogScreen(vm, rememberNavController()) } }
    @Test fun detail() { val (vm, repo) = setup(); shot("detail") { DetailScreen(vm, rememberNavController(), DetailViewModel(repo, SavedStateHandle(mapOf("id" to "steam-deck-oled")))) } }
    @Test fun pick() {
        val (vm) = setup(); vm.setPick { it.copy(platforms = setOf(Platforms.RETRO, Platforms.PS2, Platforms.SWITCH1), budgetKzt = 250_000.0) }
        shot("pick") { PickScreen(vm, rememberNavController()) }
    }
    @Test fun compare() { val (vm) = setup(); shot("compare") { CompareScreen(vm, rememberNavController()) } }
    @Test fun buy() { val (vm, repo) = setup(); shot("buy") { WhereToBuyScreen(vm, rememberNavController(), "retroid-pocket-6", DetailViewModel(repo, SavedStateHandle(mapOf("id" to "retroid-pocket-6")))) } }
}
