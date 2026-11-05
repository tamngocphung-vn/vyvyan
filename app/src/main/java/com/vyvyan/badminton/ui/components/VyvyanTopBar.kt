package com.vyvyan.badminton.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vyvyan.badminton.ui.theme.VyvyanTheme

/**
 * The dark header band from calendar.jpg: an optional teal [overline] above a bold title.
 * The header is dark in both themes, so MainActivity keeps the status bar icons light.
 * Detail screens pass a back or close button as [navigationIcon].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VyvyanTopBar(
    title: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = VyvyanTheme.extraColors
    TopAppBar(
        modifier = modifier,
        title = {
            Column {
                if (overline != null) {
                    Text(
                        text = overline,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.headerAccent,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
        },
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.header,
            titleContentColor = colors.onHeader,
            navigationIconContentColor = colors.onHeader,
            actionIconContentColor = colors.onHeader,
        ),
    )
}
