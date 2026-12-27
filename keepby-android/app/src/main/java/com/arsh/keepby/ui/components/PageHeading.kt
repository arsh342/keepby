package com.arsh.keepby.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import com.arsh.keepby.R
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.theme.KeepByThemeTokens

@Composable
internal fun PageHeading(
    title: String,
    subtitle: String? = null,
    root: Boolean = false,
    onLaunchTitle: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 6.dp)) {
            val titleModifier = if (onLaunchTitle == null) Modifier else Modifier.alpha(0f)
                .onGloballyPositioned { onLaunchTitle(it.boundsInRoot()) }
            Text(title, titleModifier.semantics { heading() },
                style = if (root) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    FilledIconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(KeepByThemeTokens.touchTarget),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        )) { Icon(KeepByIcons.ArrowBack, stringResource(R.string.cd_back)) }
}
