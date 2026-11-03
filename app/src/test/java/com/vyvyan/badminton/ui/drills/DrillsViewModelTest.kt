package com.vyvyan.badminton.ui.drills

import com.vyvyan.badminton.domain.model.Drill
import com.vyvyan.badminton.domain.model.DrillCategory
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
    fun `groups follow category order and drills are sorted by name`() {
        val groups = groupByCategory(
            listOf(
                Drill(1, "smash ladder", DrillCategory.Smash),
                Drill(2, "Clear", DrillCategory.Clear),
                Drill(3, "Jump smash", DrillCategory.Smash),
            ),
        )

        assertEquals(listOf(DrillCategory.Clear, DrillCategory.Smash), groups.map { it.category })
        assertEquals(listOf("Jump smash", "smash ladder"), groups[1].drills.map { it.name })
    }

    @Test
    fun `ui state reflects the repository`() = runTest {
        val repository = FakeDrillRepository(listOf(Drill(1, "Net kill", DrillCategory.Net)))
        val viewModel = DrillsViewModel(repository)

        val ready = viewModel.uiState.filterIsInstance<DrillsUiState.Ready>().first()

        assertEquals(listOf("Net kill"), ready.groups.single().drills.map { it.name })
    }
}
