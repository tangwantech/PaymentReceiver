package com.example.paymentreceiver.data

import java.util.regex.Pattern

object PaymentMessageParser {

    fun isValidSender(sender: String?): Boolean {
        if (sender.isNullOrBlank()) return false
        val s = sender.trim()
        return s.equals("MobileMoney", ignoreCase = true) || s.equals("OrangeMoney", ignoreCase = true)
    }

    fun isValidMessage(sender: String?, body: String?): Boolean {
        if (!isValidSender(sender) || body.isNullOrBlank()) return false
        val lower = body.lowercase()
        return lower.contains("you have received") ||
                lower.contains("cash in") ||
                lower.contains("cashin")
    }

    private fun isValidName(candidate: String): Boolean {
        if (candidate.isBlank()) return false
        if (!candidate.any { it.isLetter() }) return false
        val lower = candidate.lowercase()
        return lower != "mobile" && lower != "orange" && lower != "your" && lower != "you" && lower != "account"
    }

    fun extractSenderName(body: String): String {
        // Pattern 1: "initiated by <NAME> (<PHONE>)" or "initiated by <NAME>"
        val initPattern = Pattern.compile("(?i)initiated\\s+by\\s+([A-Za-z\\s.'-]+?)(?=\\s*\\(|\\s*\\d|\\s*on\\b|$)")
        val initMatcher = initPattern.matcher(body)
        if (initMatcher.find()) {
            val name = initMatcher.group(1)?.trim() ?: ""
            if (isValidName(name)) {
                return name
            }
        }

        // Pattern 2: "from <PHONE> <NAME>" e.g. "from 245454545 JOY STEVE"
        val fromPhoneNamePattern = Pattern.compile("(?i)\\bfrom\\b\\s+(?:\\+?237)?\\d{8,12}\\s+([A-Za-z\\s.'-]+?)(?=\\.|\\||$)")
        val fromPhoneNameMatcher = fromPhoneNamePattern.matcher(body)
        if (fromPhoneNameMatcher.find()) {
            val name = fromPhoneNameMatcher.group(1)?.trim() ?: ""
            if (isValidName(name)) {
                return name
            }
        }

        // Pattern 3: "from <NAME> (<PHONE>)" e.g. "from ANITA NEC (237...)"
        val fromIdx = body.indexOf("from ", ignoreCase = true)
        if (fromIdx != -1) {
            val afterFrom = body.substring(fromIdx + 5).trim()

            if (afterFrom.contains("(")) {
                val candidate = afterFrom.substringBefore("(").trim()
                if (isValidName(candidate)) {
                    return candidate
                }
            }

            val pattern = Pattern.compile("^([A-Za-z\\s.'-]+?)(?=\\s*(?:\\+?237)?(?:6\\d{8}|\\d{9,12})|\\||$)")
            val matcher = pattern.matcher(afterFrom)
            if (matcher.find()) {
                val candidate = matcher.group(1)?.trim() ?: ""
                if (isValidName(candidate)) {
                    return candidate
                }
            }
        }

        return ""
    }

    fun extractSenderNumber(body: String): String {
        val pattern = Pattern.compile("(?i)\\bfrom\\b.*?(?:\\+?237)?\\s*\\(?(\\d{8,12})\\)?")
        val matcher = pattern.matcher(body)
        if (matcher.find()) {
            var digits = matcher.group(1) ?: ""
            digits = digits.replace("+", "").replace("-", "").replace(" ", "")
            if (digits.startsWith("237") && digits.length == 12) {
                digits = digits.substring(3)
            }
            if (digits.length == 9) {
                return digits
            }
            if (digits.length == 12 && digits.startsWith("237")) {
                return digits.substring(3)
            }
        }

        val fallbackPattern = Pattern.compile("(?:\\+?237)?\\s*\\(?(\\d{8,12})\\)?")
        val fallbackMatcher = fallbackPattern.matcher(body)
        if (fallbackMatcher.find()) {
            var digits = fallbackMatcher.group(1) ?: ""
            digits = digits.replace("+", "").replace("-", "").replace(" ", "")
            if (digits.startsWith("237") && digits.length == 12) {
                digits = digits.substring(3)
            }
            return digits
        }

        return ""
    }

