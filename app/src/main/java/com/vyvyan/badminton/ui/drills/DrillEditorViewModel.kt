package com.vyvyan.badminton.ui.drills

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.DrillFormat
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.repository.DrillRepository
import com.vyvyan.badminton.domain.repository.TrainingRepository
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
    /**
     * The skills changed and this many past sessions have the drill: the coach is asked whether to correct them
     * too. Null when there's nothing to ask.
     */
    val pastSessionsToFix: Int? = null,
    /** Saved, deleted or not found: the screen should close. */
    val isDone: Boolean = false,
)

@HiltViewModel
class DrillEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val drillRepository: DrillRepository,
    private val trainingRepository: TrainingRepository,
    private val clock: Clock,
) : ViewModel() {

    private val drillId: Long = savedStateHandle[DRILL_ID_ARG] ?: 0L

    /** The skills as loaded, main one first, to tell whether a save changes them. */
    private var savedSkills: List<DrillCategory> = emptyList()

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
                        savedSkills = drill.skillsInOrder()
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

    /** Asks about past sessions first when the skills changed and the drill has been trained. */
    fun save() {
        val drill = validDrill() ?: return
        viewModelScope.launch {
            val skillsChanged = drillId != 0L && drill.skillsInOrder() != savedSkills
            val pastSessions = if (skillsChanged) trainingRepository.countSessionsWithDrill(drillId) else 0
            if (pastSessions > 0) {
                _uiState.update { it.copy(pastSessionsToFix = pastSessions) }
            } else {
                write(drill, fixPastSessions = false)
            }
        }
    }

    /** The answer to the past-sessions question. */
    fun saveWithPastSessions(fix: Boolean) {
        val drill = validDrill() ?: return
        _uiState.update { it.copy(pastSessionsToFix = null) }
        viewModelScope.launch { write(drill, fixPastSessions = fix) }
    }

    /** Back to editing, nothing saved. */
    fun cancelPastSessionsQuestion() = _uiState.update { it.copy(pastSessionsToFix = null) }

    private suspend fun write(drill: Drill, fixPastSessions: Boolean) {
        drillRepository.upsert(drill)
        if (fixPastSessions) trainingRepository.setPastDrillSkills(drill.id, drill.category, drill.otherSkills)
        _uiState.update { it.copy(isDone = true) }
    }

    private fun validDrill(): Drill? {
        val state = _uiState.value
        val name = state.name.trim()
        val mainSkill = state.skills.firstOrNull()
        if (name.isEmpty() || mainSkill == null) {
            _uiState.update { it.copy(showNameError = name.isEmpty(), showSkillsError = mainSkill == null) }
            return null
        }
        return Drill(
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

/** Main skill first, then the others in a fixed order, so saved and edited skills compare equal when they match. */
private fun Drill.skillsInOrder(): List<DrillCategory> = listOf(category) + otherSkills.sorted()

private fun <T> Set<T>.toggled(item: T) = if (item in this) this - item else this + item

private fun String.digitsOnly() = filter(Char::isDigit).take(3)

private fun String.toPositiveIntOrNull() = toIntOrNull()?.takeIf { it > 0 }
