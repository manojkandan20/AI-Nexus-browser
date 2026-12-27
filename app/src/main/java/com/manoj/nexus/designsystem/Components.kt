package com.manoj.nexus.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Nexus components. Each one bakes in the accessibility rules so screens cannot forget them:
 * 48dp targets, a required label for icon-only buttons, headings marked for TalkBack,
 * and whole-row toggles instead of tiny switches.
 */

/** Icon-only button. [label] is required and becomes the TalkBack label and tooltip text. */
@Composable
fun NexusIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(Nexus.sizes.touchTarget),
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) tint else tint.copy(alpha = 0.38f))
    }
}

@Composable
fun NexusPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = Nexus.sizes.touchTarget),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Nexus.sizes.iconSm))
            Spacer(Modifier.width(Nexus.spacing.sm))
        }
        Text(text)
    }
}

@Composable
fun NexusSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = Nexus.sizes.touchTarget),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Nexus.sizes.iconSm))
            Spacer(Modifier.width(Nexus.spacing.sm))
        }
        Text(text)
    }
}

@Composable
fun NexusTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = Nexus.sizes.touchTarget)) {
        Text(text)
    }
}

/** Section title, announced as a heading so TalkBack users can jump between sections. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Nexus.spacing.lg, bottom = Nexus.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        action?.invoke(this)
    }
}

@Composable
fun NexusCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tonal: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glassOn = LocalGlass.current
    val colors = when {
        glassOn -> CardDefaults.cardColors(containerColor = glassFill())
        tonal -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        else -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    }
    val border = when {
        glassOn -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        tonal -> null
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), colors = colors, border = border, shape = RoundedCornerShape(Nexus.radii.lg)) {
            Column(Modifier.padding(Nexus.spacing.lg), content = content)
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), colors = colors, border = border, shape = RoundedCornerShape(Nexus.radii.lg)) {
            Column(Modifier.padding(Nexus.spacing.lg), content = content)
        }
    }
}

/** A whole-row switch: the entire row is the touch target and TalkBack reads label + state. */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Nexus.sizes.touchTarget + Nexus.spacing.sm)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = Nexus.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(Nexus.spacing.md))
        // The row handles the click; the switch is decorative for TalkBack.
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Selectable chip with a guaranteed 48dp target. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(Nexus.sizes.iconSm)) } },
        modifier = modifier.heightIn(min = Nexus.sizes.touchTarget),
    )
}

/** Suggestion chip that does an action (not a toggle). */
@Composable
fun ActionChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Nexus.radii.pill),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.heightIn(min = Nexus.sizes.touchTarget),
    ) {
        Row(
            Modifier.padding(horizontal = Nexus.spacing.lg, vertical = Nexus.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(Nexus.sizes.iconSm))
                Spacer(Modifier.width(Nexus.spacing.sm))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Notice banner used for "AI is off", privacy notes and warnings. Never colour alone: always an icon + text. */
@Composable
fun InfoBanner(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(Nexus.radii.md),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(Nexus.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(Nexus.spacing.md))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (actionLabel != null && onAction != null) {
                NexusTextButton(actionLabel, onAction)
            }
        }
    }
}

/** Empty state: a title, a sentence and one next action. */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Nexus.spacing.xxl, horizontal = Nexus.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Nexus.spacing.sm))
            NexusSecondaryButton(actionLabel, onAction)
        }
    }
}

/**
 * A 0-100 meter that never relies on colour alone: it always prints the number and a word.
 * TalkBack reads "Confidence: 72 out of 100, moderate".
 */
@Composable
fun ScoreMeter(label: String, score: Int, modifier: Modifier = Modifier, words: (Int) -> String = ::scoreWord) {
    val word = words(score)
    Column(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "$label: $score out of 100, $word"
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text("$score · $word", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(Nexus.spacing.xs))
        LinearProgressIndicator(
            progress = { score.coerceIn(0, 100) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(Nexus.spacing.sm),
            color = when {
                score >= 70 -> Nexus.extra.success
                score >= 40 -> Nexus.extra.warning
                else -> MaterialTheme.colorScheme.error
            },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

fun scoreWord(score: Int) = when {
    score >= 70 -> "strong"
    score >= 40 -> "moderate"
    else -> "weak"
}

/** Standard screen header with a back button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexusTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, modifier = Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { NexusIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = if (LocalGlass.current) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surface),
    )
}

@Composable
fun NexusDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier.padding(vertical = Nexus.spacing.sm), color = MaterialTheme.colorScheme.outlineVariant)
}

/** List row with optional leading icon and trailing slot; the whole row is the target. */
@Composable
fun NexusListRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Nexus.sizes.touchTarget + Nexus.spacing.sm)
                .padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(Nexus.spacing.lg))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (supporting != null) {
                    Text(
                        supporting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing?.invoke(this)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = Color.Transparent, modifier = modifier.fillMaxWidth()) { content() }
    } else {
        Box(modifier.fillMaxWidth()) { content() }
    }
}

/** Keeps long reading text at a comfortable measure on tablets. */
fun Modifier.readingWidth(): Modifier = this.widthIn(max = 680.dp)

/** Expose state words to TalkBack for custom controls. */
fun Modifier.stateWord(word: String): Modifier = semantics { stateDescription = word }