    fun extractAmount(body: String): String {
        val pattern1 = Pattern.compile("(?i)you\\s+have\\s+received\\s+(?:\\$)?([\\d,.]+)")
        val matcher1 = pattern1.matcher(body)
        if (matcher1.find()) {
            return matcher1.group(1)?.replace(",", "")?.trim() ?: ""
        }

        val pattern2 = Pattern.compile("(?i)(?:transaction\\s+)?amount\\s*[:=]?\\s*(?:\\$)?([\\d,.]+)")
        val matcher2 = pattern2.matcher(body)
        if (matcher2.find()) {
            return matcher2.group(1)?.replace(",", "")?.trim() ?: ""
        }

        return ""
    }

    private fun isValidTransactionId(candidate: String): Boolean {
        if (candidate.isBlank()) return false
        val cleanCandidate = candidate.replace("+", "").replace("-", "").trim()

        if (cleanCandidate.length == 9 || (cleanCandidate.length == 12 && cleanCandidate.startsWith("237"))) {
            return false
        }

        val lower = cleanCandidate.lowercase()
        if (lower == "is" || lower == "note" || lower == "alpha" || lower == "numeric") return false

        return true
    }

    fun extractTransactionId(body: String): String {
        val priorityPattern = Pattern.compile("(?i)(?:financial\\s+)?(?:transaction|txn|trans|tx)\\s*id\\s*[:=]?\\s*([a-zA-Z0-9._-]+)")
        val priorityMatcher = priorityPattern.matcher(body)
        while (priorityMatcher.find()) {
            val candidate = priorityMatcher.group(1)?.trim()?.trimEnd('.') ?: ""
            if (isValidTransactionId(candidate)) {
                return candidate
            }
        }

        val refPattern = Pattern.compile("(?i)ref(?:erence)?\\s*[:=]?\\s*([a-zA-Z0-9._-]+)")
        val refMatcher = refPattern.matcher(body)
        while (refMatcher.find()) {
            val candidate = refMatcher.group(1)?.trim()?.trimEnd('.') ?: ""
            if (isValidTransactionId(candidate)) {
                return candidate
            }
        }

        return ""
    }

    private fun cleanReasonText(text: String): String {
        var result = text
        result = result.replace("(?i)^(?:message\\s*[:=]?)?\\s*(?:from\\s+(?:the\\s+)?sender|the\\s+sender|sender)[:\\s]*".toRegex(), "").trim()
        result = result.replace("(?i)^(?:from\\s+(?:the\\s+)?sender|the\\s+sender|sender)[:\\s]*".toRegex(), "").trim()
        result = result.replace("(?i)(?:message\\s*[:=]?)?\\s*(?:from\\s+(?:the\\s+)?sender|the\\s+sender)[:\\s]*".toRegex(), "").trim()

        if (result.all { it == '.' || it == ':' || it == '-' || it == ';' || it.isWhitespace() }) {
            return ""
        }
        return result.trimEnd('.').trim()
    }

    fun extractReason(body: String): String {
        val priorityPattern = Pattern.compile("(?i)Message\\s*[:=]?\\s*(?:from\\s+)?(?:the\\s+)?sender\\s*[:=]?\\s*([^.\n;]*)")
        val priorityMatcher = priorityPattern.matcher(body)
        if (priorityMatcher.find()) {
            val captured = priorityMatcher.group(1)?.trim() ?: ""
            return cleanReasonText(captured)
        }

        val pattern = Pattern.compile("(?i)(?:reason|motif|note)\\s*[:=]\\s*([^.\n;]*)")
        val matcher = pattern.matcher(body)
        if (matcher.find()) {
            val captured = matcher.group(1)?.trim() ?: ""
            return cleanReasonText(captured)
        }

        return ""
    }

    fun parse(sender: String, body: String, timestamp: Long): PaymentMessage {
        val senderName = extractSenderName(body)
        val senderNumber = extractSenderNumber(body)
        val amount = extractAmount(body)
        val transactionId = extractTransactionId(body)
        val reason = extractReason(body)

        return PaymentMessage(
            sender = sender.trim(),
            body = body,
            timestamp = timestamp,
            senderNumber = senderNumber,
            senderName = senderName,
            amount = amount,
            transactionId = transactionId,
            reason = reason
        )
    }
}
