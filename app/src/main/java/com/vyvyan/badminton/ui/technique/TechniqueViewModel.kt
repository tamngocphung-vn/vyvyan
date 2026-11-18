package com.vyvyan.badminton.ui.technique

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vyvyan.badminton.domain.model.Clip
import com.vyvyan.badminton.domain.model.ClipShot
import com.vyvyan.badminton.domain.repository.ClipRepository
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

data class TechniqueUiState(
    val today: LocalDate,
    val isLoading: Boolean = true,
    /** Newest first, after the shot filter. */
    val clips: List<Clip> = emptyList(),
    /** All clips, whatever the filter, for the storage line. */
    val clipCount: Int = 0,
    val totalBytes: Long = 0,
    val shotFilter: ClipShot? = null,
    /** A video has been picked and waits for its shot and date. */
    val clipToAdd: String? = null,
    val isAdding: Boolean = false,
    val addFailed: Boolean = false,
)

private data class Adding(val pickedUri: String? = null, val isAdding: Boolean = false, val failed: Boolean = false)

/** The coach's clip library. Clips belong to no trainee. */
@HiltViewModel
class TechniqueViewModel @Inject constructor(
    private val clipRepository: ClipRepository,
    private val clock: Clock,
) : ViewModel() {

    private val shotFilter = MutableStateFlow<ClipShot?>(null)
    private val adding = MutableStateFlow(Adding())

    val uiState: StateFlow<TechniqueUiState> = combine(
        clipRepository.observeAll(),
        shotFilter,
        adding,
    ) { clips, shot, adding ->
        TechniqueUiState(
            today = LocalDate.now(clock),
            isLoading = false,
            clips = clips.filter { shot == null || it.shot == shot },
            clipCount = clips.size,
            totalBytes = clips.sumOf { it.sizeBytes },
            shotFilter = shot,
            clipToAdd = adding.pickedUri,
            isAdding = adding.isAdding,
            addFailed = adding.failed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TechniqueUiState(LocalDate.now(clock)))

    /** Tapping the selected filter again clears it. */
    fun filterByShot(shot: ClipShot?) = shotFilter.update { current -> shot.takeIf { it != current } }

    fun clipPicked(uri: String) = adding.update { it.copy(pickedUri = uri, failed = false) }
    fun cancelAdd() = adding.update { it.copy(pickedUri = null) }

    fun addClip(shot: ClipShot, recordedOn: LocalDate) {
        val uri = adding.value.pickedUri ?: return
        adding.value = Adding(isAdding = true)
        viewModelScope.launch {
            val added = clipRepository.add(uri, shot, recordedOn)
            adding.value = Adding(failed = !added)
        }
    }
}
