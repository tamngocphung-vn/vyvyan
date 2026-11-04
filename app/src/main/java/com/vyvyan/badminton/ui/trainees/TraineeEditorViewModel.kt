package com.vyvyan.badminton.ui.trainees

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Hand
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.repository.TraineeRepository
import com.vyvyan.badminton.ui.components.Stickers
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

data class TraineeEditorUiState(
    val isNew: Boolean,
    val isLoading: Boolean = true,
    val name: String = "",
    val nickname: String = "",
    val birthYear: String = "",
    val level: Level = Level.Beginner,
    val hand: Hand = Hand.Right,
    val avatarKey: String = Stickers.fallback.key,
    val showNameError: Boolean = false,
    val showBirthYearError: Boolean = false,
    val minBirthYear: Int,
    val maxBirthYear: Int,
    /** Saved, deleted or not found: the screen should close. */
    val isDone: Boolean = false,
)

@HiltViewModel
class TraineeEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val traineeRepository: TraineeRepository,
    private val clock: Clock,
) : ViewModel() {

    private val traineeId: Long = savedStateHandle[TRAINEE_ID_ARG] ?: 0L
    private var createdAt: Instant? = null

    // Not on this form (it's edited on the profile), but saving the form must keep it.
    private var coachNote: String? = null

    private val _uiState = MutableStateFlow(
        TraineeEditorUiState(
            isNew = traineeId == 0L,
            minBirthYear = MIN_BIRTH_YEAR,
            maxBirthYear = LocalDate.now(clock).year,
        ),
    )
    val uiState: StateFlow<TraineeEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            if (traineeId == 0L) {
                // New trainees start with the first sticker nobody has yet, so everyone looks different.
                val taken = traineeRepository.observeAll().first().map { it.avatarKey }.toSet()
                val avatar = Stickers.all.firstOrNull { it.key !in taken } ?: Stickers.fallback
                _uiState.update { it.copy(isLoading = false, avatarKey = avatar.key) }
            } else {
                val trainee = traineeRepository.observe(traineeId).first()
                if (trainee == null) {
                    _uiState.update { it.copy(isLoading = false, isDone = true) }
                    return@launch
                }
                createdAt = trainee.createdAt
                coachNote = trainee.coachNote
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        name = trainee.name,
                        nickname = trainee.nickname.orEmpty(),
                        birthYear = trainee.birthYear?.toString().orEmpty(),
                        level = trainee.level,
                        hand = trainee.dominantHand,
                        avatarKey = trainee.avatarKey,
                    )
                }
            }
        }
    }

    fun onNameChange(text: String) = _uiState.update { it.copy(name = text, showNameError = false) }
    fun onNicknameChange(text: String) = _uiState.update { it.copy(nickname = text) }
    fun onBirthYearChange(text: String) =
        _uiState.update { it.copy(birthYear = text.filter(Char::isDigit).take(4), showBirthYearError = false) }
    fun onLevelChange(level: Level) = _uiState.update { it.copy(level = level) }
    fun onHandChange(hand: Hand) = _uiState.update { it.copy(hand = hand) }
    fun onAvatarChange(key: String) = _uiState.update { it.copy(avatarKey = key) }

    fun save() {
        val state = _uiState.value
        val name = state.name.trim()
        val birthYear = state.birthYear.toIntOrNull()
        val nameError = name.isEmpty()
        val birthYearError = state.birthYear.isNotEmpty() &&
            (birthYear == null || birthYear !in state.minBirthYear..state.maxBirthYear)
        if (nameError || birthYearError) {
            _uiState.update { it.copy(showNameError = nameError, showBirthYearError = birthYearError) }
            return
        }
        val trainee = Trainee(
            id = traineeId,
            name = name,
            nickname = state.nickname.trim().ifEmpty { null },
            birthYear = birthYear,
            level = state.level,
            dominantHand = state.hand,
            avatarKey = state.avatarKey,
            createdAt = createdAt ?: clock.instant(),
            coachNote = coachNote,
        )
        viewModelScope.launch {
            traineeRepository.upsert(trainee)
            _uiState.update { it.copy(isDone = true) }
        }
    }

    fun delete() {
        if (traineeId == 0L) return
        viewModelScope.launch {
            traineeRepository.delete(traineeId)
            _uiState.update { it.copy(isDone = true) }
        }
    }

    companion object {
        const val TRAINEE_ID_ARG = "traineeId"
        const val MIN_BIRTH_YEAR = 1900
    }
}
