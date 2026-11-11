package com.example.nullwave.ui.screen.wellbeing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.nav.FocusSetupRoute
import com.example.nullwave.nav.BlockPreviewRoute
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.theme.OnboardingColors as C
import com.example.nullwave.utils.rememberDebouncedClick
import java.util.Locale

@Composable
fun FocusHubScreen(navController: NavController, draft: FocusPlanDraft?, catalog: List<SelectableApp> = PreviewApps) {
    FeatureScreen(navController, WellbeingTab.FOCUS, footer = {
        OnboardingPrimaryButton(stringResource(if (draft == null) R.string.wb_create_focus else R.string.wb_edit_focus), { navController.navigate(FocusSetupRoute) { launchSingleTop = true } })
    }) {
        FeatureHeader(stringResource(R.string.wb_focus), stringResource(R.string.wb_own_pace))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FeatureHero(stringResource(R.string.wb_focus_eyebrow), stringResource(R.string.wb_focus_hero), stringResource(R.string.wb_focus_hero_body))
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (draft == null) {
                    FeatureCard {
                        Icon(Icons.Outlined.Spa, null, tint = C.Green, modifier = Modifier.size(30.dp))
                        Text(stringResource(R.string.wb_first_focus), style = MaterialTheme.typography.headlineSmall)
                        Text(stringResource(R.string.wb_first_focus_body), style = MaterialTheme.typography.bodyMedium, color = C.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            SmallInfo(Icons.Outlined.Apps, stringResource(R.string.wb_choose_apps))
                            SmallInfo(Icons.Outlined.Schedule, stringResource(R.string.wb_choose_time))
                        }
                    }
                } else {
                    FeatureCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = C.Green)
                            Text(draft.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            IconButton(onClick = dropUnlessStarted { navController.navigate(FocusSetupRoute) { launchSingleTop = true } }) { Icon(Icons.Outlined.Edit, stringResource(R.string.wb_edit), tint = C.Muted) }
                        }
                        SmallInfo(Icons.Outlined.Schedule, stringResource(R.string.wb_minutes, draft.minutes))
                        SmallInfo(Icons.Outlined.Apps, stringResource(if (draft.allowOnly) R.string.wb_allowed_count else R.string.wb_blocked_count, draft.packages.size))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { draft.packages.take(5).forEach { AppIcon(appForPackage(it, catalog), size = 36) } }
                        if (draft.scheduled) SmallInfo(Icons.Outlined.CalendarMonth, clockLabel(draft.startMinute), C.Blue)
                        Surface(
                            color = C.Green.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, C.Green.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = stringResource(R.string.wb_active_status),
                                style = MaterialTheme.typography.labelSmall,
                                color = C.Green,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        OutlinedButton(onClick = dropUnlessStarted { navController.navigate(BlockPreviewRoute("focus")) { launchSingleTop = true } }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, C.Outline)) {
                            Text(stringResource(R.string.wb_preview_block), color = C.Green)
                        }
                    }
                }
                SectionTitle(stringResource(R.string.wb_make_it_yours))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    InspirationCard(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.wb_study), stringResource(R.string.wb_study_hint), C.Blue, Modifier.weight(1f)) { navController.navigate(FocusSetupRoute) { launchSingleTop = true } }
                    InspirationCard(Icons.Outlined.Bedtime, stringResource(R.string.wb_unwind), stringResource(R.string.wb_unwind_hint), C.Coral, Modifier.weight(1f)) { navController.navigate(FocusSetupRoute) { launchSingleTop = true } }
                }
                SmallInfo(Icons.Outlined.FavoriteBorder, stringResource(R.string.wb_gentle_note))
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun InspirationCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = dropUnlessStarted(block = rememberDebouncedClick(debounceTime = 300L, onClick = onClick)), modifier = modifier, color = accent.copy(alpha = 0.09f), shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = accent)
            Text(title, style = MaterialTheme.typography.titleMedium, color = C.White)
            Text(body, style = MaterialTheme.typography.bodySmall, color = C.Muted)
        }
    }
}

