package com.tapovya.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.ConsentKind
import com.tapovya.app.core.model.Preferences
import com.tapovya.app.core.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val settings: SettingsStore,
    private val repo: AppRepository,
    private val demoMode: Boolean,
) : ViewModel() {

    enum class Step { GOALS, EXPERIENCE, ACTIVITY, DIET, ALLERGIES, EQUIPMENT, PRIVACY }

    data class UiState(
        val step: Int = 0,
        val goals: List<String> = emptyList(),
        val experience: String = "beginner",
        val activity: String = "moderate",
        val dietary: List<String> = emptyList(),
        val allergies: List<String> = emptyList(),
        val equipment: List<String> = listOf("bodyweight"),
        val cameraConsent: Boolean? = null,
        val mediaConsent: Boolean? = null,
        val cloudConsent: Boolean? = null,
        val notificationConsent: Boolean? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    fun next(onDone: () -> Unit) {
        val s = _state.value
        if (s.step < STEPS.size - 1) {
            _state.update { it.copy(step = it.step + 1) }
        } else {
            viewModelScope.launch {
                settings.saveProfile(
                    UserProfile(
                        displayName = if (demoMode) "Demo Athlete" else "Athlete",
                        experienceLevel = s.experience,
                        units = "metric",
                    ),
                )
                settings.savePrefs(
                    Preferences(
                        goals = s.goals.ifEmpty { listOf("general_wellness") },
                        activityLevel = s.activity,
                        dietaryPrefs = s.dietary,
                        allergies = s.allergies,
                        equipment = s.equipment,
                        region = "global",
                        notificationsEnabled = s.notificationConsent == true,
                        cloudImageConsent = s.cloudConsent == true,
                    ),
                )
                s.cameraConsent?.let { settings.setConsent(ConsentKind.CAMERA_USE, it) }
                s.mediaConsent?.let { settings.setConsent(ConsentKind.MEDIA_STORAGE_LOCAL, it) }
                s.cloudConsent?.let { settings.setConsent(ConsentKind.CLOUD_IMAGE_ANALYSIS, it) }
                s.notificationConsent?.let { settings.setConsent(ConsentKind.NOTIFICATIONS, it) }
                if (demoMode) {
                    repo.seedDemoData()
                }
                settings.setDemoMode(demoMode)
                settings.setOnboardingDone(true)
                onDone()
            }
        }
    }

    fun back() = _state.update { if (it.step > 0) it.copy(step = it.step - 1) else it }

    fun toggleGoal(g: String) = _state.update { it.copy(goals = toggle(it.goals, g)) }
    fun toggleDietary(d: String) = _state.update { it.copy(dietary = toggle(it.dietary, d)) }
    fun toggleAllergy(a: String) = _state.update { it.copy(allergies = toggle(it.allergies, a)) }
    fun toggleEquipment(e: String) = _state.update { it.copy(equipment = toggle(it.equipment, e)) }
    fun setExperience(e: String) = _state.update { it.copy(experience = e) }
    fun setActivity(a: String) = _state.update { it.copy(activity = a) }
    fun setCameraConsent(v: Boolean) = _state.update { it.copy(cameraConsent = v) }
    fun setMediaConsent(v: Boolean) = _state.update { it.copy(mediaConsent = v) }
    fun setCloudConsent(v: Boolean) = _state.update { it.copy(cloudConsent = v) }
    fun setNotificationConsent(v: Boolean) = _state.update { it.copy(notificationConsent = v) }

    private fun toggle(list: List<String>, v: String) =
        if (v in list) list - v else list + v

    companion object {
        val STEPS: List<Step> = Step.entries

        /** Demo entry seeds sample data; fresh entry starts with an empty log. */
        fun factory(settings: SettingsStore, repo: AppRepository, demoMode: Boolean) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                OnboardingViewModel(settings, repo, demoMode) as T
        }
    }
}
