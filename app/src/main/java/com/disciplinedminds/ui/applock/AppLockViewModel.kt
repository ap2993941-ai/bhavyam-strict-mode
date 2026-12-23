package com.disciplinedminds.ui.applock

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.disciplinedminds.focus.AppCategory
import com.disciplinedminds.focus.AppClassifier
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.utils.AppUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for the "Apps to Block" screen.
 * - Uses selection toggles only (true = Blocked, false = Allowed).
 * - Silently filters out Phone Calls & Device Settings (never shown).
 * - Auto-saves instantly on every change.
 * - Protects pinned Study Apps from accidental blocking.
 */
class AppLockViewModel(application: Application) : AndroidViewModel(application) {

    private val preferenceHelper = PreferenceDataHelper.getInstance(application)
    private val _uiState = MutableStateFlow(AppLockUiState(isLoading = true))
    val uiState: StateFlow<AppLockUiState> = _uiState

    private var allItems: List<AppSelectionItem> = emptyList()

    init {
        loadApplications()
    }

    fun loadApplications() {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val installedApps = AppUtils.getInstalledApplications(context)

            // Initialize default pinned Study Apps once on first run
            if (!preferenceHelper.isStudyAppsInitialized()) {
                val detectedStudy = installedApps
                    .mapNotNull { app ->
                        val pkg = app.applicationPackage ?: return@mapNotNull null
                        val name = app.applicationName ?: return@mapNotNull null
                        if (AppClassifier.isStudyDefault(pkg, name)) pkg else null
                    }
                    .toSet()
                preferenceHelper.setStudyApps(detectedStudy)
            }
            val studyApps = preferenceHelper.getStudyApps()

            val preferenceMap = preferenceHelper.getAppList()?.toMutableMap()
                ?: mutableMapOf<String, Boolean>().also { map ->
                    installedApps.forEach { app ->
                        val pkg = app.applicationPackage ?: return@forEach
                        map[pkg] = if (pkg in studyApps) false else !(app.isOpen ?: true)
                    }
                    preferenceHelper.setAppList(HashMap(map))
                }

            var modified = false
            installedApps.forEach { app ->
                val pkg = app.applicationPackage ?: return@forEach
                if (preferenceMap[pkg] == null) {
                    val isDefaultBlocked = !(app.isOpen ?: true) && pkg !in studyApps
                    preferenceMap[pkg] = isDefaultBlocked
                    modified = true
                } else if (pkg in studyApps && preferenceMap[pkg] == true) {
                    preferenceMap[pkg] = false
                    modified = true
                }
            }
            if (modified) {
                preferenceHelper.setAppList(HashMap(preferenceMap))
            }

            allItems = installedApps.mapNotNull { app ->
                val pkg = app.applicationPackage ?: return@mapNotNull null
                val name = app.applicationName ?: return@mapNotNull null
                if (preferenceHelper.isSilentlyProtected(pkg)) return@mapNotNull null
                val category = AppClassifier.classify(pkg, name)
                AppSelectionItem(
                    appName = name,
                    packageName = pkg,
                    icon = app.applicationIcon,
                    category = category,
                    isBlocked = preferenceMap[pkg] == true && pkg !in studyApps,
                    isStudyPinned = pkg in studyApps
                )
            }.sortedWith(compareByDescending<AppSelectionItem> { it.isBlocked }.thenBy { it.appName.lowercase() })

            publishFiltered()
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        publishFiltered()
    }

