package dev.krsachin.scrub

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.krsachin.scrub.data.shareItems
import dev.krsachin.scrub.ui.ScrubContent
import dev.krsachin.scrub.ui.ScrubState
import dev.krsachin.scrub.ui.ScrubViewModel
import dev.krsachin.scrub.ui.theme.ScrubTheme
import kotlinx.coroutines.launch

/** Share-sheet entry. Translucent: the bottom sheet floats over the app the user shared from. */
class ShareActivity : ComponentActivity() {

    private val vm: ScrubViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            val uris = incomingUris(intent)
            if (uris.isEmpty()) {
                finish()
                return
            }
            vm.start(uris)
        }

        setContent {
            ScrubTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                ModalBottomSheet(
                    onDismissRequest = { finish() },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    ScrubContent(
                        state = state,
                        keepColorProfile = vm.keepColorProfile,
                        targets = vm.targets,
                        onKeepColorChange = vm::updateKeepColor,
                        onConfirm = vm::confirm,
                        onShare = { pkg ->
                            (state as? ScrubState.Done)?.let {
                                shareItems(
                                    this@ShareActivity,
                                    it.items,
                                    pkg
                                )
                            }
                            finish()
                        },
                        onSave = {
                            (state as? ScrubState.Done)?.let { done ->
                                lifecycleScope.launch {
                                    val n = vm.saveCopies(done.items)
                                    Toast.makeText(
                                        applicationContext,
                                        if (n > 0) "Saved to Pictures/Scrub" else "Couldn't save",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onClose = { finish() },
                    )
                }
            }
        }
    }

    private fun incomingUris(intent: Intent): List<Uri> = when (intent.action) {
        Intent.ACTION_SEND ->
            listOfNotNull(
                IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
            )

        Intent.ACTION_SEND_MULTIPLE ->
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                .orEmpty()

        else -> emptyList()
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
