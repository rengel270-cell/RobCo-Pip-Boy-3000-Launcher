package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.DataSubTab
import com.example.data.PipUiState
import com.example.ui.components.PipPanelBox
import com.example.ui.components.PipSubTabRow
import com.example.ui.theme.LocalPipPalette

@Composable
fun DataScreen(
    state: PipUiState,
    onSelectSubTab: (DataSubTab) -> Unit,
    onToggleQuest: (String) -> Unit,
    onAddQuest: (String, String) -> Unit,
    onDeleteQuest: (String) -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PipSubTabRow(
            items = DataSubTab.entries,
            selectedItem = state.dataSubTab,
            labelProvider = { it.label },
            onSelect = onSelectSubTab,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state.dataSubTab) {
                DataSubTab.MISIONES -> DataQuestsContent(
                    state = state,
                    onToggleQuest = onToggleQuest,
                    onAddQuest = onAddQuest,
                    onDeleteQuest = onDeleteQuest,
                )
                DataSubTab.NOTAS -> DataNotesContent(
                    state = state,
                    onAddNote = onAddNote,
                    onDeleteNote = onDeleteNote,
                )
                DataSubTab.REGISTRO -> DataLogsContent(state = state)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DataQuestsContent(
    state: PipUiState,
    onToggleQuest: (String) -> Unit,
    onAddQuest: (String, String) -> Unit,
    onDeleteQuest: (String) -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    var newTitle by remember { mutableStateOf("") }
    var newDetail by remember { mutableStateOf("") }

    PipPanelBox {
        Text("NUEVA MISIÓN / OBJETIVO", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = newTitle,
            onValueChange = { newTitle = it },
            singleLine = true,
            placeholder = { Text("Título de misión...", style = MaterialTheme.typography.labelMedium, color = palette.mid) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = primary,
                unfocusedTextColor = primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_quest_title"),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = newDetail,
            onValueChange = { newDetail = it },
            singleLine = true,
            placeholder = { Text("Detalle opcional...", style = MaterialTheme.typography.labelMedium, color = palette.mid) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = primary,
                unfocusedTextColor = primary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (newTitle.isNotBlank()) {
                    onAddQuest(newTitle, newDetail)
                    newTitle = ""
                    newDetail = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("btn_add_quest"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("REGISTRAR MISIÓN", style = MaterialTheme.typography.labelMedium)
        }
    }

    state.quests.forEach { quest ->
        PipPanelBox(highlighted = !quest.completed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = quest.completed,
                    onCheckedChange = { onToggleQuest(quest.id) },
                    colors = CheckboxDefaults.colors(
                        checkedColor = primary,
                        uncheckedColor = primary,
                        checkmarkColor = Color.Black,
                    ),
                    modifier = Modifier.testTag("checkbox_quest_${quest.id}"),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = quest.title.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (quest.completed) palette.mid else primary,
                        textDecoration = if (quest.completed) TextDecoration.LineThrough else TextDecoration.None,
                    )
                    Text(
                        text = quest.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                    )
                }
                IconButton(
                    onClick = { onDeleteQuest(quest.id) },
                    modifier = Modifier.testTag("btn_delete_quest_${quest.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Eliminar misión ${quest.title}",
                        tint = palette.mid,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DataNotesContent(
    state: PipUiState,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    PipPanelBox {
        Text("GRABAR HOLO-CINTA DE TEXTO", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            singleLine = true,
            placeholder = { Text("Encabezado...", style = MaterialTheme.typography.labelMedium, color = palette.mid) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = primary,
                unfocusedTextColor = primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_note_title"),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            minLines = 2,
            maxLines = 4,
            placeholder = { Text("Contenido de la nota...", style = MaterialTheme.typography.labelMedium, color = palette.mid) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = primary,
                unfocusedTextColor = primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_note_body"),
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (body.isNotBlank()) {
                    onAddNote(title, body)
                    title = ""
                    body = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("btn_add_note"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("GUARDAR HOLO-NOTA", style = MaterialTheme.typography.labelMedium)
        }
    }

    state.notes.forEach { note ->
        PipPanelBox {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleSmall, color = primary)
                    Text(note.timestamp, style = MaterialTheme.typography.labelSmall, color = palette.mid)
                }
                IconButton(
                    onClick = { onDeleteNote(note.id) },
                    modifier = Modifier.testTag("btn_delete_note_${note.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Eliminar nota ${note.title}",
                        tint = palette.mid,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(note.body, style = MaterialTheme.typography.bodyLarge, color = palette.bright)
        }
    }
}

@Composable
private fun DataLogsContent(state: PipUiState) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    PipPanelBox(highlighted = state.isDeefitBridgeEnabled) {
        val totalLogs = state.notifications.size + state.activeStatusNotifications.size
        Text(
            text = "SEÑALES DEEFIT & NOTIFICACIONES ($totalLogs)",
            style = MaterialTheme.typography.titleSmall,
            color = primary,
        )
        Spacer(Modifier.height(6.dp))
        if (state.notifications.isEmpty() && state.activeStatusNotifications.isEmpty()) {
            Text(
                text = if (state.isDeefitBridgeEnabled) {
                    "Puente activo. Esperando notificaciones de Deefit Pro o del sistema..."
                } else {
                    "Activa 'Pip-Boy Deefit Bridge' en STAT > VITALS o SYS para recibir notificaciones."
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.mid,
            )
        } else {
            state.activeStatusNotifications.forEach { active ->
                Text(
                    text = "[ACTIVO] ${if (active.isDeefitSource) "[DEEFIT] " else ""}${active.title}",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            state.notifications.forEach { notif ->
                Text(
                    text = "[${notif.time}] ${if (notif.isDeefitSource) "[DEEFIT] " else ""}${notif.title}: ${notif.text}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.bright,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }

    PipPanelBox {
        Text("REGISTRO DE EVENTOS ROBCO", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(6.dp))
        state.logs.forEach { entry ->
            Text(
                text = "[${entry.time}] ${entry.message}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.bright,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
    }
}
