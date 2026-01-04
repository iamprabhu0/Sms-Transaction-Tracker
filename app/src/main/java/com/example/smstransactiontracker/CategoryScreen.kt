package com.example.smstransactiontracker

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope

@Composable
fun CategoryScreen(db: AppDatabase, scope: CoroutineScope) {
    // 1. Ensure these are the local states being updated by the TextFields
    var catName by remember { mutableStateOf("") }
    var catRegex by remember { mutableStateOf("") }

    val categories by db.transactionDao().getAllCategories().collectAsState(initial = emptyList())

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("Merchant Regex", fontWeight = FontWeight.Bold, fontSize = 30.sp, color = NeonPink)
            Spacer(Modifier.height(16.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = CardBlack),
                border = BorderStroke(1.dp, NeonPink.copy(0.2f))
            ) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it }, // This updates the state
                        label = { Text("Category Name (e.g. Food)", color = TextGray) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = catRegex,
                        onValueChange = { catRegex = it }, // This updates the state
                        label = { Text("Merchant Regex (e.g. Swiggy)", color = TextGray) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            // 2. CRITICAL: Trim and check if blank
                            val finalName = catName.trim()
                            val finalRegex = catRegex.trim()

                            if (finalName.isNotEmpty() && finalRegex.isNotEmpty()) {
                                scope.launch(Dispatchers.IO) {
                                    // 3. Insert the actual values
                                    db.transactionDao().insertCategory(
                                        CategoryRule(name = finalName, regex = finalRegex)
                                    )
                                }
                                // Clear inputs
                                catName = ""
                                catRegex = ""
                            }
                        },
                        modifier = Modifier.align(Alignment.End).padding(top = 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPink)
                    ) {
                        Text("Save Category", color = Color.Black)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Saved Categories Rules",
                style = MaterialTheme.typography.labelMedium,
                color = TextGray
            )
            Spacer(Modifier.height(8.dp))
        }

        items(categories) { category ->
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = CardBlack)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        // Display the values exactly as they are in the database
                        Text(
                            text = category.name,
                            color = NeonPink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Pattern: ${category.regex}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp
                        )
                    }
                    IconButton(onClick = {
                        scope.launch(Dispatchers.IO) { db.transactionDao().deleteCategory(category) }
                    }) {
                        Icon(Icons.Default.Delete, null, tint = Color.Red.copy(0.7f))
                    }
                }
            }
        }
    }
}