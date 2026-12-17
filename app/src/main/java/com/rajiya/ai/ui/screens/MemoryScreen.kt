package com.rajiya.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajiya.ai.state.RajiyaUiState
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.VoidBlack

@Composable
fun MemoryScreen(
    uiState: RajiyaUiState,
    onAddMemory: (category: String, content: String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onAddRoutine: (title: String, timeHint: String) -> Unit,
    onToggleRoutine: (String) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf("Profile") }
    var memoryInput by remember { mutableStateOf("") }
    var routineTitle by remember { mutableStateOf("") }
    var routineTime by remember { mutableStateOf("") }

    JarvisBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ArcCyan
                    )
                }
                Column {
                    Text(
                        text = "MEMORY & ROUTINE",
                        style = MaterialTheme.typography.titleMedium,
                        color = ArcCyan
                    )
                    Text(
                        text = "SAGOR remembers these across chats & live voice",
                        fontSize = 11.sp,
                        color = InkSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Personal Memory Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "PERSONAL MEMORY (NAME, PREFERENCES, NOTES)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Profile", "Preference", "Note").forEach { cat ->
                                val selected = selectedCategory == cat
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) ArcCyan.copy(alpha = 0.2f) else VoidBlack.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorder),
                                    modifier = Modifier.clickable { selectedCategory = cat }
                                ) {
                                    Text(
                                        text = cat,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) ArcCyan else InkSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = memoryInput,
                            onValueChange = { memoryInput = it },
                            placeholder = {
                                Text("e.g. আমার নাম সাগর / I prefer concise Bangla replies", fontSize = 12.sp, color = InkSecondary)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArcCyan,
                                unfocusedBorderColor = HudBorder,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                                focusedContainerColor = VoidBlack.copy(alpha = 0.65f),
                                unfocusedContainerColor = VoidBlack.copy(alpha = 0.65f)
                            )
                        )

                        Button(
                            onClick = {
                                if (memoryInput.isNotBlank()) {
                                    onAddMemory(selectedCategory, memoryInput)
                                    memoryInput = ""
                                }
                            },
                            enabled = memoryInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArcCyan,
                                contentColor = VoidBlack
                            )
                        ) {
                            Text("Save Memory", fontWeight = FontWeight.Bold)
                        }

                        if (uiState.personalMemories.isEmpty()) {
                            Text(
                                text = "No memories saved yet. You can also tell SAGOR in chat/voice: \"আমার নাম ... মনে রেখো\".",
                                fontSize = 12.sp,
                                color = InkSecondary
                            )
                        } else {
                            uiState.personalMemories.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = VoidBlack.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, HudBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.category.uppercase(),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ArcCyan
                                            )
                                            Text(
                                                text = item.content,
                                                fontSize = 13.sp,
                                                color = InkPrimary
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteMemory(item.id) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete memory",
                                                tint = InkSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Daily Routine Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "DAILY ROUTINE & TASKS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )

                        OutlinedTextField(
                            value = routineTitle,
                            onValueChange = { routineTitle = it },
                            placeholder = { Text("Task (e.g. সকালের ব্যায়াম / কোডিং প্র্যাকটিস)", fontSize = 12.sp, color = InkSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArcCyan,
                                unfocusedBorderColor = HudBorder,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                                focusedContainerColor = VoidBlack.copy(alpha = 0.65f),
                                unfocusedContainerColor = VoidBlack.copy(alpha = 0.65f)
                            )
                        )

                        OutlinedTextField(
                            value = routineTime,
                            onValueChange = { routineTime = it },
                            placeholder = { Text("Time (optional, e.g. 07:30 AM)", fontSize = 12.sp, color = InkSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArcCyan,
                                unfocusedBorderColor = HudBorder,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                                focusedContainerColor = VoidBlack.copy(alpha = 0.65f),
                                unfocusedContainerColor = VoidBlack.copy(alpha = 0.65f)
                            )
                        )

                        Button(
                            onClick = {
                                if (routineTitle.isNotBlank()) {
                                    onAddRoutine(routineTitle, routineTime)
                                    routineTitle = ""
                                    routineTime = ""
                                }
                            },
                            enabled = routineTitle.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldReady,
                                contentColor = VoidBlack
                            )
                        ) {
                            Text("Add to Routine", fontWeight = FontWeight.Bold)
                        }

                        if (uiState.dailyRoutines.isEmpty()) {
                            Text(
                                text = "No routine tasks yet.",
                                fontSize = 12.sp,
                                color = InkSecondary
                            )
                        } else {
                            uiState.dailyRoutines.forEach { task ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = VoidBlack.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (task.isDone) EmeraldReady.copy(alpha = 0.4f) else HudBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleRoutine(task.id) }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = task.isDone,
                                            onCheckedChange = { onToggleRoutine(task.id) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = EmeraldReady,
                                                uncheckedColor = ArcCyan,
                                                checkmarkColor = VoidBlack
                                            )
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                fontSize = 13.sp,
                                                color = if (task.isDone) InkSecondary else InkPrimary,
                                                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            if (task.timeHint.isNotBlank()) {
                                                Text(
                                                    text = task.timeHint,
                                                    fontSize = 11.sp,
                                                    color = ArcCyan
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteRoutine(task.id) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete routine",
                                                tint = InkSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