@Composable
fun FocusSetupScreen(
    navController: NavController,
    initial: FocusPlanDraft?,
    catalog: List<SelectableApp> = PreviewApps,
    isLoading: Boolean = false,
    loadFailed: Boolean = false,
    isPreview: Boolean = true,
    onRetry: () -> Unit = {},
    onSaveDraft: (FocusPlanDraft) -> Unit
) {
    val defaultName = stringResource(R.string.wb_default_focus_name)
    var step by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableStateOf(initial?.packages ?: emptyList<String>()) }
    var allowOnly by rememberSaveable { mutableStateOf(initial?.allowOnly ?: false) }
    var name by rememberSaveable { mutableStateOf(initial?.name ?: defaultName) }
    var minutes by rememberSaveable { mutableIntStateOf(initial?.minutes ?: 25) }
    var scheduled by rememberSaveable { mutableStateOf(initial?.scheduled ?: false) }
    var startMinute by rememberSaveable { mutableIntStateOf(initial?.startMinute ?: 1170) }
    var days by rememberSaveable { mutableStateOf(initial?.days ?: listOf(0, 1, 2, 3, 4)) }
    val back = { if (step == 1) step = 0 else navController.popBackStack(); Unit }
    BackHandler(step == 1) { step = 0 }
    FeatureScreen(navController, footer = {
        OnboardingPrimaryButton(
            stringResource(if (step == 0) R.string.wb_continue_count else R.string.wb_save_focus, selected.size),
            onClick = {
                if (step == 0) step = 1 else {
                    onSaveDraft(FocusPlanDraft(name.trim().ifEmpty { defaultName }, selected, allowOnly, minutes, scheduled, startMinute, days))
                    navController.popBackStack()
                }
            }, enabled = selected.isNotEmpty() && catalog.isNotEmpty() && !isLoading && !loadFailed && (!scheduled || days.isNotEmpty())
        )
    }) {
        FeatureHeader(stringResource(R.string.wb_setup_focus), stringResource(R.string.wb_step, step + 1), onBack = back)
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) { index -> LinearProgressIndicator(progress = { if (index <= step) 1f else 0f }, modifier = Modifier.weight(1f).height(3.dp), color = C.Green, trackColor = C.Outline) }
        }
        if (step == 0) {
            AppPickerContent(selected, { selected = it }, modifier = Modifier.weight(1f), catalog = catalog, isLoading = isLoading, loadFailed = loadFailed, isPreview = isPreview, onRetry = onRetry, header = {
                Text(stringResource(R.string.wb_apps_question), style = MaterialTheme.typography.headlineLarge, color = C.White)
                Text(stringResource(R.string.wb_apps_intro), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                SelectionMode(allowOnly, { allowOnly = it })
            })
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(stringResource(R.string.wb_time_question), style = MaterialTheme.typography.headlineLarge, color = C.White)
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(R.string.wb_focus_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                FeatureCard {
                    Eyebrow(stringResource(R.string.wb_session_length))
                    Text(stringResource(R.string.wb_minutes, minutes), style = MaterialTheme.typography.displaySmall, color = C.Green)
                    DurationSelector(minutes, { minutes = it }, 5..180)
                }
                FeatureCard {
                    Text(stringResource(R.string.wb_when), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoicePill(stringResource(R.string.wb_manual), !scheduled, { scheduled = false })
                        ChoicePill(stringResource(R.string.wb_scheduled), scheduled, { scheduled = true })
                    }
                    if (scheduled) {
                        StartTimeControl(startMinute, { startMinute = it })
                        Text(stringResource(R.string.wb_repeat_days), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                        DayChoices(days, { days = it })
                    } else SmallInfo(Icons.Outlined.TouchApp, stringResource(R.string.wb_manual_note))
                }
                FeatureCard {
                    Eyebrow(stringResource(R.string.wb_your_selection))
                    SmallInfo(Icons.Outlined.Apps, stringResource(if (allowOnly) R.string.wb_allowed_count else R.string.wb_blocked_count, selected.size), C.White)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { selected.take(8).forEach { AppIcon(appForPackage(it, catalog), size = 36) } }
                    TextButton(onClick = { step = 0 }, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.wb_change_apps), color = C.Green) }
                }
            }
        }
    }
}

@Composable
private fun SelectionMode(allowOnly: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(false, true).forEach { mode ->
            Surface(
                modifier = Modifier.selectable(allowOnly == mode, role = Role.RadioButton, onClick = { onChange(mode) }),
                color = if (allowOnly == mode) C.Green.copy(alpha = 0.09f) else C.Surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (allowOnly == mode) C.Green.copy(alpha = 0.7f) else C.Outline)
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (mode) Icons.Outlined.VerifiedUser else Icons.Outlined.Block, null, tint = if (allowOnly == mode) C.Green else C.Muted)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(if (mode) R.string.wb_allow_mode else R.string.wb_block_mode), style = MaterialTheme.typography.titleSmall, color = C.White)
                        Text(stringResource(if (mode) R.string.wb_allow_mode_body else R.string.wb_block_mode_body), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                    }
                    RadioButton(selected = allowOnly == mode, onClick = null)
                }
            }
        }
    }
}

