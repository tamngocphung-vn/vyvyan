package com.vyvyan.badminton.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vyvyan.badminton.MainActivity
import com.vyvyan.badminton.R
import com.vyvyan.badminton.domain.model.AppLanguage
import com.vyvyan.badminton.domain.model.AppSettings
import com.vyvyan.badminton.domain.model.AppTheme
import com.vyvyan.badminton.ui.components.VyvyanTopBar
import com.vyvyan.badminton.ui.theme.VyvyanTheme

@Composable
fun SettingsRoute(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SettingsScreen(
        settings = uiState,
        onBack = onBack,
        onThemeChange = viewModel::setTheme,
        onLanguageChange = { if (viewModel.setLanguage(it)) context.reopenApp() },
    )
}

/**
 * A new task rather than recreating the activity: ViewModels outlive a recreate and would keep what they
 * worked out from the old language, like the first day of the week.
 */
private fun Context.reopenApp() {
    startActivity(
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
    )
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onThemeChange: (AppTheme) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        VyvyanTopBar(
            title = stringResource(R.string.settings_title),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.action_back))
                }
            },
        )
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            SettingsSection(stringResource(R.string.settings_appearance)) {
                AppTheme.entries.forEach { theme ->
                    ChoiceRow(stringResource(theme.labelRes), selected = settings.theme == theme) { onThemeChange(theme) }
                }
            }
            SettingsSection(stringResource(R.string.settings_language)) {
                AppLanguage.entries.forEach { language ->
                    ChoiceRow(stringResource(language.labelRes), selected = settings.language == language) { onLanguageChange(language) }
                }
            }
            Text(
                text = stringResource(R.string.settings_language_restart_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

private val AppTheme.labelRes: Int
    get() = when (this) {
        AppTheme.System -> R.string.settings_follow_phone
        AppTheme.Light -> R.string.settings_theme_light
        AppTheme.Dark -> R.string.settings_theme_dark
    }

private val AppLanguage.labelRes: Int
    get() = when (this) {
        AppLanguage.System -> R.string.settings_follow_phone
        AppLanguage.English -> R.string.language_english
        AppLanguage.Vietnamese -> R.string.language_vietnamese
    }

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
    )
    Column(Modifier.selectableGroup()) { content() }
}

/** The whole row is the touch target. The radio button only shows the state. */
@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    VyvyanTheme {
        Surface {
            SettingsScreen(
                settings = AppSettings(theme = AppTheme.Dark, language = AppLanguage.Vietnamese),
                onBack = {},
                onThemeChange = {},
                onLanguageChange = {},
            )
        }
    }
}
