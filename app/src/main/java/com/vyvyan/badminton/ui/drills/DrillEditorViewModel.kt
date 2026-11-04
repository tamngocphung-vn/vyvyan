package com.vyvyan.badminton.ui.drills

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.repository.DrillRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class DrillEditorUiState(
    val isNew: Boolean,
    val isLoading: Boolean = !isNew,
    val name: String = "",
    /** In the order ticked. The first becomes the drill's main category. */
    val skills: Set<DrillCategory> = emptySet(),
    val level: Level? = null,
    val formats: Set<DrillFormat> = emptySet(),
    val minutes: String = "",
    val reps: String = "",
    val description: String = "",
    val showNameError: Boolean = false,
    val showSkillsError: Boolean = false,
    /** Saved, deleted or not found: the screen should close. */
    val isDone: Boolean = false,
)

@HiltViewModel
class DrillEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val drillRepository: DrillRepository,
    private val clock: Clock,
) : ViewModel() {

    private val drillId: Long = savedStateHandle[DRILL_ID_ARG] ?: 0L

    private val _uiState = MutableStateFlow(DrillEditorUiState(isNew = drillId == 0L))
    val uiState: StateFlow<DrillEditorUiState> = _uiState.asStateFlow()

    init {
        if (drillId != 0L) {
            viewModelScope.launch {
                val drill = drillRepository.observe(drillId).first()
                _uiState.update {
                    if (drill == null) {
                        it.copy(isLoading = false, isDone = true)
                    } else {
                        it.copy(
                            isLoading = false,
                            name = drill.name,
                            skills = drill.skills,
                            level = drill.level,
                            formats = drill.formats,
                            minutes = drill.defaultDurationMin?.toString().orEmpty(),
                            reps = drill.defaultReps?.toString().orEmpty(),
                            description = drill.description.orEmpty(),
                        )
                    }
                }
            }
        }
    }

    fun onNameChange(name: String) = _uiState.update { it.copy(name = name, showNameError = false) }
    fun onSkillToggle(skill: DrillCategory) =
        _uiState.update { it.copy(skills = it.skills.toggled(skill), showSkillsError = false) }

    /** Tapping the selected level again clears it. */
    fun onLevelToggle(level: Level) = _uiState.update { it.copy(level = level.takeUnless { _ -> level == it.level }) }
    fun onFormatToggle(format: DrillFormat) = _uiState.update { it.copy(formats = it.formats.toggled(format)) }
    fun onMinutesChange(text: String) = _uiState.update { it.copy(minutes = text.digitsOnly()) }
    fun onRepsChange(text: String) = _uiState.update { it.copy(reps = text.digitsOnly()) }
    fun onDescriptionChange(text: String) = _uiState.update { it.copy(description = text) }

    fun save() {
        val state = _uiState.value
        val name = state.name.trim()
        val mainSkill = state.skills.firstOrNull()
        if (name.isEmpty() || mainSkill == null) {
            _uiState.update { it.copy(showNameError = name.isEmpty(), showSkillsError = mainSkill == null) }
            return
        }
        val drill = Drill(
            id = drillId,
            name = name,
            category = mainSkill,
            otherSkills = state.skills - mainSkill,
            level = state.level,
            formats = state.formats,
            defaultDurationMin = state.minutes.toPositiveIntOrNull(),
            defaultReps = state.reps.toPositiveIntOrNull(),
            description = state.description.trim().ifEmpty { null },
        )
        viewModelScope.launch {
            drillRepository.upsert(drill)
            _uiState.update { it.copy(isDone = true) }
        }
    }

    fun delete() {
        if (drillId == 0L) return
        viewModelScope.launch {
            drillRepository.delete(drillId, today = LocalDate.now(clock))
            _uiState.update { it.copy(isDone = true) }
        }
    }

    companion object {
        const val DRILL_ID_ARG = "drillId"
    }
}

private fun <T> Set<T>.toggled(item: T) = if (item in this) this - item else this + item

private fun String.digitsOnly() = filter(Char::isDigit).take(3)

private fun String.toPositiveIntOrNull() = toIntOrNull()?.takeIf { it > 0 }
