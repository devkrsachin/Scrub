package dev.krsachin.scrub.data

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import dev.krsachin.scrub.ShareActivity
import java.io.File

/** Apps offered as one-tap "Post to" buttons, when installed. Declared in <queries> in the manifest. */
data class ShareTarget(val label: String, val short: String, val pkg: String)

private val KNOWN_TARGETS = listOf(
    ShareTarget("LinkedIn", "in", "com.linkedin.android"),
    ShareTarget("X", "X", "com.twitter.android"),
    ShareTarget("Instagram", "IG", "com.instagram.android"),
)

fun installedTargets(context: Context): List<ShareTarget> =
    KNOWN_TARGETS.filter { context.packageManager.getLaunchIntentForPackage(it.pkg) != null }

/** Shares [files] straight into [pkg], or via the system chooser when [pkg] is null or missing. */
fun shareFiles(activity: Activity, files: List<File>, mime: String, pkg: String?) {
    if (files.isEmpty()) return
    val authority = "${activity.packageName}.files"
    val uris = ArrayList(files.map { FileProvider.getUriForFile(activity, authority, it) })

    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType(mime)
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            .setType("image/*")
    }
    send.clipData = ClipData.newRawUri(null, uris[0])
        .apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    if (pkg != null) {
        try {
            activity.startActivity(Intent(send).setPackage(pkg))
            return
        } catch (_: ActivityNotFoundException) {
            // fall through to chooser
        }
    }
    val chooser = Intent.createChooser(send, "Post clean image to…")
        .putExtra(
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            arrayOf(ComponentName(activity, ShareActivity::class.java))
        )
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    activity.startActivity(chooser)
}

fun shareItems(activity: Activity, items: List<ScrubItem>, pkg: String?) =
    shareFiles(activity, items.map { it.cleaned }, items.singleOrNull()?.mime ?: "image/*", pkg)
