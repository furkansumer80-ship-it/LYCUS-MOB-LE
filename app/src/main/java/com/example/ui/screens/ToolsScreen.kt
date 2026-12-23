package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.SafeMathEvaluator
import com.example.data.CustomShortcutEntity
import com.example.data.NoteEntity
import com.example.data.ReminderEntity
import com.example.data.RoutineEntity
import com.example.data.ShoppingItemEntity
import com.example.domain.TimerState
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun ToolsScreen(
    routines: List<RoutineEntity>,
    notes: List<NoteEntity>,
    shoppingItems: List<ShoppingItemEntity>,
    reminders: List<ReminderEntity>,
    shortcuts: List<CustomShortcutEntity>,
    timerState: TimerState,
    onRunRoutine: (RoutineEntity) -> Unit,
    onAddRoutine: (String, String, String) -> Unit,
    onDeleteRoutine: (RoutineEntity) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onAddShopping: (String) -> Unit,
    onToggleShopping: (ShoppingItemEntity) -> Unit,
    onDeleteShopping: (ShoppingItemEntity) -> Unit,
    onAddReminder: (String, String?) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onStartTimer: (Int, String) -> Unit,
    onToggleTimerPause: () -> Unit,
    onCancelTimer: () -> Unit,
    onAddShortcut: (String, String, Boolean) -> Unit,
    onToggleShortcutFavorite: (CustomShortcutEntity) -> Unit,
    onDeleteShortcut: (CustomShortcutEntity) -> Unit,
    onRunShortcutCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Rutinler", "Not & Liste", "Sayaç", "Kısayol")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Text(
                text = "Akıllı Araçlar",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)
            )

            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceLayer,
                contentColor = ElectricBlue,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> RoutinesTab(routines, onRunRoutine, onAddRoutine, onDeleteRoutine)
                1 -> ProductivityTab(
                    notes, shoppingItems, reminders,
                    onAddNote, onDeleteNote,
                    onAddShopping, onToggleShopping, onDeleteShopping,
                    onAddReminder, onToggleReminder, onDeleteReminder
                )
                2 -> TimerAndCalcTab(timerState, onStartTimer, onToggleTimerPause, onCancelTimer)
                3 -> ShortcutsTab(shortcuts, onAddShortcut, onToggleShortcutFavorite, onDeleteShortcut, onRunShortcutCommand)
            }
        }
    }
}

