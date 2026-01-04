package com.example.smstransactiontracker

import android.content.Context
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.*


object SmsParser {
    fun parseMessage(
        sender: String,
        body: String,
        customRules: List<RegexRule>,
        categoryRules: List<CategoryRule>
    ): Transaction? {
        for (rule in customRules) {
            try {
                val regex = Regex(rule.pattern, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                val match = regex.find(body)

                if (match != null) {
                    // 1. Extract Amount using named group "amount"
                    val amountString = match.groups["amount"]?.value ?: "0.0"
                    val amount = amountString.replace(",", "").toDoubleOrNull() ?: 0.0

                    // 2. Extract Merchant using named group "merchant"
                    val rawMerchant = match.groups["merchant"]?.value ?: "Unknown"
                    // Clean up UPI strings if they contain slashes
                    val merchant = rawMerchant.split("\n")[0].substringAfterLast("/").trim()

                    // 3. Category detection
                    val category = detectCategory(merchant, categoryRules)

                    return Transaction(
                        sender = sender,
                        amount = amount,
                        type = rule.type, // Uses the type selected when rule was created
                        body = body,
                        timestamp = 0L,
                        merchant = merchant,
                        category = category
                    )
                }
            } catch (e: Exception) {
                // Prevents app crash if the user enters an invalid Regex string
                continue
            }
        }
        return null
    }

    private fun detectCategory(merchant: String, categoryRules: List<CategoryRule>): String {
        categoryRules.forEach { if (Regex(it.regex, RegexOption.IGNORE_CASE).containsMatchIn(merchant)) return it.name }
        return "Others"
    }
}

fun scanInbox(
    context: Context,
    db: AppDatabase,
    scope: CoroutineScope,
    rules: List<RegexRule>,
    catRules: List<CategoryRule>,
    start: Long,
    end: Long
) {
    scope.launch(Dispatchers.IO) {
        // Optional: Wipes existing transactions to prevent duplicates during testing
        db.transactionDao().clearAll()

        val uri = Uri.parse("content://sms/inbox")
        val projection = arrayOf("address", "body", "date")
        val selection = "date >= ? AND date <= ?"
        val args = arrayOf(start.toString(), end.toString())

        context.contentResolver.query(uri, projection, selection, args, "date DESC")?.use { cursor ->
            val addressIdx = cursor.getColumnIndex("address")
            val bodyIdx = cursor.getColumnIndex("body")
            val dateIdx = cursor.getColumnIndex("date")

            while (cursor.moveToNext()) {
                val sender = cursor.getString(addressIdx)
                val body = cursor.getString(bodyIdx)
                val timestamp = cursor.getLong(dateIdx)

                // Pass the data to your parser logic
                val txn = SmsParser.parseMessage(sender, body, rules, catRules)

                txn?.let {
                    db.transactionDao().insertTransaction(it.copy(timestamp = timestamp))
                }
            }
        }

        // Show completion message on the UI thread
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Inbox Scanned", Toast.LENGTH_SHORT).show()
        }
    }
}