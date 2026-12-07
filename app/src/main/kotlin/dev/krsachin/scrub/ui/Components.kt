package dev.krsachin.scrub.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.krsachin.scrub.R
import dev.krsachin.scrub.ui.theme.BrandDark
import dev.krsachin.scrub.ui.theme.BrandLight
import java.io.File

/** App mark: launcher foreground on the brand gradient. */
@Composable
fun LogoMark(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(listOf(BrandLight, BrandDark))),
        contentAlignment = Alignment.Center,
    ) {
        // Foreground has adaptive-icon bleed (108dp canvas, 72dp visible) → draw at 1.5x and let the clip trim it.
        Image(painterResource(R.mipmap.ic_launcher_foreground), null, Modifier.requiredSize(size * 1.5f))
    }
}

@Composable
fun Thumb(file: File, size: Dp, modifier: Modifier = Modifier, corner: Dp = 14.dp) {
    AsyncImage(
        model = file,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
fun Pill(text: String, warn: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (warn) c.errorContainer else c.primaryContainer,
        modifier = modifier,
    ) {
        Text(
            text,
            color = if (warn) c.onErrorContainer else c.onPrimaryContainer,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.8.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}
