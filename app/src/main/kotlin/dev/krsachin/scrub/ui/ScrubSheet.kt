package dev.krsachin.scrub.ui

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.krsachin.scrub.R
import dev.krsachin.scrub.data.ScrubItem
import dev.krsachin.scrub.data.ShareTarget

/** Bottom-sheet content shared by the share flow and the Home flow. */
@Composable
fun ScrubContent(
    state: ScrubState,
    keepColorProfile: Boolean,
    targets: List<ShareTarget>,
    onKeepColorChange: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onShare: (pkg: String?) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
    ) {
        when (state) {
            ScrubState.Idle, ScrubState.Working -> Working()
            is ScrubState.Failed -> Failed(state.message, onClose)
            is ScrubState.Review -> Review(
                state.items,
                keepColorProfile,
                onKeepColorChange,
                onConfirm
            )

            is ScrubState.Done -> Done(state.items, targets, onShare, onSave)
        }
    }
}

@Composable
private fun Working() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Checking for hidden tags…", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Failed(message: String, onClose: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Supported: JPEG, PNG, WebP, HEIC, AVIF.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onClose, modifier = Modifier.padding(top = 8.dp)) { Text("Close") }
    }
}

// ---------------------------------------------------------------- Review

@Composable
private fun Review(
    items: List<ScrubItem>,
    keep: Boolean,
    onKeep: (Boolean) -> Unit,
    onConfirm: () -> Unit,
) {
    val groups = remember(items) { items.flatMap { it.findings }.groupBy { it.kind } }
    val total = groups.size
    val c = MaterialTheme.colorScheme

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(items.first().cleaned, 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (items.size == 1) items.first().name else "${items.size} images",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                if (total > 0) Pill(
                    "● $total hidden tag${if (total == 1) "" else "s"} found",
                    warn = true
                )
                else Pill("✓ Already clean", warn = false)
            }
        }

        if (items.size > 1) {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items.drop(1).take(6).forEach { Thumb(it.cleaned, 40.dp, corner = 10.dp) }
                if (items.size > 7) Text(
                    "+${items.size - 7}",
                    Modifier.align(Alignment.CenterVertically),
                    color = c.onSurfaceVariant
                )
            }
        }

        if (total > 0) {
            Text(
                "These can make platforms label your post “AI-generated”.",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, c.outlineVariant),
                color = Color.Transparent,
                modifier = Modifier.padding(top = 10.dp),
            ) {
                Column {
                    groups.entries.forEachIndexed { i, (kind, found) ->
                        if (i > 0) HorizontalDivider(color = c.outlineVariant)
                        val where =
                            if (items.size > 1) " · in ${found.size} of ${items.size}" else ""
                        FindingRow(kind.title, found.first().detail + where)
                    }
                }
            }
        }

        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Keep colour profile & rotation",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            Switch(checked = keep, onCheckedChange = onKeep)
        }

        Button(
            onClick = onConfirm,
            modifier = Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Icon(ImageVector.vectorResource(R.drawable.ic_check), null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (total > 0) "Scrub & share" else "Share anyway",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun FindingRow(title: String, detail: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.error)
        )
        Spacer(Modifier.width(11.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------- Done

@Composable
private fun Done(
    items: List<ScrubItem>,
    targets: List<ShareTarget>,
    onShare: (String?) -> Unit,
    onSave: () -> Unit,
) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val removed = items.sumOf { it.findings.size }
    val lossless = items.all { it.lossless }
    val delta = items.sumOf { it.originalSize - it.cleaned.length() }

    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            AsyncImage(
                model = items.first().cleaned,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            ) {
                Row(
                    Modifier.padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = c.primary,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            ImageVector.vectorResource(R.drawable.ic_check),
                            null,
                            tint = Color.White,
                            modifier = Modifier.padding(3.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "No AI tags",
                        color = Color(0xFFE8650F),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (items.size > 1) {
                Pill(
                    "+${items.size - 1} more",
                    warn = false,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                )
            }
        }

        Text(
            "All clean",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 18.dp)
        )
        Text(
            if (lossless) "Pixels untouched — only hidden metadata removed."
            else "Re-saved at high quality — all metadata removed.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
        )

        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("$removed", if (removed == 1) "tag removed" else "tags removed")
            Stat(if (lossless) "0%" else "Low", "quality loss")
            Stat(
                (if (delta >= 0) "−" else "+") + Formatter.formatShortFileSize(
                    context,
                    kotlin.math.abs(delta)
                ),
                if (delta >= 0) "smaller" else "larger",
            )
        }

        SectionLabel("Post to", Modifier.padding(top = 22.dp, bottom = 10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            targets.forEach { QuickTarget(it.short, it.label) { onShare(it.pkg) } }
            QuickTarget("•••", "More") { onShare(null) }
        }

        OutlinedButton(
            onClick = onSave,
            modifier = Modifier
                .padding(top = 18.dp)
                .fillMaxWidth()
                .height(48.dp),
        ) { Text("Save copy to Pictures/Scrub") }
    }
}

@Composable
private fun RowScope.Stat(value: String, label: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.weight(1f),
    ) {
        Column(
            Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickTarget(short: String, label: String, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    short,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
