package com.walletz.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.walletz.app.util.CurrencyUtils

/**
 * Format input nominal secara langsung (ribuan dengan titik).
 *
 * - Digit dipotong di [CurrencyUtils.MAX_AMOUNT_DIGITS]; tidak pernah mengembalikan teks mentah.
 * - [isPaste] = true: bagian pecahan dibuang secara eksplisit ("1.500,50" -> 1.500), memakai aturan
 *   yang sama dengan parsing saat simpan. Saat mengetik biasa semua digit dipertahankan.
 */
fun formatLiveRupiahInput(raw: String, allowNegative: Boolean, isPaste: Boolean = false): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    // Toleransi awalan "Rp"/spasi sebelum minus ("Rp -50.000"), sama seperti parseAmountDetailed.
    val isNeg = allowNegative &&
        trimmed.replace(Regex("^[Rr][Pp]\\s*"), "").trimStart().startsWith("-")
    val source = if (isPaste) {
        CurrencyUtils.stripDecimalFraction(trimmed.replace(Regex("[^0-9.,]"), ""))
    } else {
        trimmed
    }
    val digits = source.replace(Regex("[^0-9]"), "")
    if (digits.isEmpty()) return if (isNeg) "-" else ""
    val cleanDigits = digits.trimStart('0').ifEmpty { "0" }.take(CurrencyUtils.MAX_AMOUNT_DIGITS)
    val num = cleanDigits.toLong()
    val formatted = CurrencyUtils.formatPlainNumber(num)
    return if (isNeg && num != 0L) "-$formatted" else if (isNeg) "-" else formatted
}

/** Hasil format field nominal: teks terformat dan posisi kursor di dalamnya. */
data class AmountInput(val text: String, val cursor: Int)

/**
 * Format [rawText] dan petakan kursor: kursor tetap berada setelah jumlah digit yang sama seperti
 * sebelum diformat (titik ribuan yang ditambah/dibuang tidak menggeser posisi edit).
 * Perubahan lebih dari satu karakter dibanding [previous] dianggap paste: kursor ke akhir.
 */
fun reformatAmountInput(rawText: String, cursor: Int, previous: String, allowNegative: Boolean): AmountInput {
    val isPaste = rawText.length - previous.length > 1
    val formatted = formatLiveRupiahInput(rawText, allowNegative, isPaste)
    if (isPaste) return AmountInput(formatted, formatted.length)

    val safeCursor = cursor.coerceIn(0, rawText.length)
    val before = rawText.substring(0, safeCursor)
    val digitsBefore = before.count { it in '0'..'9' }
    val minusBefore = allowNegative && formatted.startsWith("-") && before.contains('-')
    if (digitsBefore == 0) return AmountInput(formatted, if (minusBefore) 1 else 0)

    var seen = 0
    for (i in formatted.indices) {
        if (formatted[i] in '0'..'9') {
            seen++
            if (seen == digitsBefore) return AmountInput(formatted, i + 1)
        }
    }
    // Digit dipotong di batas maksimum: kursor di akhir.
    return AmountInput(formatted, formatted.length)
}

/**
 * State kursor untuk field nominal. Nilai teks dimiliki pemanggil; di sini hanya posisi kursor dari
 * input terakhir. Bila nilai diubah dari luar (Reset, preset) kursor kembali ke akhir.
 */
@Stable
class AmountInputState(initial: String) {
    private var lastProduced by mutableStateOf(initial)
    private var cursor by mutableStateOf(initial.length)

    fun textFieldValue(value: String): TextFieldValue {
        val pos = if (value == lastProduced) cursor.coerceIn(0, value.length) else value.length
        return TextFieldValue(text = value, selection = TextRange(pos))
    }

    fun onInput(
        incoming: TextFieldValue,
        previous: String,
        allowNegative: Boolean,
        onValueChange: (String) -> Unit
    ) {
        val result = reformatAmountInput(incoming.text, incoming.selection.end, previous, allowNegative)
        lastProduced = result.text
        cursor = result.cursor
        onValueChange(result.text)
    }
}
