package com.vyvyan.badminton.ui.technique

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.model.Trainee
import com.vyvyan.badminton.domain.repository.ClipRepository
import com.vyvyan.badminton.domain.repository.TraineeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** A clip with the trainee it belongs to. */
data class TechniqueClip(val clip: Clip, val trainee: Trainee)

data class TechniqueUiState(
    val today: LocalDate,
    val isLoading: Boolean = true,
    /** Newest first, after the filters. */
    val clips: List<TechniqueClip> = emptyList(),
    /** All clips, whatever the filters, for the storage line. */
    val clipCount: Int = 0,
    val totalBytes: Long = 0,
    /** Everyone, for the filter and the add sheet. */
    val trainees: List<Trainee> = emptyList(),
    val traineeFilter: Long? = null,
    val shotFilter: ClipShot? = null,
    /** A video has been picked and waits for its trainee, shot and date. */
    val clipToAdd: String? = null,
    val isAdding: Boolean = false,
    val addFailed: Boolean = false,
)

private data class Filters(val traineeId: Long? = null, val shot: ClipShot? = null)
private data class Adding(val pickedUri: String? = null, val isAdding: Boolean = false, val failed: Boolean = false)

/** Every trainee's clips in one place, for the coach. Clips still belong to a trainee. */
@HiltViewModel
class TechniqueViewModel @Inject constructor(
    private val clipRepository: ClipRepository,
    traineeRepository: TraineeRepository,
    private val clock: Clock,
) : ViewModel() {

    private val filters = MutableStateFlow(Filters())
    private val adding = MutableStateFlow(Adding())

    val uiState: StateFlow<TechniqueUiState> = combine(
        clipRepository.observeAll(),
        traineeRepository.observeAll(),
        filters,
        adding,
    ) { clips, trainees, filters, adding ->
        val byId = trainees.associateBy { it.id }
        // A filter for a trainee who has since been deleted would hide everything, so it's dropped.
        val traineeFilter = filters.traineeId?.takeIf { it in byId }
        TechniqueUiState(
            today = LocalDate.now(clock),
            isLoading = false,
            clips = clips
                .filter { (traineeFilter == null || it.traineeId == traineeFilter) && (filters.shot == null || it.shot == filters.shot) }
                .mapNotNull { clip -> byId[clip.traineeId]?.let { TechniqueClip(clip, it) } },
            clipCount = clips.size,
            totalBytes = clips.sumOf { it.sizeBytes },
            trainees = trainees,
            traineeFilter = traineeFilter,
            shotFilter = filters.shot,
            clipToAdd = adding.pickedUri,
            isAdding = adding.isAdding,
            addFailed = adding.failed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TechniqueUiState(LocalDate.now(clock)))

    /** Tapping the selected filter again clears it. */
    fun filterByTrainee(traineeId: Long?) = filters.update { it.copy(traineeId = traineeId.takeIf { id -> id != it.traineeId }) }
    fun filterByShot(shot: ClipShot?) = filters.update { it.copy(shot = shot.takeIf { s -> s != it.shot }) }

    fun clipPicked(uri: String) = adding.update { it.copy(pickedUri = uri, failed = false) }
    fun cancelAdd() = adding.update { it.copy(pickedUri = null) }

    fun addClip(traineeId: Long, shot: ClipShot, recordedOn: LocalDate) {
        val uri = adding.value.pickedUri ?: return
        adding.value = Adding(isAdding = true)
        viewModelScope.launch {
            val added = clipRepository.add(traineeId, uri, shot, recordedOn)
            adding.value = Adding(failed = !added)
        }
    }
}
