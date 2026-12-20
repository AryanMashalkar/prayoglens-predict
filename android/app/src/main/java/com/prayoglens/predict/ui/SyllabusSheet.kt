package com.prayoglens.predict.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prayoglens.ncert.NcertTopic

/**
 * Read-only offline syllabus: an index of the 9 NCERT topics and a lesson detail view. A full-screen dialog sits above
 * the HUD pill, so nothing overlaps it. [startTopic] opens a lesson directly (from a solved question); otherwise the index.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyllabusOverlay(
    startTopic: NcertTopic?,
    onClose: () -> Unit,
    onTrySample: (String) -> Unit,
    onOpenLab: (LinkedLab) -> Unit,
) {
    var topic by rememberSaveable { mutableStateOf(startTopic) }
    var filter by rememberSaveable { mutableStateOf<SyllabusLevel?>(null) }
    val openedFromIndex = startTopic == null
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(LabColors.Paper).safeDrawingPadding()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SYLLABUS", style = LabType.poster, color = LabColors.Ink, modifier = Modifier.weight(1f).semantics { heading() })
                    OutlinedButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
                }
                val lesson = topic?.let { SyllabusCatalog.lesson(it) }
                if (lesson == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") })
                        SyllabusLevel.values().forEach { l ->
                            FilterChip(selected = filter == l, onClick = { filter = l }, label = { Text(l.label) })
                        }
                    }
                    SyllabusCatalog.all.filter { filter == null || it.level == filter }.forEach { l ->
                        Column(
                            Modifier.fillMaxWidth().clipCard(fill = LabColors.Yellow)
                                .clickable(onClickLabel = "Open lesson ${l.title}") { topic = l.topic }
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(l.title, style = MaterialTheme.typography.titleMedium, color = LabColors.Ink)
                            Text("${l.chapter} · ${l.level.label}", style = MaterialTheme.typography.bodyMedium, color = LabColors.InkMuted)
                            Text(l.formulas.first(), style = MaterialTheme.typography.bodyLarge, color = LabColors.Ink)
                        }
                    }
                    Text(
                        "More chapters (Class 5–8 & B.Tech) are on the roadmap — same offline engine.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabColors.InkMuted,
                    )
                } else {
                    if (openedFromIndex) {
                        OutlinedButton(onClick = { topic = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("← All topics") }
                    }
                    Box(Modifier.fillMaxWidth().clipCard(fill = LabColors.Yellow).padding(12.dp), contentAlignment = Alignment.Center) { TopicIllustration(lesson.topic, Modifier.size(132.dp)) }
                    Text(lesson.title, style = MaterialTheme.typography.headlineSmall, color = LabColors.Ink, modifier = Modifier.semantics { heading() })
                    Text("${lesson.chapter} · ${lesson.level.label}", style = MaterialTheme.typography.bodyMedium, color = LabColors.InkMuted)
                    Text(lesson.examNote, style = MaterialTheme.typography.bodyMedium, color = LabColors.InkMuted)
                    Column(Modifier.fillMaxWidth().clipCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Formulas", style = MaterialTheme.typography.titleMedium, color = LabColors.Ink, modifier = Modifier.semantics { heading() })
                        lesson.formulas.forEach { Text(it, style = MaterialTheme.typography.titleMedium, color = LabColors.Ink) }
                    }
                    Text("What is happening", style = MaterialTheme.typography.titleMedium, color = LabColors.Ink, modifier = Modifier.semantics { heading() })
                    Text(lesson.intuition, style = MaterialTheme.typography.bodyLarge, color = LabColors.Ink)
                    Column(Modifier.fillMaxWidth().clipCard(fill = LabColors.Lavender).padding(16.dp).semantics { contentDescription = "Common mistake: ${lesson.commonMistake}" }) {
                        Text("Common mistake", style = MaterialTheme.typography.titleMedium, color = LabColors.Ink)
                        Text(lesson.commonMistake, style = MaterialTheme.typography.bodyLarge, color = LabColors.Ink)
                    }
                    PrimaryButton("Try sample question") { onTrySample(lesson.sampleQuestion) }
                    lesson.linkedLab?.let { lab ->
                        OutlinedButton(onClick = { onOpenLab(lab) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Open live lab") }
                    }
                }
            }
        }
    }
}
