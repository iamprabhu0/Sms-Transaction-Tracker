package com.example.smstransactiontracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material.icons.filled.AccountBalanceWallet // Core or Extended
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = NeonPink,
                    surface = DeepBlack,
                    background = DeepBlack
                ),
                // ADD THIS LINE TO CONNECT YOUR TYPOGRAPHY
                typography = AppTypography
            ) {
                Surface(color = DeepBlack) {
                    SmsTrackerApp()
                }
            }
        }
    }
}
@Composable
fun SmsTrackerApp() {
    val context = LocalContext.current
    val db = AppDatabase.getDatabase(context)
    val scope = rememberCoroutineScope()
    var currentScreen by remember { mutableStateOf("home") }

    // --- 1. PERMISSION HANDLING ---
    // State to track if permission is granted
    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    // Launcher to request permission from the user
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            hasSmsPermission = isGranted
        }
    )

    // Trigger permission request on first launch
    LaunchedEffect(Unit) {
        if (!hasSmsPermission) {
            launcher.launch(Manifest.permission.READ_SMS)
        }
    }

    // --- 2. DATA LOADING ---
    // We only collect these flows if permission is granted to avoid early trigger
    val transactions by db.transactionDao().getAllTransactions().collectAsState(initial = emptyList())
    val rules by db.transactionDao().getAllRules().collectAsState(initial = emptyList())
    val categories by db.transactionDao().getAllCategories().collectAsState(initial = emptyList())

    // --- 3. AUTO-SCAN LOGIC ---
    LaunchedEffect(hasSmsPermission, rules, categories) {
        // Only scan if we have permission AND rules exist
        if (hasSmsPermission && rules.isNotEmpty()) {
            val range = getCurrentMonthRange()
            scanInbox(
                context = context,
                db = db,
                scope = scope,
                rules = rules,
                catRules = categories,
                start = range.first,
                end = range.second
            )
        }
    }

    // --- 4. UI RENDERING ---
    if (hasSmsPermission) {
        Scaffold(
            containerColor = DeepBlack,
            bottomBar = {
                NavigationBar(containerColor = CardBlack) {
                    NavigationBarItem(
                        selected = currentScreen == "home",
                        onClick = { currentScreen = "home" },
                        icon = { Icon(Icons.Default.List, null) },
                        label = { Text("Transactions") }
                    )
                    NavigationBarItem(
                        selected = currentScreen == "rules",
                        onClick = { currentScreen = "rules" },
                        icon = { Icon(Icons.Default.Settings, null) },
                        label = { Text("Rules") }
                    )
                    NavigationBarItem(
                        selected = currentScreen == "categories",
                        onClick = { currentScreen = "categories" },
                        icon = { Icon(Icons.Default.Menu, null) },
                        label = { Text("Categories") }
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                when (currentScreen) {
                    "home" -> HomeScreen(transactions, rules, categories, db, scope)
                    "rules" -> RulesScreen(rules, db, scope)
                    "categories" -> CategoryScreen(db, scope)
                }
            }
        }
    } else {
        // Fallback UI if the user denies permission
        Box(
            modifier = Modifier.fillMaxSize().background(DeepBlack),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SMS Permission is required to track transactions", color = Color.White)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { launcher.launch(Manifest.permission.READ_SMS) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPink)
                ) {
                    Text("Grant Permission", color = Color.Black)
                }
            }
        }
    }
}

