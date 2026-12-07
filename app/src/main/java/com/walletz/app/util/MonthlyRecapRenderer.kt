package com.walletz.app.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.res.ResourcesCompat
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.TransactionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders a 1080x1350 (4:5) Apple Keynote / Spotify Wrapped-style Monthly Recap PNG locally
 * using Android Canvas with full auto-fit typography (zero clipped text), real daily sparkline,
 * Top-4 segmented category bar, and automatic WWDC25 Dark OLED / Light Mode theming.
 */
object MonthlyRecapRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    data class CategorySlice(
        val key: String,
        val displayName: String,
        val amount: Long,
        val percent: Int,
        val colorInt: Int
    )

    data class MonthlyRecapData(
        val monthTitle: String,
        val netCashflow: Long,
        val totalIncome: Long,
        val totalExpense: Long,
        val savingsRatePercent: Int?,
        val dailySpendSeries: List<Float>, // normalized 0f..1f across days of month
        val topCategories: List<CategorySlice>,
        val dailyAverage: Long,
        val zeroSpendDays: Int
    )

    fun computeData(
        transactions: List<TransactionEntity>,
        anchorMillis: Long,
        isIndonesian: Boolean,
        isDark: Boolean
    ): MonthlyRecapData {
        val cal = Calendar.getInstance().apply { timeInMillis = anchorMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)

        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startMs = cal.timeInMillis
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val today = Calendar.getInstance()
        val isCurrentMonth = today.get(Calendar.YEAR) == year && today.get(Calendar.MONTH) == month
        val daysChecked = if (isCurrentMonth) today.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1) else daysInMonth

        cal.add(Calendar.MONTH, 1)
        val endMs = cal.timeInMillis

        val monthTx = transactions.filter { tx ->
            tx.timestamp in startMs until endMs && tx.type != CategoryCatalog.TYPE_TRANSFER
        }
        val summary = BalanceCalculator.calculateSummary(monthTx)
        val savingsRate = if (summary.income > 0L) {
            (((summary.income - summary.expense).toDouble() / summary.income.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(-999, 100)
        } else {
            null
        }

        val expenses = monthTx.filter { it.type == CategoryCatalog.TYPE_EXPENSE }
        val dayBuckets = LongArray(daysChecked)
        val dayCal = Calendar.getInstance()
        for (tx in expenses) {
            dayCal.timeInMillis = tx.timestamp
            val dom = dayCal.get(Calendar.DAY_OF_MONTH) - 1
            if (dom in 0 until daysChecked) {
                dayBuckets[dom] += tx.amount
            }
        }
        val zeroSpendDays = dayBuckets.count { it == 0L }
        val dailyAverage = if (daysChecked > 0) summary.expense / daysChecked else 0L

        // Smooth downsampled series (up to 10 points) for an elegant curve
        val bucketCount = daysChecked.coerceIn(2, 10)
        val grouped = FloatArray(bucketCount)
        for (i in 0 until daysChecked) {
            val b = ((i * bucketCount) / daysChecked).coerceIn(0, bucketCount - 1)
            grouped[b] += dayBuckets[i].toFloat()
        }
        val maxVal = grouped.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val normalizedSeries = grouped.map { (it / maxVal).coerceIn(0f, 1f) }

        val byCat = expenses
            .groupBy { CategoryCatalog.normalizeCategory(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .take(4)

        val palette = if (isDark) {
            intArrayOf(
                Color.parseColor("#FF9F0A"),
                Color.parseColor("#FF453A"),
                Color.parseColor("#0A84FF"),
                Color.parseColor("#FF375F")
            )
        } else {
            intArrayOf(
                Color.parseColor("#FF9500"),
                Color.parseColor("#FF3B30"),
                Color.parseColor("#007AFF"),
                Color.parseColor("#FF2D55")
            )
        }

        val totalExpD = summary.expense.coerceAtLeast(1L).toDouble()
        val topCategories = byCat.mapIndexed { idx, (key, amt) ->
            CategorySlice(
                key = key,
                displayName = CategoryCatalog.displayCategoryShort(key, isIndonesian),
                amount = amt,
                percent = ((amt.toDouble() / totalExpD) * 100.0).roundToInt().coerceAtLeast(1),
                colorInt = palette[idx % palette.size]
            )
        }

        val locale = if (isIndonesian) Locale("in", "ID") else Locale.US
        val titleCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val monthTitle = SimpleDateFormat("MMMM yyyy", locale).format(titleCal.time)

        return MonthlyRecapData(
            monthTitle = monthTitle,
            netCashflow = summary.balance,
            totalIncome = summary.income,
            totalExpense = summary.expense,
            savingsRatePercent = savingsRate,
            dailySpendSeries = normalizedSeries,
            topCategories = topCategories,
            dailyAverage = dailyAverage,
            zeroSpendDays = zeroSpendDays
        )
    }

    fun renderAndSaveToGallery(
        context: Context,
        transactions: List<TransactionEntity>,
        anchorMillis: Long,
        isIndonesian: Boolean,
        isDark: Boolean
    ): Result<String> {
        return runCatching {
            val data = computeData(transactions, anchorMillis, isIndonesian, isDark)
            val bitmap = renderBitmap(context, data, isIndonesian, isDark)
            try {
                val cal = Calendar.getInstance().apply { timeInMillis = anchorMillis }
                val stamp = SimpleDateFormat("yyyyMM", Locale.US).format(cal.time)
                val themeTag = if (isDark) "Dark" else "Light"
                val fileName = "Walletz_Recap_${stamp}_${themeTag}_${System.currentTimeMillis() % 10000}.png"
                saveBitmapToPictures(context, bitmap, fileName)
                fileName
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun fitTextSize(paint: Paint, text: String, maxWidth: Float, maxSize: Float, minSize: Float): Float {
        var size = maxSize
        paint.textSize = size
        while (paint.measureText(text) > maxWidth && size > minSize) {
            size -= 2f
            paint.textSize = size
        }
        return size
    }

    private fun ellipsize(paint: Paint, text: String, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private fun renderBitmap(
        context: Context,
        data: MonthlyRecapData,
        isIndonesian: Boolean,
        isDark: Boolean
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val sfBold = runCatching { ResourcesCompat.getFont(context, R.font.sf_pro_display_bold) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val sfSemi = runCatching { ResourcesCompat.getFont(context, R.font.sf_pro_text_semibold) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val sfMedium = runCatching { ResourcesCompat.getFont(context, R.font.sf_pro_text_medium) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val sfRegular = runCatching { ResourcesCompat.getFont(context, R.font.sf_pro_text_regular) }.getOrNull()
            ?: Typeface.SANS_SERIF

        // WWDC25 Dark OLED vs Light Mode Palette
        val bgColor = if (isDark) Color.parseColor("#000000") else Color.parseColor("#F2F2F7")
        val cardColor = if (isDark) Color.parseColor("#1C1C1E") else Color.parseColor("#FFFFFF")
        val cardBorderColor = if (isDark) Color.argb(38, 255, 255, 255) else Color.argb(20, 0, 0, 0)
        val textPrimary = if (isDark) Color.parseColor("#FFFFFF") else Color.parseColor("#000000")
        val textSecondary = if (isDark) Color.argb(165, 235, 235, 245) else Color.parseColor("#6B7280")
        val textMuted = if (isDark) Color.argb(120, 235, 235, 245) else Color.parseColor("#8E8E93")
        val blueAccent = if (isDark) Color.parseColor("#0A84FF") else Color.parseColor("#007AFF")
        val greenAccent = if (isDark) Color.parseColor("#30D158") else Color.parseColor("#34C759")
        val redAccent = if (isDark) Color.parseColor("#FF453A") else Color.parseColor("#FF3B30")

        // 1. Background + Ambient Aurora Glow Orbs
        canvas.drawColor(bgColor)
        val orb1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.78f, HEIGHT * 0.24f, 440f,
                intArrayOf(
                    Color.argb(if (isDark) 78 else 48, Color.red(blueAccent), Color.green(blueAccent), Color.blue(blueAccent)),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(WIDTH * 0.78f, HEIGHT * 0.24f, 440f, orb1)

        val orb2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.20f, HEIGHT * 0.72f, 420f,
                intArrayOf(
                    Color.argb(if (isDark) 62 else 42, Color.red(greenAccent), Color.green(greenAccent), Color.blue(greenAccent)),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(WIDTH * 0.20f, HEIGHT * 0.72f, 420f, orb2)

        val padX = 72f
        val cardW = WIDTH - padX * 2f

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = cardBorderColor
        }

        // 2. Top Header: WALLETZ RECAP pill + Savings Rate pill + Centered Month Title
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.argb(190, 36, 36, 40) else Color.argb(230, 255, 255, 255)
        }
        val brandRect = RectF(padX, 68f, padX + 278f, 126f)
        canvas.drawRoundRect(brandRect, 29f, 29f, pillBg)
        canvas.drawRoundRect(brandRect, 29f, 29f, borderPaint)

        val pillLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 24f
            typeface = sfSemi
        }
        canvas.drawText("WALLETZ RECAP", padX + 34f, 105f, pillLabelPaint)

        data.savingsRatePercent?.let { rate ->
            val savedLabel = if (rate >= 0) {
                if (isIndonesian) "+$rate% Hemat" else "+$rate% Saved"
            } else {
                "$rate%"
            }
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (rate >= 0) greenAccent else redAccent
            }
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark && rate >= 0) Color.parseColor("#000000") else Color.parseColor("#FFFFFF")
                textSize = 26f
                typeface = sfBold
            }
            val bw = badgeTextPaint.measureText(savedLabel) + 54f
            val badgeRect = RectF(WIDTH - padX - bw, 68f, WIDTH - padX, 126f)
            canvas.drawRoundRect(badgeRect, 29f, 29f, badgePaint)
            canvas.drawText(savedLabel, badgeRect.left + 27f, 106f, badgeTextPaint)
        }

        val monthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            typeface = sfBold
            textAlign = Paint.Align.CENTER
        }
        fitTextSize(monthPaint, data.monthTitle, cardW, 74f, 48f)
        canvas.drawText(data.monthTitle, WIDTH / 2f, 226f, monthPaint)

        // 3. Hero Net Cashflow Card + Mini Sparkline
        val heroRect = RectF(padX, 272f, WIDTH - padX, 656f)
        canvas.drawRoundRect(heroRect, 42f, 42f, cardPaint)
        canvas.drawRoundRect(heroRect, 42f, 42f, borderPaint)

        val centerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 26f
            typeface = sfMedium
            textAlign = Paint.Align.CENTER
        }
        val isExpenseOnlyMonth = data.totalIncome == 0L && data.totalExpense > 0L
        val heroLabel = when {
            isExpenseOnlyMonth -> if (isIndonesian) "TOTAL PENGELUARAN" else "TOTAL SPENT"
            else -> if (isIndonesian) "ARUS KAS BERSIH" else "NET CASHFLOW"
        }
        canvas.drawText(
            heroLabel,
            WIDTH / 2f,
            332f,
            centerLabelPaint
        )

        val netText = when {
            isExpenseOnlyMonth -> CurrencyUtils.formatRupiah(data.totalExpense)
            data.netCashflow > 0L -> "+${CurrencyUtils.formatRupiah(data.netCashflow)}"
            else -> CurrencyUtils.formatRupiah(data.netCashflow)
        }
        val heroValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            typeface = sfBold
            textAlign = Paint.Align.CENTER
        }
        fitTextSize(heroValPaint, netText, cardW - 72f, 76f, 44f)
        canvas.drawText(netText, WIDTH / 2f, 424f, heroValPaint)

        // Income & Expense sub-row
        val halfW = (cardW - 88f) / 2f
        val incText = "↑  ${CurrencyUtils.formatRupiah(data.totalIncome)}"
        val expText = "↓  ${CurrencyUtils.formatRupiah(data.totalExpense)}"
        val subNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sfSemi
            textAlign = Paint.Align.CENTER
        }
        val incSize = fitTextSize(subNumPaint, incText, halfW, 30f, 20f)
        val expSize = fitTextSize(subNumPaint, expText, halfW, 30f, 20f)
        subNumPaint.textSize = minOf(incSize, expSize)

        val subLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 22f
            typeface = sfRegular
            textAlign = Paint.Align.CENTER
        }
        val leftCenterX = heroRect.left + cardW * 0.28f
        val rightCenterX = heroRect.left + cardW * 0.72f
        canvas.drawText(if (isIndonesian) "Pemasukan" else "Income", leftCenterX, 476f, subLblPaint)
        subNumPaint.color = greenAccent
        canvas.drawText(incText, leftCenterX, 514f, subNumPaint)

        canvas.drawText(if (isIndonesian) "Pengeluaran" else "Expense", rightCenterX, 476f, subLblPaint)
        subNumPaint.color = redAccent
        canvas.drawText(expText, rightCenterX, 514f, subNumPaint)

        // Smooth glowing blue mini sparkline inside hero card
        val sparkLeft = heroRect.left + 44f
        val sparkRight = heroRect.right - 44f
        val sparkTop = 548f
        val sparkBottom = 626f
        val pts = data.dailySpendSeries.ifEmpty { listOf(0.2f, 0.4f, 0.3f, 0.6f, 0.5f) }
        val stepX = (sparkRight - sparkLeft) / max(1, pts.size - 1)
        val linePath = Path()
        val fillPath = Path()
        var px = sparkLeft
        var py = sparkBottom - pts[0] * (sparkBottom - sparkTop)
        linePath.moveTo(px, py)
        for (i in 1 until pts.size) {
            val cx = sparkLeft + i * stepX
            val cy = sparkBottom - pts[i] * (sparkBottom - sparkTop)
            val mx = (px + cx) * 0.5f
            linePath.cubicTo(mx, py, mx, cy, cx, cy)
            px = cx
            py = cy
        }
        fillPath.addPath(linePath)
        fillPath.lineTo(sparkRight, sparkBottom + 8f)
        fillPath.lineTo(sparkLeft, sparkBottom + 8f)
        fillPath.close()

        val sparkFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, sparkTop, 0f, sparkBottom + 8f,
                Color.argb(if (isDark) 95 else 65, Color.red(blueAccent), Color.green(blueAccent), Color.blue(blueAccent)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(fillPath, sparkFillPaint)
        val sparkStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = blueAccent
        }
        canvas.drawPath(linePath, sparkStrokePaint)

        // 4. Top Spending Card (Segmented Multi-Color Bar + 2x2 Legend)
        val topRect = RectF(padX, 688f, WIDTH - padX, 976f)
        canvas.drawRoundRect(topRect, 42f, 42f, cardPaint)
        canvas.drawRoundRect(topRect, 42f, 42f, borderPaint)

        val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 36f
            typeface = sfBold
        }
        canvas.drawText(
            if (isIndonesian) "Pengeluaran Terbesar" else "Top Spending",
            topRect.left + 44f,
            754f,
            secTitlePaint
        )

        val barLeft = topRect.left + 44f
        val barRight = topRect.right - 44f
        val barTop = 782f
        val barBottom = 816f
        val barW = barRight - barLeft
        val slices = data.topCategories

        if (slices.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textSecondary
                textSize = 28f
                typeface = sfRegular
            }
            canvas.drawText(
                if (isIndonesian) "Belum ada pengeluaran bulan ini" else "No expenses recorded this month",
                barLeft,
                880f,
                emptyPaint
            )
        } else {
            val sumPct = slices.sumOf { it.percent }.coerceAtLeast(1).toFloat()
            val segGap = 8f
            val usableBarW = (barW - segGap * (slices.size - 1)).coerceAtLeast(40f)
            var curX = barLeft
            val segPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            slices.forEach { slice ->
                val sw = (usableBarW * (slice.percent / sumPct)).coerceAtLeast(20f)
                segPaint.color = slice.colorInt
                canvas.drawRoundRect(RectF(curX, barTop, curX + sw, barBottom), 12f, 12f, segPaint)
                curX += sw + segGap
            }

            // 2x2 Legend Grid (auto-ellipsized so ZERO overlap!)
            val colGap = 28f
            val colW = (barW - colGap) / 2f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val catPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textPrimary
                textSize = 25f
                typeface = sfMedium
            }
            val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textSecondary
                textSize = 23f
                typeface = sfRegular
                textAlign = Paint.Align.RIGHT
            }

            slices.forEachIndexed { idx, slice ->
                val col = idx % 2
                val row = idx / 2
                val x0 = barLeft + col * (colW + colGap)
                val yBase = 882f + row * 56f

                dotPaint.color = slice.colorInt
                canvas.drawCircle(x0 + 10f, yBase - 8f, 10f, dotPaint)

                val pctStr = "(${slice.percent}%)"
                val pctW = pctPaint.measureText(pctStr)
                canvas.drawText(pctStr, x0 + colW, yBase, pctPaint)

                val labelMaxW = (colW - 30f - pctW - 12f).coerceAtLeast(60f)
                val rawEntry = "${slice.displayName} · ${CurrencyUtils.formatRupiah(slice.amount)}"
                val fitted = ellipsize(catPaint, rawEntry, labelMaxW)
                canvas.drawText(fitted, x0 + 30f, yBase, catPaint)
            }
        }

        // 5. Bottom Two-Column Insight Cards (Daily Average + Zero-Spend Days)
        val gap = 26f
        val halfCardW = (cardW - gap) / 2f
        val rowTop = 1012f
        val rowBottom = 1216f

        val leftCard = RectF(padX, rowTop, padX + halfCardW, rowBottom)
        val rightCard = RectF(padX + halfCardW + gap, rowTop, WIDTH - padX, rowBottom)
        canvas.drawRoundRect(leftCard, 38f, 38f, cardPaint)
        canvas.drawRoundRect(leftCard, 38f, 38f, borderPaint)
        canvas.drawRoundRect(rightCard, 38f, 38f, cardPaint)
        canvas.drawRoundRect(rightCard, 38f, 38f, borderPaint)

        val insLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 26f
            typeface = sfMedium
        }
        canvas.drawText(
            if (isIndonesian) "Rata-rata Harian" else "Daily Average",
            leftCard.left + 36f,
            rowTop + 68f,
            insLblPaint
        )
        val avgValText = CurrencyUtils.formatRupiah(data.dailyAverage)
        val insValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            typeface = sfBold
        }
        fitTextSize(insValPaint, avgValText, halfCardW - 72f, 46f, 26f)
        canvas.drawText(avgValText, leftCard.left + 36f, rowTop + 144f, insValPaint)

        val rightLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 26f
            typeface = sfMedium
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (isIndonesian) "Hari Tanpa Jajan" else "Zero-Spend Days",
            rightCard.centerX(),
            rowTop + 68f,
            rightLblPaint
        )
        val zeroValText = if (isIndonesian) "${data.zeroSpendDays} hari" else "${data.zeroSpendDays} days"
        val zeroValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = greenAccent
            typeface = sfBold
            textAlign = Paint.Align.CENTER
        }
        fitTextSize(zeroValPaint, zeroValText, halfCardW - 56f, 52f, 30f)
        canvas.drawText(zeroValText, rightCard.centerX(), rowTop + 146f, zeroValPaint)

        // 6. Clean Minimalist Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 24f
            typeface = sfMedium
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (isIndonesian) "Walletz · Rekap 100% Offline" else "Walletz · 100% Offline Recap",
            WIDTH / 2f,
            1294f,
            footerPaint
        )

        return bitmap
    }

    private fun saveBitmapToPictures(context: Context, bitmap: Bitmap, fileName: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Walletz")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Failed to create MediaStore entry")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("Failed to compress PNG")
                }
            } ?: error("Failed to open output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }
}
