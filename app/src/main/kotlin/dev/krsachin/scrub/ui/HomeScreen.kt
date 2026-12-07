package dev.krsachin.scrub.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.krsachin.scrub.R
import dev.krsachin.scrub.data.RecentStore

@Composable
fun HomeScreen(
    recent: List<RecentStore.Entry>,
    skipReview: Boolean,
    onSkipReviewChange: (Boolean) -> Unit,
    onPick: () -> Unit,
    onOpenRecent: (RecentStore.Entry) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme

    Scaffold(
        containerColor = c.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LogoMark(32.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Scrub", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                ImageVector.vectorResource(R.drawable.ic_more_vert),
                                "Settings"
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Skip review")
                                        Text(
                                            "Share straight away",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.onSurfaceVariant
                                        )
                                    }
                                },
                                trailingIcon = {
                                    Checkbox(
                                        checked = skipReview,
                                        onCheckedChange = null
                                    )
                                },
                                onClick = { onSkipReviewChange(!skipReview) },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background),
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { PickCard(onPick) }
            item { Tip() }
            if (recent.isNotEmpty()) {
                item { SectionLabel("Recent", Modifier.padding(top = 12.dp)) }
                items(recent, key = { it.file.path }) { RecentRow(it) { onOpenRecent(it) } }
            }
        }
    }
}

@Composable
private fun PickCard(onPick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val dash = c.primary.copy(alpha = 0.35f)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = c.surface,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(
                    color = dash,
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    ),
                )
            },
    ) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = c.primaryContainer,
                modifier = Modifier.size(58.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        ImageVector.vectorResource(R.drawable.ic_add),
                        null,
                        tint = c.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Text(
                "Pick images to scrub",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                "JPEG · PNG · WebP · HEIC — up to 20 at once",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
            Button(
                onClick = onPick,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text("Choose from gallery")
            }
        }
    }
}

@Composable
private fun Tip() {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(18.dp), color = c.primaryContainer) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Icon(
                ImageVector.vectorResource(R.drawable.ic_info),
                null,
                tint = c.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                buildAnnotatedString {
                    append("Faster: in any app tap ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Share → Scrub") }
                    append(". You'll never need to open this screen.")
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun RecentRow(entry: RecentStore.Entry, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = c.surface) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(entry.file, 44.dp, corner = 10.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val tags =
                    if (entry.tags == 0) "Already clean" else "${entry.tags} tag${if (entry.tags == 1) "" else "s"} removed"
                Text(
                    "$tags · ${DateUtils.getRelativeTimeSpanString(entry.time)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
            }
            Pill("Clean", warn = false, modifier = Modifier.padding(end = 4.dp))
        }
    }
}