@Composable
private fun RoutinesTab(
    routines: List<RoutineEntity>,
    onRunRoutine: (RoutineEntity) -> Unit,
    onAddRoutine: (String, String, String) -> Unit,
    onDeleteRoutine: (RoutineEntity) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sesli Rutinler", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                OutlinedButton(
                    onClick = { showAdd = true },
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Yeni Rutin")
                }
            }
        }
        items(routines, key = { it.id }) { routine ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (routine.isBuiltIn) CyberViolet else ElectricBlue
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(routine.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Tetikleyici: “${routine.triggerPhrase}”", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                        Text(routine.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    IconButton(onClick = { onRunRoutine(routine) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Rutini çalıştır", tint = EmeraldPulse)
                    }
                    if (!routine.isBuiltIn) {
                        IconButton(onClick = { onDeleteRoutine(routine) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Rutini sil", tint = CoralAlert)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf("") }
        var commands by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = SurfaceElevated,
            title = { Text("Yeni Rutin Oluştur", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Rutin Adı") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = trigger,
                        onValueChange = { trigger = it },
                        label = { Text("Sesli Tetikleyici") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = commands,
                        onValueChange = { commands = it },
                        label = { Text("Komutlar (| ile ayır)") },
                        placeholder = { Text("müziği durdur|feneri aç") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddRoutine(name, trigger, commands)
                        showAdd = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = VoidBlack)
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun ProductivityTab(
    notes: List<NoteEntity>,
    shoppingItems: List<ShoppingItemEntity>,
    reminders: List<ReminderEntity>,
    onAddNote: (String) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onAddShopping: (String) -> Unit,
    onToggleShopping: (ShoppingItemEntity) -> Unit,
    onDeleteShopping: (ShoppingItemEntity) -> Unit,
    onAddReminder: (String, String?) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit
) {
    var noteInput by remember { mutableStateOf("") }
    var shopInput by remember { mutableStateOf("") }
    var remInput by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Shopping List
        item {
            SectionHeader(icon = Icons.Filled.ShoppingCart, title = "Alışveriş Listesi")
            AddRow(
                value = shopInput,
                onValueChange = { shopInput = it },
                placeholder = "Ürün ekle (ör. Süt)",
                onAdd = {
                    onAddShopping(shopInput)
                    shopInput = ""
                },
                tag = "add_shopping_input"
            )
        }
        if (shoppingItems.isEmpty()) {
            item { EmptyHint("Alışveriş listeniz boş. 'Süt ekle alışveriş listesine' diyebilirsiniz.") }
        } else {
            items(shoppingItems, key = { "shop_${it.id}" }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceLayer,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleShopping(item) }) {
                            Icon(
                                imageVector = if (item.isChecked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                contentDescription = "İşaretle",
                                tint = if (item.isChecked) EmeraldPulse else TextSecondary
                            )
                        }
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (item.isChecked) TextSecondary else TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteShopping(item) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = TextSecondary)
                        }
                    }
                }
            }
        }

        // Notes
        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(icon = Icons.Filled.StickyNote2, title = "Notlarım")
            AddRow(
                value = noteInput,
                onValueChange = { noteInput = it },
                placeholder = "Yeni not yazın...",
                onAdd = {
                    onAddNote(noteInput)
                    noteInput = ""
                },
                tag = "add_note_input"
            )
        }
        if (notes.isEmpty()) {
            item { EmptyHint("Henüz not yok. 'Not al: yarın toplantı' diyebilirsiniz.") }
        } else {
            items(notes, key = { "note_${it.id}" }) { note ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceLayer,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(note.content, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeleteNote(note) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Notu sil", tint = TextSecondary)
                        }
                    }
                }
            }
        }

        // Reminders
        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(icon = Icons.Filled.NotificationsActive, title = "Hatırlatıcılar")
            AddRow(
                value = remInput,
                onValueChange = { remInput = it },
                placeholder = "Hatırlatıcı ekle...",
                onAdd = {
                    onAddReminder(remInput, null)
                    remInput = ""
                },
                tag = "add_reminder_input"
            )
        }
        items(reminders, key = { "rem_${it.id}" }) { r ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onToggleReminder(r) }) {
                        Icon(
                            imageVector = if (r.isDone) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                            contentDescription = "Tamamlandı",
                            tint = if (r.isDone) EmeraldPulse else AmberGlow
                        )
                    }
                    Text(
                        text = r.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (r.isDone) TextSecondary else TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onDeleteReminder(r) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerAndCalcTab(
    timerState: TimerState,
    onStartTimer: (Int, String) -> Unit,
    onToggleTimerPause: () -> Unit,
    onCancelTimer: () -> Unit
) {
    var calcInput by remember { mutableStateOf("") }
    var calcResult by remember { mutableStateOf("") }
    var unitInput by remember { mutableStateOf("10") }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(icon = Icons.Filled.Timer, title = "Pomodoro & Zamanlayıcı")
                    if (timerState.isRunning) {
                        Text(
                            text = "${timerState.label} • ${String.format("%02d:%02d", timerState.remainingSeconds / 60, timerState.remainingSeconds % 60)}",
                            style = MaterialTheme.typography.displayMedium,
                            color = ElectricBlue
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onToggleTimerPause) {
                                Text(if (timerState.isPaused) "Devam" else "Duraklat")
                            }
                            OutlinedButton(onClick = onCancelTimer) {
                                Text("İptal", color = CoralAlert)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onStartTimer(25 * 60, "Pomodoro") },
                                modifier = Modifier.weight(1f)
                            ) { Text("25 dk") }
                            OutlinedButton(
                                onClick = { onStartTimer(45 * 60, "Ders Çalışma") },
                                modifier = Modifier.weight(1f)
                            ) { Text("45 dk") }
                            OutlinedButton(
                                onClick = { onStartTimer(5 * 60, "Kısa Mola") },
                                modifier = Modifier.weight(1f)
                            ) { Text("5 dk") }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(icon = Icons.Filled.Calculate, title = "Hızlı Hesaplama")
                    OutlinedTextField(
                        value = calcInput,
                        onValueChange = {
                            calcInput = it
                            val v = SafeMathEvaluator.evaluate(it)
                            calcResult = if (v != null) "= ${SafeMathEvaluator.formatNumber(v)}" else ""
                        },
                        placeholder = { Text("Ör: (125 * 4) + 50") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = SubtleBorder
                        )
                    )
                    if (calcResult.isNotBlank()) {
                        Text(calcResult, style = MaterialTheme.typography.headlineMedium, color = EmeraldPulse)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Birim Dönüştürücü", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(
                        value = unitInput,
                        onValueChange = { unitInput = it },
                        label = { Text("Değer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val v = unitInput.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val kmToMi = SafeMathEvaluator.convertUnit(v, "km", "mi")?.first ?: 0.0
                    val kgToLb = SafeMathEvaluator.convertUnit(v, "kg", "lb")?.first ?: 0.0
                    val cToF = SafeMathEvaluator.convertUnit(v, "C", "F")?.first ?: 0.0
                    Text("$v km = ${SafeMathEvaluator.formatNumber(kmToMi)} mil", color = ElectricBlue, style = MaterialTheme.typography.bodyLarge)
                    Text("$v kg = ${SafeMathEvaluator.formatNumber(kgToLb)} lb", color = CyberViolet, style = MaterialTheme.typography.bodyLarge)
                    Text("$v °C = ${SafeMathEvaluator.formatNumber(cToF)} °F", color = AmberGlow, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun ShortcutsTab(
    shortcuts: List<CustomShortcutEntity>,
    onAddShortcut: (String, String, Boolean) -> Unit,
    onToggleFavorite: (CustomShortcutEntity) -> Unit,
    onDelete: (CustomShortcutEntity) -> Unit,
    onRun: (String) -> Unit
) {
    var alias by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Özel Komut Takma Adı", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedTextField(
                        value = alias,
                        onValueChange = { alias = it },
                        label = { Text("Söylediğiniz ifade (ör. spor vakti)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        label = { Text("Çalışacak komut (ör. spotify aç ve sesi yüzde 80 yap)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (alias.isNotBlank() && target.isNotBlank()) {
                                onAddShortcut(alias, target, true)
                                alias = ""
                                target = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = VoidBlack)
                    ) {
                        Text("Kısayol Ekle")
                    }
                }
            }
        }
        items(shortcuts, key = { it.id }) { s ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onToggleFavorite(s) }) {
                        Icon(
                            imageVector = if (s.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "Favori",
                            tint = if (s.isFavorite) AmberGlow else TextSecondary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("“${s.aliasPhrase}”", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                        Text(s.targetCommand, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    IconButton(onClick = { onRun(s.targetCommand) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Çalıştır", tint = EmeraldPulse)
                    }
                    IconButton(onClick = { onDelete(s) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    }
}

@Composable
private fun AddRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onAdd: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .testTag(tag),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricBlue,
                unfocusedBorderColor = SubtleBorder
            )
        )
        Button(
            onClick = onAdd,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = VoidBlack),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Ekle")
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
    )
}
