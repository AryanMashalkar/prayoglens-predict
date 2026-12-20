package com.prayoglens.predict.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Short About / Guide sheet: the three flows, what runs offline, and the Demo Replay tip. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppGuideSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = LabColors.Paper) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("GUIDE", style = LabType.poster, color = LabColors.Ink, modifier = Modifier.semantics { heading() })
            Flow("Live labs: Predict, Observe, Explain", "Guess the result, watch the camera measure it, then see why you were off.", "LIVE LAB")
            Flow("Scanner: Snap, Solve, Learn", "Photograph a textbook problem, get the worked answer and animation, then jump to its lesson.", null)
            Flow("Learn by Concept", "Read formulas, intuition and a common mistake for 9 topics, then try a sample question.", "LESSON")

            Text("Runs 100% offline", style = MaterialTheme.typography.titleMedium, color = LabColors.Ink, modifier = Modifier.semantics { heading() })
            Text(
                "2 camera labs and 9 deterministic solvers. Airplane Mode ready.",
                style = MaterialTheme.typography.bodyLarge, color = LabColors.Ink,
            )
            Text(
                "The on-device Qwen AI coach loads when the .litertlm file is present in files/models/. Otherwise the grounded template coach runs.",
                style = MaterialTheme.typography.bodyMedium, color = LabColors.InkMuted,
            )
            ModelDownloadCard()
            Text(
                "Tip: turn Demo Replay Mode ON for instant sample runs, or OFF to use your live camera.",
                style = MaterialTheme.typography.bodyLarge, color = LabColors.Ink, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Flow(title: String, body: String, badge: String?) {
    Column(Modifier.fillMaxWidthCard(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = LabColors.Ink, modifier = Modifier.weight(1f, fill = false))
            if (badge != null) Pill(badge, if (badge == "LESSON") LabColors.Yellow else LabColors.Green)
        }
        Text(body, style = MaterialTheme.typography.bodyMedium, color = LabColors.InkMuted)
    }
}

private fun Modifier.fillMaxWidthCard(): Modifier = this.then(Modifier.fillMaxWidth().clipCard().padding(12.dp))
