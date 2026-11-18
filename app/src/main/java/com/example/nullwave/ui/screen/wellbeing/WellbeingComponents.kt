package com.example.nullwave.ui.screen.wellbeing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.nav.*
import com.example.nullwave.ui.components.AnimatedWebpImage
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors as C
import com.example.nullwave.utils.rememberDebouncedClick

enum class WellbeingTab { HOME, INSIGHTS, REELS }

fun NavController.navigateWellbeingTab(tab: WellbeingTab) {
    if (tab == WellbeingTab.HOME) {
        if (!popBackStack<HomeRoute>(inclusive = false, saveState = true)) {
            navigate(HomeRoute) {
                launchSingleTop = true
            }
        }
        return
    }
    val route: Any = when (tab) {
        WellbeingTab.HOME -> HomeRoute
        WellbeingTab.INSIGHTS -> InsightsRoute
        WellbeingTab.REELS -> ReelsSetupRoute
    }
    navigate(route) {
        popUpTo<HomeRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun WellbeingNavigation(selected: WellbeingTab, navController: NavController, modifier: Modifier = Modifier) {
    Surface(color = C.Navy.copy(alpha = 0.98f), shadowElevation = 12.dp, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.navigationBarsPadding().padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val items = listOf(
                Triple(WellbeingTab.HOME, Icons.Outlined.Home, R.string.wb_home),
                Triple(WellbeingTab.INSIGHTS, Icons.Outlined.BarChart, R.string.wb_reels),
                Triple(WellbeingTab.REELS, Icons.Outlined.Tune, R.string.wb_limits)
            )
            items.forEach { (tab, icon, label) ->
                val active = tab == selected
                Surface(
                    onClick = dropUnlessStarted(block = rememberDebouncedClick(debounceTime = 250L) {
                        if (!active) {
                            navController.navigateWellbeingTab(tab)
                        }
                    }),
                    color = Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(Modifier.size(width = 48.dp, height = 30.dp).clip(RoundedCornerShape(12.dp)).background(if (active) C.Green.copy(alpha = 0.13f) else Color.Transparent), contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = if (active) C.Green else C.Muted, modifier = Modifier.size(21.dp))
                        }
                        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = if (active) C.Green else C.Muted, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FeatureScreen(
    navController: NavController,
    selected: WellbeingTab? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    OnboardingBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Column(Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth().align(Alignment.CenterHorizontally), content = content)
            if (footer != null) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().align(Alignment.CenterHorizontally).padding(horizontal = 24.dp, vertical = 12.dp)) { footer() }
            }
            if (selected != null) WellbeingNavigation(selected, navController)
            else Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
internal fun FeatureHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = if (onBack == null) 24.dp else 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.wb_back), tint = C.White) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = C.White)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = C.Muted)
        }
        action?.invoke()
    }
}

/** Renders either the supplied animated WebP mascot or an optional dashed placeholder slot. */
@Composable
internal fun MascotSlot(
    modifier: Modifier = Modifier,
    accent: Color = C.Green,
    @DrawableRes mascotRes: Int? = null,
    contentDescription: String? = null
) {
    Box(modifier.size(width = 120.dp, height = 136.dp), contentAlignment = Alignment.Center) {
        if (mascotRes != null) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(accent.copy(alpha = 0.09f), radius = size.minDimension * 0.46f)
            }
            AnimatedWebpImage(
                resId = mascotRes,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize().padding(2.dp)
            )
        } else {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(accent.copy(alpha = 0.045f), radius = size.minDimension * 0.48f)
                drawRoundRect(C.Outline.copy(alpha = 0.8f), topLeft = androidx.compose.ui.geometry.Offset(7.dp.toPx(), 9.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 14.dp.toPx(), size.height - 18.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(28.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx()))))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = accent.copy(alpha = 0.7f), modifier = Modifier.size(25.dp))
                Text(stringResource(R.string.wb_mascot_slot), style = MaterialTheme.typography.bodySmall, color = C.Muted.copy(alpha = 0.65f), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun FeatureHero(
    eyebrow: String,
    title: String,
    body: String,
    accent: Color = C.Green,
    @DrawableRes mascotRes: Int? = null
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = accent)
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge, color = C.White)
            Spacer(Modifier.height(10.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = C.Muted)
        }
        MascotSlot(accent = accent, mascotRes = mascotRes)
    }
}