@Composable
internal fun AppPickerContent(selected: List<String>, onSelection: (List<String>) -> Unit, modifier: Modifier = Modifier, single: Boolean = false, catalog: List<SelectableApp> = PreviewApps, isLoading: Boolean = false, loadFailed: Boolean = false, isPreview: Boolean = true, onRetry: () -> Unit = {}, header: @Composable ColumnScope.() -> Unit = {}) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val visible = catalog.filter { it.name.contains(query, ignoreCase = true) && (filter == 0 || if (filter == 1) !it.study else it.study) }
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                header()
                if (isPreview) DemoLabel()
                else Text(stringResource(R.string.wb_installed_apps_count, catalog.size), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                if (isLoading) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.wb_apps_loading), color = C.Muted, style = MaterialTheme.typography.bodySmall)
                }
                if (loadFailed) {
                    Text(stringResource(R.string.wb_apps_load_failed), color = C.Coral, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.wb_apps_retry)) }
                }
                OutlinedTextField(query, { query = it }, placeholder = { Text(stringResource(R.string.wb_search_apps), style = MaterialTheme.typography.bodyMedium) }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                if (isPreview) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.wb_all, R.string.wb_distraction, R.string.wb_study_apps).forEachIndexed { index, label -> ChoicePill(stringResource(label), filter == index, { filter = index }) }
                }
            }
        }
        items(visible, key = { it.packageName }) { app ->
            val checked = app.packageName in selected
            val selectApp = { onSelection(if (single) listOf(app.packageName) else if (checked) selected - app.packageName else selected + app.packageName) }
            val selectionModifier = if (single) Modifier.selectable(checked, role = Role.RadioButton, onClick = selectApp)
                else Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = { selectApp() })
            Surface(
                modifier = selectionModifier,
                color = if (checked) C.Green.copy(alpha = 0.07f) else C.Surface.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (checked) C.Green.copy(alpha = 0.4f) else C.Outline.copy(alpha = 0.35f))
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AppIcon(app)
                    Text(app.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = C.White)
                    if (single) RadioButton(checked, onClick = null)
                    else Checkbox(checked, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = C.Green, checkmarkColor = C.Navy, uncheckedColor = C.Outline))
                }
            }
        }
        if (visible.isEmpty() && !isLoading && !loadFailed) item { Text(stringResource(R.string.wb_no_apps), color = C.Muted, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
internal fun DurationSelector(minutes: Int, onChange: (Int) -> Unit, range: IntRange = 5..120) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(15, 25, 50, 90).filter { it in range }.forEach { value -> ChoicePill(stringResource(R.string.wb_minutes, value), minutes == value, { onChange(value) }) }
    }
    Slider(value = minutes.toFloat(), onValueChange = { onChange(it.toInt().coerceIn(range)) }, valueRange = range.first.toFloat()..range.last.toFloat(), colors = SliderDefaults.colors(thumbColor = C.Green, activeTrackColor = C.Green, inactiveTrackColor = C.Outline))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(stringResource(R.string.wb_minutes, range.first), style = MaterialTheme.typography.bodySmall, color = C.Muted); Text(stringResource(R.string.wb_minutes, range.last), style = MaterialTheme.typography.bodySmall, color = C.Muted) }
}

internal fun clockLabel(minute: Int): String = String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartTimeControl(minute: Int, onChange: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, C.Outline)) {
        Icon(Icons.Outlined.Schedule, null, tint = C.Blue)
        Text(stringResource(R.string.wb_start_at, clockLabel(minute)), Modifier.padding(10.dp), color = C.White)
    }
    if (open) {
        val state = rememberTimePickerState(minute / 60, minute % 60, is24Hour = true)
        AlertDialog(onDismissRequest = { open = false }, title = { Text(stringResource(R.string.wb_start_time)) }, text = { TimeInput(state) }, confirmButton = { TextButton(onClick = { onChange(state.hour * 60 + state.minute); open = false }) { Text(stringResource(R.string.wb_done)) } }, dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.wb_cancel)) } })
    }
}

@Composable
private fun DayChoices(days: List<Int>, onChange: (List<Int>) -> Unit) {
    val labels = stringResource(R.string.wb_day_labels).split(",")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        labels.forEachIndexed { index, label -> ChoicePill(label, index in days, { onChange(if (index in days) days - index else days + index) }) }
    }
}
