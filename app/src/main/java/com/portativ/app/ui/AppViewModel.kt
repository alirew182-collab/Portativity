package com.portativ.app.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.portativ.app.data.Repository
import com.portativ.app.data.Snapshot
import com.portativ.app.data.model.HistoryResp
import com.portativ.app.data.model.PricesResp
import com.portativ.app.data.prefs.AppSettings
import com.portativ.app.data.prefs.SettingsRepo
import com.portativ.app.domain.*
import com.portativ.app.work.RefreshWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(private val repo: Repository, private val settingsRepo: SettingsRepo) : ViewModel() {
    val snapshot: StateFlow<Snapshot> = repo.snapshot
    val settings: StateFlow<AppSettings?> = settingsRepo.flow.map<AppSettings, AppSettings?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val favorites = repo.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val refreshing = MutableStateFlow(false)

    val pickParams = MutableStateFlow(PickParams())
    val pick: StateFlow<PickOutput?> = combine(snapshot, pickParams) { s, p ->
        if (s.devices.isEmpty()) null else PickEngine(s.rates, s.customs).run(s.devices, s.games, p)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    init {
        viewModelScope.launch { repo.load(); refresh() }
    }

    fun refresh() = viewModelScope.launch { refreshing.value = true; repo.refresh(); refreshing.value = false }
    fun toggleFavorite(id: String) = viewModelScope.launch { repo.toggleFavorite(id) }
    fun setTarget(id: String, kzt: Double?) = viewModelScope.launch { repo.setTarget(id, kzt) }
    fun updateSettings(block: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepo.update(block) }
    fun setPick(block: (PickParams) -> PickParams) { pickParams.value = block(pickParams.value) }
    fun toggleCompare(id: String) = updateSettings { s ->
        s.copy(compare = if (id in s.compare) s.compare - id else (s.compare + id).takeLast(4))
    }
    fun setRefresh(hours: Int, ctx: android.content.Context) = viewModelScope.launch {
        settingsRepo.update { it.copy(refreshHours = hours) }; RefreshWorker.schedule(ctx, hours)
    }
    fun clearCache() = viewModelScope.launch { repo.clearCache() }

    companion object {
        fun setLanguage(tag: String) = AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        fun currentLang(): String = AppCompatDelegate.getApplicationLocales()[0]?.language?.takeIf { it.isNotEmpty() } ?: java.util.Locale.getDefault().language
    }
}

data class DetailState(val prices: PricesResp? = null, val pricesAt: Long = 0, val history: HistoryResp? = null, val loading: Boolean = true)

@HiltViewModel
class DetailViewModel @Inject constructor(private val repo: Repository, handle: SavedStateHandle) : ViewModel() {
    var id: String = handle["id"] ?: ""; private set
    val state = MutableStateFlow(DetailState())
    private var loaded = false
    init { if (id.isNotEmpty()) load(id) }
    fun load(newId: String) {
        if (loaded && newId == id) return
        id = newId; loaded = true
        viewModelScope.launch {
            val (p, at) = repo.prices(id)
            state.value = DetailState(p, at, repo.history(id), false)
            p?.offers?.filter { it.condition == "new" && it.inStock }?.minOfOrNull { it.priceKzt }?.let { repo.saveLast(id, it) }
        }
    }
}
