package com.ukoi.musikoi.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ukoi.musikoi.data.local.PreferencesStore
import com.ukoi.musikoi.data.local.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AudioSettingsViewModel @Inject constructor(
    private val preferencesStore: PreferencesStore
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences()
        )

    fun toggleCrossfade() {
        val next = !preferences.value.isCrossfadeEnabled
        viewModelScope.launch {
            preferencesStore.setCrossfadeEnabled(next)
        }
    }

    fun setCrossfadeDurationSec(seconds: Int) {
        viewModelScope.launch {
            preferencesStore.setCrossfadeDurationSec(seconds.coerceIn(1, 12))
        }
    }

    fun toggleAutomix() {
        val next = !preferences.value.isAutomixEnabled
        viewModelScope.launch {
            preferencesStore.setAutomixEnabled(next)
        }
    }
}
