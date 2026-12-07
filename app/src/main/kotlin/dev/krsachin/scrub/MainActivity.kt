package dev.krsachin.scrub

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.krsachin.scrub.data.ScrubItem
import dev.krsachin.scrub.data.shareFiles
import dev.krsachin.scrub.data.shareItems
import dev.krsachin.scrub.ui.HomeScreen
import dev.krsachin.scrub.ui.ScrubContent
import dev.krsachin.scrub.ui.ScrubState
import dev.krsachin.scrub.ui.ScrubViewModel
import dev.krsachin.scrub.ui.theme.ScrubTheme
import kotlinx.coroutines.launch

/** Launcher entry: pick images → review sheet → share. */
class MainActivity : ComponentActivity() {

    private val vm: ScrubViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScrubTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                val recent by vm.recent.collectAsStateWithLifecycle()
                val picker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
                ) { uris -> if (uris.isNotEmpty()) vm.start(uris) }

                HomeScreen(
                    recent = recent,
                    skipReview = vm.skipReview,
                    onSkipReviewChange = vm::updateSkipReview,
                    onPick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onOpenRecent = { shareFiles(this, listOf(it.file), it.mime, pkg = null) },
                )

                if (state != ScrubState.Idle) {
                    ModalBottomSheet(
                        onDismissRequest = vm::reset,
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
                                        this@MainActivity,
                                        it.items,
                                        pkg
                                    )
                                }
                                vm.reset()
                            },
                            onSave = { (state as? ScrubState.Done)?.let { save(it.items) } },
                            onClose = vm::reset,
                        )
                    }
                }
            }
        }
    }

    private fun save(items: List<ScrubItem>) = lifecycleScope.launch {
        val n = vm.saveCopies(items)
        Toast.makeText(
            applicationContext,
            if (n > 0) "Saved to Pictures/Scrub" else "Couldn't save",
            Toast.LENGTH_SHORT
        ).show()
    }
}
