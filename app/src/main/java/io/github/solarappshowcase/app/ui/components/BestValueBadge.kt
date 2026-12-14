package io.github.solarappshowcase.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solarappshowcase.app.ui.theme.DarkBackground
import io.github.solarappshowcase.app.ui.theme.dashboardCardBorder

@Composable
internal fun BestValueBadge(text: String) {
    val isDarkMode = MaterialTheme.colorScheme.background == DarkBackground
    // INVARIANT: All three chart highlights share the elevated dark surface while light mode retains its existing pill style.
    Surface(
        shape = CircleShape,
        color = if (isDarkMode) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = if (isDarkMode) dashboardCardBorder() else null
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