    fun toggleAppBlocked(packageName: String, blocked: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (preferenceHelper.isSilentlyProtected(packageName)) return@launch
            val item = allItems.firstOrNull { it.packageName == packageName } ?: return@launch
            val strictLockedNow = preferenceHelper.isStrictLocked() && !preferenceHelper.isInBreak()
            if (strictLockedNow && item.isBlocked && !blocked) return@launch
            if (blocked && item.isStudyPinned) return@launch // Pinned study apps stay safe

            val map = preferenceHelper.getAppList() ?: hashMapOf()
            map[packageName] = blocked
            preferenceHelper.setAppList(map)

            allItems = allItems.map {
                if (it.packageName == packageName) it.copy(isBlocked = blocked) else it
            }
            publishFiltered(justSaved = true)
        }
    }

    fun toggleStudyPin(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (preferenceHelper.isSilentlyProtected(packageName)) return@launch
            val currentStudy = preferenceHelper.getStudyApps().toMutableSet()
            val strictLockedNow = preferenceHelper.isStrictLocked() && !preferenceHelper.isInBreak()
            val item = allItems.firstOrNull { it.packageName == packageName } ?: return@launch
            if (strictLockedNow && item.isBlocked) return@launch

            val nowPinned = if (packageName in currentStudy) {
                currentStudy.remove(packageName)
                false
            } else {
                currentStudy.add(packageName)
                true
            }
            preferenceHelper.setStudyApps(currentStudy)

            allItems = allItems.map {
                if (it.packageName == packageName) {
                    it.copy(
                        isStudyPinned = nowPinned,
                        isBlocked = if (nowPinned) false else it.isBlocked
                    )
                } else it
            }
            publishFiltered(justSaved = true)
        }
    }

    fun selectSocial() = applyBulk { it.category == AppCategory.SOCIAL && !it.isStudyPinned }

    fun selectGames() = applyBulk { it.category == AppCategory.GAMES && !it.isStudyPinned }

    fun selectAll() = applyBulk { !it.isStudyPinned }

    fun clearAll() {
        viewModelScope.launch(Dispatchers.IO) {
            if (preferenceHelper.isStrictLocked() && !preferenceHelper.isInBreak()) return@launch
            val map = preferenceHelper.getAppList() ?: hashMapOf()
            allItems.forEach { map[it.packageName] = false }
            preferenceHelper.setAppList(map)
            allItems = allItems.map { it.copy(isBlocked = false) }
            publishFiltered(justSaved = true)
        }
    }

    private fun applyBulk(predicate: (AppSelectionItem) -> Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val map = preferenceHelper.getAppList() ?: hashMapOf()
            val strictLockedNow = preferenceHelper.isStrictLocked() && !preferenceHelper.isInBreak()
            allItems = allItems.map { item ->
                val shouldBlock = predicate(item) || (strictLockedNow && item.isBlocked)
                val finalBlocked = if (item.isStudyPinned) false else shouldBlock
                map[item.packageName] = finalBlocked
                item.copy(isBlocked = finalBlocked)
            }
            preferenceHelper.setAppList(map)
            publishFiltered(justSaved = true)
        }
    }

    private fun publishFiltered(justSaved: Boolean = false) {
        val query = _uiState.value.searchQuery.trim().lowercase()
        val filtered = if (query.isEmpty()) {
            allItems
        } else {
            allItems.filter {
                it.appName.lowercase().contains(query) ||
                    it.category.label.lowercase().contains(query)
            }
        }
        val studyPinned = allItems.filter { it.isStudyPinned }
        val blockedCount = allItems.count { it.isBlocked }
        _uiState.value = AppLockUiState(
            isLoading = false,
            isStrictLocked = preferenceHelper.isStrictLocked() && !preferenceHelper.isInBreak(),
            searchQuery = _uiState.value.searchQuery,
            blockedCount = blockedCount,
            autoSaved = justSaved || true,
            studyApps = studyPinned,
            apps = filtered
        )
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(AppLockViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return AppLockViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}

data class AppLockUiState(
    val isLoading: Boolean = false,
    val isStrictLocked: Boolean = false,
    val searchQuery: String = "",
    val blockedCount: Int = 0,
    val autoSaved: Boolean = true,
    val studyApps: List<AppSelectionItem> = emptyList(),
    val apps: List<AppSelectionItem> = emptyList()
)

data class AppSelectionItem(
    val appName: String,
    val packageName: String,
    val icon: Drawable?,
    val category: AppCategory,
    val isBlocked: Boolean,
    val isStudyPinned: Boolean
)