@Composable
internal fun FeatureCard(modifier: Modifier = Modifier, color: Color = C.Surface, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = color.copy(alpha = 0.96f), contentColor = C.White, border = BorderStroke(1.dp, C.Outline.copy(alpha = 0.6f))) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun Eyebrow(text: String, color: Color = C.Muted) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
internal fun DemoLabel() {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Blue.copy(alpha = 0.09f)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Visibility, null, tint = C.Blue, modifier = Modifier.size(16.dp))
        Text(stringResource(R.string.wb_demo_data), style = MaterialTheme.typography.bodySmall, color = C.Blue)
    }
}

@Composable
internal fun DraftLabel() {
    Text(stringResource(R.string.wb_draft_note), style = MaterialTheme.typography.bodySmall, color = C.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun AppIcon(app: SelectableApp, modifier: Modifier = Modifier, size: Int = 46) {
    val context = LocalContext.current
    val installedBitmap = remember(app.packageName, app.icon) {
        if (app.icon == null) loadInstalledAppBitmap(context, app.packageName) else null
    }
    val shape = RoundedCornerShape((size * 0.28f).dp)
    val resolvedBitmap = app.icon ?: installedBitmap

    Box(
        modifier
            .size(size.dp)
            .clip(shape)
            .background(if (resolvedBitmap != null || app.logoRes != null) Color.Transparent else app.color.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center
    ) {
        when {
            resolvedBitmap != null -> Image(
                bitmap = resolvedBitmap,
                contentDescription = app.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(shape)
            )
            app.logoRes != null -> Image(
                painter = painterResource(app.logoRes),
                contentDescription = app.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(shape)
            )
            else -> Text(app.letter, style = MaterialTheme.typography.headlineSmall, color = app.color, fontWeight = FontWeight.Bold)
        }
    }
}

private fun loadInstalledAppBitmap(context: Context, packageName: String): ImageBitmap? {
    val pm = context.packageManager ?: return null
    for (candidate in packageLookupCandidates(packageName)) {
        val drawable = runCatching { pm.getApplicationIcon(candidate) }.getOrNull() ?: continue
        val px = 128
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
    return null
}

@Composable
internal fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, style = MaterialTheme.typography.labelMedium) }, modifier = modifier,
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Green.copy(alpha = 0.15f), selectedLabelColor = C.Green, labelColor = C.Muted),
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = C.Outline, selectedBorderColor = C.Green.copy(alpha = 0.6f)))
}

@Composable
internal fun SectionTitle(title: String, trailing: String? = null, onClick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = C.White, modifier = Modifier.weight(1f))
        if (trailing != null) TextButton(onClick = onClick) { Text(trailing, color = C.Green, style = MaterialTheme.typography.labelMedium) }
    }
}

@Composable
internal fun SmallInfo(icon: ImageVector, text: String, color: Color = C.Muted) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/** A single mutually exclusive control, with a shared track and selected semantics. */
@Composable
internal fun SegmentedControl(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Navy.copy(alpha = 0.45f))
            .selectableGroup().padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            val color by animateColorAsState(if (active) C.White.copy(alpha = 0.13f) else Color.Transparent, label = "Segment")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(color)
                    .selectable(active, role = Role.Tab, onClick = { onSelect(index) })
                    .heightIn(min = 44.dp).padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) C.White else C.Muted, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun DurationSelector(minutes: Int, onChange: (Int) -> Unit, range: IntRange = 5..120) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(15, 25, 50, 90).filter { it in range }.forEach { value ->
            ChoicePill(stringResource(R.string.wb_minutes, value), minutes == value, { onChange(value) })
        }
    }
    Slider(
        value = minutes.toFloat(),
        onValueChange = { onChange(it.toInt().coerceIn(range)) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        colors = SliderDefaults.colors(thumbColor = C.Green, activeTrackColor = C.Green, inactiveTrackColor = C.Outline)
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.wb_minutes, range.first), style = MaterialTheme.typography.bodySmall, color = C.Muted)
        Text(stringResource(R.string.wb_minutes, range.last), style = MaterialTheme.typography.bodySmall, color = C.Muted)
    }
}
