package com.vyvyan.badminton.ui.drills

import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.Level
import com.vyvyan.badminton.testing.FakeDrillRepository
import com.vyvyan.badminton.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DrillsViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `groups go from beginner to advanced, then no level, sorted by name`() {
        val groups = groupByLevel(
            listOf(
                Drill(1, "smash ladder", DrillCategory.Smash, level = Level.Advanced),
                Drill(2, "Clear", DrillCategory.Clear),
                Drill(3, "Jump smash", DrillCategory.Smash, level = Level.Advanced),
                Drill(4, "Net kill", DrillCategory.Net, level = Level.Beginner),
            ),
        )

        assertEquals(listOf(Level.Beginner, Level.Advanced, null), groups.map { it.level })
        assertEquals(listOf("Jump smash", "smash ladder"), groups[1].drills.map { it.name })
        assertEquals(listOf("Clear"), groups[2].drills.map { it.name })
    }

    @Test
    fun `ui state reflects the repository`() = runTest {
        val repository = FakeDrillRepository(listOf(Drill(1, "Net kill", DrillCategory.Net)))
        val viewModel = DrillsViewModel(repository)

        val ready = viewModel.uiState.filterIsInstance<DrillsUiState.Ready>().first()

        assertEquals(listOf("Net kill"), ready.groups.single().drills.map { it.name })
    }
}
