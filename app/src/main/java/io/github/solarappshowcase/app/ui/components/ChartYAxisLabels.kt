package io.github.solarappshowcase.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Displays axis ticks at their text width, with an optional unit hint and no reserved blank rail. */
@Composable
internal fun ChartYAxisLabels(
    ticks: List<Float>,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 24.dp,
    unitLabel: String? = null,
    tickValueMultiplier: Float = 1f
) {
    Column(modifier = modifier) {
        if (unitLabel != null) {
            Box(
                modifier = Modifier
                    .height(topInset),
                contentAlignment = Alignment.BottomEnd
            ) {
                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        } else {
            Spacer(modifier = Modifier.height(topInset))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = bottomInset),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            ticks.asReversed().forEach { tick ->
                Text(
                    text = formatYAxisTick(tick * tickValueMultiplier),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    softWrap = false
                )
            }
        }
    }
}
