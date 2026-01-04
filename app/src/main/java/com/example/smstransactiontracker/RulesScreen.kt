package com.example.smstransactiontracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun RulesScreen(rules: List<RegexRule>, db: AppDatabase, scope: CoroutineScope) {
    var labelInput by remember { mutableStateOf("") }
    var patternInput by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(DeepBlack)) {
        LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            item {
                Text("Custom Rules", style = MaterialTheme.typography.displayLarge, color = NeonPink)
                Spacer(Modifier.height(16.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardBlack),
                    border = BorderStroke(1.dp, NeonPink.copy(alpha = 0.2f))
                ) {
                    Column(Modifier.padding(16.dp)) {
                        // NEW: Label Input
                        OutlinedTextField(
                            value = labelInput,
                            onValueChange = { labelInput = it },
                            label = { Text("Rule Label (e.g. Axis Bank)", color = TextGray) },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = Color.White)
                        )
                        Spacer(Modifier.height(8.dp))

                        // Pattern Input
                        OutlinedTextField(
                            value = patternInput,
                            onValueChange = { patternInput = it },
                            label = { Text("Regex Pattern", color = TextGray) },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = Color.White)
                        )
                        Text(
                            " Match 1 = Amount, Match 2 = Merchant",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonPink.copy(alpha = 0.6f),
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        Button(
                            onClick = {
                                // Create local copies of the strings to ensure thread safety
                                val finalLabel = labelInput.trim()
                                val finalPattern = patternInput.trim()

                                if (finalLabel.isNotEmpty() && finalPattern.isNotEmpty()) {
                                    scope.launch(Dispatchers.IO) {
                                        val newRule = RegexRule(
                                            label = finalLabel,
                                            pattern = finalPattern,
                                            type = TransactionType.DEBIT
                                        )
                                        db.transactionDao().insertRule(newRule)
                                    }
                                    // Clear inputs after launching the thread
                                    labelInput = ""
                                    patternInput = ""
                                }
                            },
                            modifier = Modifier.align(Alignment.End).padding(top = 12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPink)
                        ) {
                            Text("Add Rule", color = Color.Black)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            // Updated List Item
            items(rules, key = { it.id }) { rule ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBlack),
                    border = BorderStroke(0.5.dp, Color.Gray.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            // Show the Label prominently
                            Text(
                                text = if (rule.label.isBlank()) "Unnamed Rule" else rule.label,
                                color = NeonPink,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            // Show the Pattern smaller underneath
                            Text(
                                text = rule.pattern,
                                color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(onClick = {
                            scope.launch(Dispatchers.IO) { db.transactionDao().deleteRule(rule) }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = Color.Red.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }
}