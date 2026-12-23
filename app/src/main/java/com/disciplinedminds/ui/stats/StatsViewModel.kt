package com.disciplinedminds.ui.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.disciplinedminds.focus.FocusStatsSnapshot
import com.disciplinedminds.pref.PreferenceDataHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class StatsViewModel(application: Application) : AndroidViewModel(application) {

    private val preferenceHelper = PreferenceDataHelper.getInstance(application)
    private val _stats = MutableStateFlow(FocusStatsSnapshot())
    val stats: StateFlow<FocusStatsSnapshot> = _stats

    init {
        refresh()
    }

    fun refresh() {
        _stats.value = preferenceHelper.getStatsSnapshot()
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(StatsViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return StatsViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}
