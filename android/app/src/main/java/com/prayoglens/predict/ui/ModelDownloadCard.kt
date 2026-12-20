package com.prayoglens.predict.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Locale

/** Compact offline-AI-coach status and one-tap download. Network is used only after the user taps Download. */
@Composable
fun ModelDownloadCard(modifier: Modifier = Modifier) {
    val mgr = ModelDownloadManager.get(LocalContext.current)
    LaunchedEffect(Unit) { mgr.refresh() }
    val state by mgr.state.collectAsState()
    Column(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (val s = state) {
            is ModelDownloadState.Ready -> {
                Text(
                    String.format(Locale.US, "On-device AI coach: Ready (%.1f GB)", s.sizeMb / 1024.0),
                    style = MaterialTheme.typography.titleMedium, color = LabColors.Ink,
                )
                if (mgr.completedThisSession) {
                    Text("Downloaded — reopen this screen to activate the AI coach", style = MaterialTheme.typography.bodyMedium, color = LabColors.InkMuted)
                }
            }
            is ModelDownloadState.Downloading -> {
                val frac = if (s.totalBytes > 0) (s.downloadedBytes.toFloat() / s.totalBytes).coerceIn(0f, 1f) else null
                Text(
                    String.format(Locale.US, "Downloading AI coach: %d / %d MB  ·  %.1f MB/s", s.downloadedBytes shr 20, maxOf(s.totalBytes, 0L) shr 20, s.mbPerSec),
                    style = MaterialTheme.typography.bodyMedium, color = LabColors.Ink,
                )
                if (frac != null) LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth(), color = LabColors.Ink)
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = LabColors.Ink)
                CardButton("Cancel", mgr::cancel)
            }
            ModelDownloadState.Verifying ->
                Text("Verifying download…", style = MaterialTheme.typography.bodyMedium, color = LabColors.Ink)
            is ModelDownloadState.Error -> {
                Text(s.message, style = MaterialTheme.typography.bodyMedium, color = LabColors.Ink)
                CardButton("Retry", mgr::start)
            }
            ModelDownloadState.NotInstalled -> {
                Text("Download offline AI coach (~1.4 GB, Wi-Fi recommended)", style = MaterialTheme.typography.titleMedium, color = LabColors.Ink)
                val label = remember(state) { if (mgr.hasPartial()) "Resume" else "Download" }
                CardButton(label, mgr::start)
            }
        }
    }
}

@Composable
private fun CardButton(label: String, onClick: () -> Unit) {
    Row {
        Button(
            onClick = onClick,
            modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LabColors.Paper, contentColor = LabColors.Ink),
            border = BorderStroke(2.dp, LabColors.Ink),
        ) { Text(label) }
    }
}