fun getCurrentMonthRange(): Pair<Long, Long> {
    val calendar = Calendar.getInstance()

    // Set to first day of month at 00:00:00
    calendar.set(Calendar.DAY_OF_MONTH, 1)
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    val start = calendar.timeInMillis

    // Set to last day of month at 23:59:59
    calendar.set(Calendar.DAY_OF_MONTH, calendar.getActualMaximum(Calendar.DAY_OF_MONTH))
    calendar.set(Calendar.HOUR_OF_DAY, 23)
    calendar.set(Calendar.MINUTE, 59)
    calendar.set(Calendar.SECOND, 59)
    val end = calendar.timeInMillis

    return Pair(start, end)
}
@Composable
fun HomeScreen(
    transactions: List<Transaction>,
    rules: List<RegexRule>,
    catRules: List<CategoryRule>,
    db: AppDatabase,
    scope: CoroutineScope
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val displayedTransactions = if (selectedCategory == null) {
        transactions
    } else {
        transactions.filter { it.category == selectedCategory }
    }

    val debitTransactions = transactions.filter { it.type == TransactionType.DEBIT }
    val totalSpent = debitTransactions.sumOf { it.amount }
    val categoryTotals = debitTransactions
        .groupBy { it.category }
        .mapValues { entry -> entry.value.sumOf { it.amount } }

    var expanded by remember { mutableStateOf(false) }
    val monthOptions = remember { (0..5).map { i -> Calendar.getInstance().apply { add(Calendar.MONTH, -i) }.let { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(it.time) } } }
    var selectedMonth by remember { mutableStateOf(monthOptions[0]) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            Text("Transactions", fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, color = NeonPink)

            if (selectedCategory != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    SuggestionChip(
                        onClick = { selectedCategory = null },
                        label = { Text("Filter: $selectedCategory", color = NeonPink) },
                        icon = { Icon(Icons.Default.Close, null, Modifier.size(14.dp), tint = NeonPink) },
                        border = BorderStroke(1.dp, NeonPink.copy(0.5f))
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            // Sync Row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedMonth, color = Color.White)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        monthOptions.forEach { month ->
                            DropdownMenuItem(text = { Text(month) }, onClick = { selectedMonth = month; expanded = false })
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    val range = calculateMonthRange(selectedMonth)
                    scanInbox(context, db, scope, rules, catRules, range.first, range.second)
                }, modifier = Modifier.background(NeonPink, RoundedCornerShape(12.dp))) {
                    Icon(Icons.Default.Refresh, null, tint = Color.Black)
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // Transactions List
        items(displayedTransactions) { TransactionItem(it) }

        // Category Summary (Styled like Transactions)
        item {
            if (categoryTotals.isNotEmpty()) {
                Spacer(Modifier.height(46.dp))
                Text("Tab to filter by Category", color = TextGray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardBlack),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                ) {
                    Column(Modifier.padding(16.dp)) {
                        categoryTotals.forEach { (category, amount) ->
                            val progressValue = if (totalSpent > 0f) (amount.toFloat() / totalSpent.toFloat()) else 0f
                            val percentage = (progressValue * 100).toInt()
                            val isSelected = selectedCategory == category

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCategory = if (isSelected) null else category }
                                    .padding(vertical = 12.dp)
                            ) {
                                // TOP ROW: Name and Amount
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) NeonPink else Color.White
                                    )
                                    Text(
                                        text = "₹${amount.toInt()}",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Black),
                                        color = Color.White
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                // BOTTOM ROW: The Bar and Percentage Label
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // THE BAR: Using weight(1f) makes it take all available middle space
                                    // THE BAR: Track color is now Transparent to hide the grey background
                                    LinearProgressIndicator(
                                        progress = { progressValue },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(10.dp), // Slightly thicker looks better with rounded corners
                                        color = NeonPink,
                                        trackColor = Color.Transparent,
                                        strokeCap = StrokeCap.Round, // This makes it rounded
                                        gapSize = 0.dp,               // Removes spacing
                                        drawStopIndicator = {}        // THIS removes the dot at the end
                                    )
                                    Spacer(Modifier.width(12.dp))

                                    // THE PERCENTAGE: Fixed width so the bars stay aligned
                                    Text(
                                        text = "$percentage%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextGray,
                                        modifier = Modifier.widthIn(min = 35.dp)
                                    )
                                }
                            }

                            if (category != categoryTotals.keys.last()) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            }
                        }
                    }
                }
            }
        }

        // --- FIXED TOTAL SPENT CARD ---
        // Now matches the look of a TransactionItem but slightly larger
        item {
            val displayAmount = if (selectedCategory == null) totalSpent else categoryTotals[selectedCategory] ?: 0.0

            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 40.dp),
                colors = CardDefaults.cardColors(containerColor = CardBlack),
                border = BorderStroke(1.5.dp, NeonPink.copy(alpha = 0.4f)), // Subtle Neon Border
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Small glowing indicator icon
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(NeonPink.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet, // Or use Icons.Default.Payments
                            contentDescription = "Total Spent",
                            tint = NeonPink,
                            modifier = Modifier.size(24.dp)
                        )                    }

                    Spacer(Modifier.width(16.dp))

                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (selectedCategory == null) "Total" else "$selectedCategory Total",
                            color = Color.White,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "₹${displayAmount.toInt()}",
                        color = Color.White, // Only the number is Pink now
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}
@Composable
fun TransactionItem(txn: Transaction) {
    // 1. State to track if this specific item is open
    var isExpanded by remember { mutableStateOf(false) }
    val dateStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(txn.timestamp))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { isExpanded = !isExpanded } // Toggle expansion on click
            .animateContentSize(), // Makes the "growing" look smooth
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardBlack)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Icon Box
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(NeonPink.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (txn.type == TransactionType.DEBIT)
                            Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = null,
                        tint = NeonPink,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Merchant & Category Info
                Column(Modifier.weight(1f)) {
                    Text(text = txn.merchant, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    Text(text = txn.category, color = NeonPink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(text = dateStr, color = TextGray, fontSize = 10.sp)
                }

                // Amount
                Text(
                    text = "₹${txn.amount.toInt()}",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    color = Color.White
                )
            }

            // 2. The Expanded Section (shows the matched regex/SMS body)
            if (isExpanded) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.5.dp, color = Color.DarkGray)
                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Original Message",
                    style = MaterialTheme.typography.labelSmall, // Uses Google Sans
                    color = NeonPink.copy(alpha = 0.8f) // Brighter pink for visibility
                )
                Text(
                    text = txn.body,
                    style = MaterialTheme.typography.bodySmall, // Uses Google Sans
                    color = Color.White.copy(alpha = 0.7f), // Ensure this is White/Grey, not Black
                    lineHeight = 16.sp
                )
            }
        }
    }
}

fun calculateMonthRange(filter: String): Pair<Long, Long> {
    val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val date = sdf.parse(filter) ?: return Pair(0L, System.currentTimeMillis())
    val cal = Calendar.getInstance().apply {
        time = date
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
    }
    val start = cal.timeInMillis
    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    cal.set(Calendar.HOUR_OF_DAY, 23)
    val end = cal.timeInMillis
    return Pair(start, end)
}