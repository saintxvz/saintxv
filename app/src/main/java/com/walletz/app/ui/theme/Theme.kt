package com.walletz.app.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.ui.hig.HigType
import com.walletz.app.ui.hig.tabular
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween

enum class WalletzThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark")
}

object ThemePreferenceStore {
    private const val PREFS_NAME = "walletz_theme_pref"
    private const val KEY_MODE = "theme_mode"

    private val _mode = MutableStateFlow(WalletzThemeMode.SYSTEM)
    val mode: StateFlow<WalletzThemeMode> = _mode.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_MODE, WalletzThemeMode.SYSTEM.key)
            _mode.value = WalletzThemeMode.entries.firstOrNull { it.key == saved } ?: WalletzThemeMode.SYSTEM
            loaded = true
        }
    }

    fun setMode(context: Context, mode: WalletzThemeMode) {
        _mode.value = mode
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode.key)
            .apply()
    }

    fun toggle(context: Context, currentlyDark: Boolean) {
        val next = if (currentlyDark) WalletzThemeMode.LIGHT else WalletzThemeMode.DARK
        setMode(context, next)
    }

    fun resetToSystem(context: Context) {
        setMode(context, WalletzThemeMode.SYSTEM)
    }
}

object WalletzFonts {
    val SfProDisplay = FontFamily(
        Font(R.font.sf_pro_display_regular, FontWeight.Normal),
        Font(R.font.sf_pro_display_medium, FontWeight.Medium),
        Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
        Font(R.font.sf_pro_display_bold, FontWeight.Bold),
    )

    val SfProText = FontFamily(
        Font(R.font.sf_pro_text_regular, FontWeight.Normal),
        Font(R.font.sf_pro_text_medium, FontWeight.Medium),
        Font(R.font.sf_pro_text_semibold, FontWeight.SemiBold),
        Font(R.font.sf_pro_text_bold, FontWeight.Bold),
    )

    val Numeric: FontFamily = SfProDisplay
    const val TABULAR = "tnum"
}

@Immutable
data class WalletzPalette(
    val isDark: Boolean,
    val monoBlack: Color,
    val monoSurface: Color,
    val monoSurfaceElevated: Color,
    val monoSurfaceGlow: Color,
    val monoBorder: Color,
    val monoBorderSubtle: Color,
    val monoBorderStrong: Color,
    val monoWhite: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textDisabled: Color,
    val fillSubtle: Color,
    val fillMuted: Color,
    val separator: Color,
    val monoTextSecondary: Color,
    val monoTextMuted: Color,
    val monoTextPlaceholder: Color,
    val monoChipSelected: Color,
    val chipSelectedBg: Color,
    val chipSelectedBorder: Color,
    val scrollIndicator: Color,
    val pullRefreshBg: Color,
    val pullRefreshFg: Color,
    val switchOnGreen: Color,
    val newFlashTint: Color,
    val monoZeroDim: Color,
    val income: Color,
    val expense: Color,
    val danger: Color,
    val info: Color,
    val sparklineBlue: Color,
    val warning: Color,
    val chartPalette: List<Color>,
    val catFood: Color,
    val catTransport: Color,
    val catBills: Color,
    val catTopUp: Color,
    val catStudy: Color,
    val catRent: Color,
    val catLeisure: Color,
    val catHealth: Color,
    val catAllowance: Color,
    val catScholarship: Color,
    val catGift: Color,
    val catShopping: Color,
    val catSubscriptions: Color,
    val catSocial: Color,
    val catInvestments: Color,
    val catSideHustle: Color,
    val balanceAmountBottom: Color,
    val progressFillBottom: Color,
    val pocketTunai: Color,
    val pocketShopeePay: Color,
    val pocketOvo: Color,
)

private val LightWalletzPalette = WalletzPalette(
    isDark = false,
    monoBlack = Color(0xFF000000),
    monoSurface = Color(0xFFFFFFFF),
    monoSurfaceElevated = Color(0xFFF2F2F7),
    monoSurfaceGlow = Color(0xFFE5E5EA),
    monoBorder = Color(0xFFE5E5EA),
    monoBorderSubtle = Color(0xFFE5E5EA),
    monoBorderStrong = Color(0xFFC7C7CC),
    monoWhite = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF3C3C43).copy(alpha = 0.60f),
    textTertiary = Color(0xFF3C3C43).copy(alpha = 0.36f),
    textDisabled = Color(0xFF3C3C43).copy(alpha = 0.22f),
    fillSubtle = Color(0xFF767680).copy(alpha = 0.11f),
    fillMuted = Color(0xFF767680).copy(alpha = 0.18f),
    separator = Color(0xFF3C3C43).copy(alpha = 0.14f),
    monoTextSecondary = Color(0xFF3C3C43).copy(alpha = 0.60f),
    monoTextMuted = Color(0xFF3C3C43).copy(alpha = 0.48f),
    monoTextPlaceholder = Color(0xFF3C3C43).copy(alpha = 0.36f),
    monoChipSelected = Color(0xFFE5E5EA),
    chipSelectedBg = Color(0xFF111113).copy(alpha = 0.08f),
    chipSelectedBorder = Color(0xFF007AFF).copy(alpha = 0.45f),
    scrollIndicator = Color(0xFF3C3C43).copy(alpha = 0.36f),
    pullRefreshBg = Color(0xFFFFFFFF),
    pullRefreshFg = Color(0xFF111113),
    switchOnGreen = Color(0xFF34C759),
    newFlashTint = Color(0xFF111113),
    monoZeroDim = Color(0xFF3C3C43).copy(alpha = 0.60f),
    income = Color(0xFF34C759),
    expense = Color(0xFFFF3B30),
    danger = Color(0xFFFF3B30),
    info = Color(0xFF111113),
    sparklineBlue = Color(0xFF007AFF),
    warning = Color(0xFFFF9500),
    chartPalette = listOf(
        Color(0xFF007AFF),
        Color(0xFF32ADE6),
        Color(0xFF30B0C7),
        Color(0xFF5856D6),
        Color(0xFF34C759),
        Color(0xFFAF52DE)
    ),
    catFood = Color(0xFFFF9500),
    catTransport = Color(0xFF007AFF),
    catBills = Color(0xFFFF3B30),
    catTopUp = Color(0xFFAF52DE),
    catStudy = Color(0xFF30B0C7),
    catRent = Color(0xFF5856D6),
    catLeisure = Color(0xFFFF2D55),
    catHealth = Color(0xFF34C759),
    catAllowance = Color(0xFF32ADE6),
    catScholarship = Color(0xFFFFCC00),
    catGift = Color(0xFFAF52DE),
    catShopping = Color(0xFFFF2D55),
    catSubscriptions = Color(0xFF5856D6),
    catSocial = Color(0xFFFF9500),
    catInvestments = Color(0xFF34C759),
    catSideHustle = Color(0xFF00C7BE),
    balanceAmountBottom = Color(0xFF1C1C1E),
    progressFillBottom = Color(0xFFC9C9C9),
    pocketTunai = Color(0xFF34C759),
    pocketShopeePay = Color(0xFFFF6B00),
    pocketOvo = Color(0xFF6E44FF),
)

// Apple WWDC25 Dark Mode (iOS 26 HIG OLED Primary #000000 / Secondary #1C1C1E / Tertiary #2C2C2E)
private val DarkWalletzPalette = WalletzPalette(
    isDark = true,
    monoBlack = Color(0xFF000000),
    monoSurface = Color(0xFF1C1C1E),
    monoSurfaceElevated = Color(0xFF000000),
    monoSurfaceGlow = Color(0xFF2C2C2E),
    monoBorder = Color(0xFF38383A),
    monoBorderSubtle = Color(0xFF2C2C2E),
    monoBorderStrong = Color(0xFF48484A),
    monoWhite = Color(0xFFFFFFFF),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFEBEBF5).copy(alpha = 0.60f),
    textTertiary = Color(0xFFEBEBF5).copy(alpha = 0.30f),
    textDisabled = Color(0xFFEBEBF5).copy(alpha = 0.18f),
    fillSubtle = Color(0xFF767680).copy(alpha = 0.24f),
    fillMuted = Color(0xFF767680).copy(alpha = 0.36f),
    separator = Color(0xFF545458).copy(alpha = 0.52f),
    monoTextSecondary = Color(0xFFEBEBF5).copy(alpha = 0.60f),
    monoTextMuted = Color(0xFFEBEBF5).copy(alpha = 0.45f),
    monoTextPlaceholder = Color(0xFFEBEBF5).copy(alpha = 0.30f),
    monoChipSelected = Color(0xFF2C2C2E),
    chipSelectedBg = Color(0xFF0A84FF).copy(alpha = 0.20f),
    chipSelectedBorder = Color(0xFF0A84FF).copy(alpha = 0.55f),
    scrollIndicator = Color(0xFFEBEBF5).copy(alpha = 0.35f),
    pullRefreshBg = Color(0xFF1C1C1E),
    pullRefreshFg = Color(0xFFFFFFFF),
    switchOnGreen = Color(0xFF30D158),
    newFlashTint = Color(0xFFFFFFFF),
    monoZeroDim = Color(0xFFEBEBF5).copy(alpha = 0.52f),
    income = Color(0xFF30D158),
    expense = Color(0xFFFF453A),
    danger = Color(0xFFFF453A),
    info = Color(0xFFFFFFFF),
    sparklineBlue = Color(0xFF0A84FF),
    warning = Color(0xFFFF9F0A),
    chartPalette = listOf(
        Color(0xFF0A84FF),
        Color(0xFF64D2FF),
        Color(0xFF40C8E0),
        Color(0xFF5E5CE6),
        Color(0xFF30D158),
        Color(0xFFBF5AF2)
    ),
    catFood = Color(0xFFFF9F0A),
    catTransport = Color(0xFF0A84FF),
    catBills = Color(0xFFFF453A),
    catTopUp = Color(0xFFBF5AF2),
    catStudy = Color(0xFF40C8E0),
    catRent = Color(0xFF5E5CE6),
    catLeisure = Color(0xFFFF375F),
    catHealth = Color(0xFF30D158),
    catAllowance = Color(0xFF64D2FF),
    catScholarship = Color(0xFFFFD60A),
    catGift = Color(0xFFBF5AF2),
    catShopping = Color(0xFFFF375F),
    catSubscriptions = Color(0xFF5E5CE6),
    catSocial = Color(0xFFFF9F0A),
    catInvestments = Color(0xFF30D158),
    catSideHustle = Color(0xFF63E6E2),
    balanceAmountBottom = Color(0xFFE5E9F0),
    progressFillBottom = Color(0xFF48484A),
    pocketTunai = Color(0xFF30D158),
    pocketShopeePay = Color(0xFFFF9F0A),
    pocketOvo = Color(0xFFBF5AF2),
)

object WalletzColors {
    internal var activePalette: WalletzPalette by mutableStateOf(LightWalletzPalette)

    val isDark: Boolean get() = activePalette.isDark
    val MonoBlack: Color get() = activePalette.monoBlack
    val MonoSurface: Color get() = activePalette.monoSurface
    val MonoSurfaceElevated: Color get() = activePalette.monoSurfaceElevated
    val MonoSurfaceGlow: Color get() = activePalette.monoSurfaceGlow
    val MonoBorder: Color get() = activePalette.monoBorder
    val MonoBorderSubtle: Color get() = activePalette.monoBorderSubtle
    val MonoBorderStrong: Color get() = activePalette.monoBorderStrong
    val MonoWhite: Color get() = activePalette.monoWhite
    val TextPrimary: Color get() = activePalette.textPrimary
    val TextSecondary: Color get() = activePalette.textSecondary
    val TextTertiary: Color get() = activePalette.textTertiary
    val TextDisabled: Color get() = activePalette.textDisabled

    val FillSubtle: Color get() = activePalette.fillSubtle
    val FillMuted: Color get() = activePalette.fillMuted
    val Separator: Color get() = activePalette.separator

    val MonoTextSecondary: Color get() = activePalette.monoTextSecondary
    val MonoTextMuted: Color get() = activePalette.monoTextMuted
    val MonoTextPlaceholder: Color get() = activePalette.monoTextPlaceholder

    val MonoChipSelected: Color get() = activePalette.monoChipSelected
    val ChipSelectedBg: Color get() = activePalette.chipSelectedBg
    val ChipSelectedBorder: Color get() = activePalette.chipSelectedBorder
    val ScrollIndicator: Color get() = activePalette.scrollIndicator
    val PullRefreshBg: Color get() = activePalette.pullRefreshBg
    val PullRefreshFg: Color get() = activePalette.pullRefreshFg
    val SwitchOnGreen: Color get() = activePalette.switchOnGreen
    val NewFlashTint: Color get() = activePalette.newFlashTint
    val MonoZeroDim: Color get() = activePalette.monoZeroDim

    val Income: Color get() = activePalette.income
    val Expense: Color get() = activePalette.expense
    val Danger: Color get() = activePalette.danger
    val Info: Color get() = activePalette.info
    val SparklineBlue: Color get() = activePalette.sparklineBlue
    val Warning: Color get() = activePalette.warning

    val ChartPalette: List<Color> get() = activePalette.chartPalette

    val CatFood: Color get() = activePalette.catFood
    val CatTransport: Color get() = activePalette.catTransport
    val CatBills: Color get() = activePalette.catBills
    val CatTopUp: Color get() = activePalette.catTopUp
    val CatStudy: Color get() = activePalette.catStudy
    val CatRent: Color get() = activePalette.catRent
    val CatLeisure: Color get() = activePalette.catLeisure
    val CatHealth: Color get() = activePalette.catHealth
    val CatAllowance: Color get() = activePalette.catAllowance
    val CatSalary: Color get() = activePalette.income
    val CatScholarship: Color get() = activePalette.catScholarship
    val CatGift: Color get() = activePalette.catGift
    val CatShopping: Color get() = activePalette.catShopping
    val CatSubscriptions: Color get() = activePalette.catSubscriptions
    val CatSocial: Color get() = activePalette.catSocial
    val CatInvestments: Color get() = activePalette.catInvestments
    val CatSideHustle: Color get() = activePalette.catSideHustle

    fun isNeutralCategory(category: String?): Boolean {
        val norm = CategoryCatalog.normalizeCategory(category)
        return norm == CategoryCatalog.CATEGORY_ADJUSTMENT ||
            norm == CategoryCatalog.CATEGORY_TRANSFER ||
            norm.equals("Other", ignoreCase = true)
    }

    fun categoryColor(category: String?): Color {
        return when (CategoryCatalog.normalizeCategory(category)) {
            "Food & Drinks" -> CatFood
            "Transportation" -> CatTransport
            "Bills & Installments" -> CatBills
            "E-Wallet Top-Up" -> CatTopUp
            "Study & Tasks" -> CatStudy
            "Rent & Bills" -> CatRent
            "Leisure & Hobbies" -> CatLeisure
            "Health" -> CatHealth
            "Allowance" -> CatAllowance
            "Salary / Freelance" -> CatSalary
            "Scholarship" -> CatScholarship
            "Gift / Bonus" -> CatGift
            "Shopping & Lifestyle" -> CatShopping
            "Subscriptions" -> CatSubscriptions
            "Social & Dates" -> CatSocial
            "Investments" -> CatInvestments
            "Side Hustle" -> CatSideHustle
            CategoryCatalog.CATEGORY_ADJUSTMENT,
            CategoryCatalog.CATEGORY_TRANSFER,
            "Other" -> MonoTextSecondary
            else -> MonoTextSecondary
        }
    }

    val BalanceAmountBottom: Color get() = activePalette.balanceAmountBottom
    val ProgressFillBottom: Color get() = activePalette.progressFillBottom

    val PocketTunai: Color get() = activePalette.pocketTunai
    val PocketShopeePay: Color get() = activePalette.pocketShopeePay
    val PocketOvo: Color get() = activePalette.pocketOvo

    fun parseHexColor(hex: String?, fallback: Color = PocketTunai): Color {
        val cleaned = hex?.trim().orEmpty()
        if (cleaned.isEmpty()) return fallback
        return try {
            val normalized = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
            Color(android.graphics.Color.parseColor(normalized))
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }

    fun pocketColor(pocket: PocketEntity): Color =
        parseHexColor(pocket.colorHex, fallback = pocket(pocket.name))

    fun pocket(walletSource: String, pockets: List<PocketEntity> = emptyList()): Color {
        val normalized = CategoryCatalog.normalizeWalletSource(walletSource)
        val matched = pockets.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
        if (matched != null) {
            return parseHexColor(matched.colorHex, fallback = defaultPocketColorByName(normalized))
        }
        return defaultPocketColorByName(normalized)
    }

    private fun defaultPocketColorByName(normalized: String): Color {
        val preset = CategoryCatalog.inferPresetForName(normalized)
        return parseHexColor(preset.colorHex, fallback = PocketTunai)
    }
}

private val WalletzLightColorScheme = lightColorScheme(
    primary = Color(0xFF111113),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5E5EA),
    onPrimaryContainer = Color(0xFF000000),
    secondary = LightWalletzPalette.textSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5E5EA),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF111113),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F2F7),
    surfaceContainer = Color(0xFFF2F2F7),
    surfaceContainerHigh = Color(0xFFE5E5EA),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = LightWalletzPalette.textSecondary,
    outline = LightWalletzPalette.separator,
    outlineVariant = LightWalletzPalette.textTertiary,
    error = Color(0xFFFF3B30),
    onError = Color(0xFFFFFFFF)
)

private val WalletzDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF2C2C2E),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = DarkWalletzPalette.textSecondary,
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF2C2C2E),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFFFFFFF),
    onTertiary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF1C1C1E),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF2C2C2E),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = DarkWalletzPalette.textSecondary,
    outline = DarkWalletzPalette.separator,
    outlineVariant = DarkWalletzPalette.textTertiary,
    error = Color(0xFFFF453A),
    onError = Color(0xFFFFFFFF)
)

object WalletzText {
    val HeroAmount = HigType.LargeTitle.tabular()
    val HeroBalance = HigType.LargeTitle.copy(fontFeatureSettings = "pnum")
    val LargeTitle = HigType.LargeTitle

    val SectionLabel: TextStyle
        get() = HigType.Caption1.copy(
            fontWeight = FontWeight.Medium,
            color = WalletzColors.MonoTextSecondary,
        )

    val CardTitle: TextStyle
        get() = HigType.Subheadline.copy(
            fontWeight = FontWeight.Medium,
            color = WalletzColors.MonoTextSecondary,
        )

    val Title = HigType.Title2.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val AppTitle = HigType.Title1.copy(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.30).sp,
    )

    val ItemTitle = HigType.Headline.copy(
        fontWeight = FontWeight.Medium,
    )

    val ItemTitleCompact = HigType.Subheadline.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val Amount = HigType.Headline.tabular()

    val AmountLarge = HigType.Subheadline.copy(
        fontWeight = FontWeight.SemiBold,
    ).tabular()

    val AmountSmall = HigType.Caption1.copy(
        fontWeight = FontWeight.Bold,
    ).tabular()

    val NumericCaption = HigType.Caption1.copy(
        fontWeight = FontWeight.Medium,
    ).tabular()

    val Body = HigType.Body
    val BodyCompact = HigType.Footnote

    val BodyStrong = HigType.Subheadline.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val FieldText: TextStyle
        get() = HigType.Body.copy(
            color = WalletzColors.TextPrimary,
        )

    val FieldAmount: TextStyle
        get() = HigType.Headline.tabular().copy(
            color = WalletzColors.TextPrimary,
        )

    val Caption: TextStyle
        get() = HigType.Footnote.copy(
            color = WalletzColors.MonoTextSecondary,
        )

    val Chip = HigType.Footnote.copy(
        fontWeight = FontWeight.Medium,
    )

    val ChipSelected = HigType.Footnote.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val TabLabel = HigType.Caption2.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val Button = HigType.Subheadline.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val ButtonSmall = HigType.Footnote.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val ButtonCtaPlus = HigType.Title3
    val ButtonCta = HigType.Subheadline.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val GroupHeader: TextStyle
        get() = HigType.Footnote.copy(
            fontWeight = FontWeight.SemiBold,
            color = WalletzColors.MonoTextSecondary,
        )

    val CurrencyPrefix: TextStyle
        get() = HigType.Body.copy(
            fontWeight = FontWeight.Medium,
            color = WalletzColors.MonoTextSecondary,
        )
}

class AmountSizeLadder(
    private val maxLengths: IntArray,
    private val sizes: Array<TextUnit>,
    private val smallest: TextUnit
) {
    fun sizeFor(length: Int, fontScale: Float): TextUnit {
        val effective = length * fontScale
        for (i in maxLengths.indices) {
            if (effective <= maxLengths[i]) return sizes[i]
        }
        return smallest
    }
}

val HeroAmountLadder = AmountSizeLadder(
    maxLengths = intArrayOf(11, 15, 18, 22),
    sizes = arrayOf(36.sp, 30.sp, 26.sp, 22.sp),
    smallest = 18.sp
)

val BalanceAmountLadder = AmountSizeLadder(
    maxLengths = intArrayOf(14, 17, 20, 24),
    sizes = arrayOf(34.sp, 28.sp, 24.sp, 20.sp),
    smallest = 17.sp
)

val BalanceAmountLadderSingle = AmountSizeLadder(
    maxLengths = intArrayOf(9, 10, 12, 13, 14, 16, 17, 20),
    sizes = arrayOf(68.sp, 60.sp, 50.sp, 45.sp, 41.sp, 36.sp, 33.sp, 28.sp),
    smallest = 24.sp
)

val WalletzTypography = Typography(
    headlineLarge = HigType.Title1.tabular(),
    titleMedium = HigType.Headline.copy(fontWeight = FontWeight.Bold),
    titleSmall = HigType.Subheadline.copy(fontWeight = FontWeight.Bold),
    bodyLarge = HigType.Body,
    bodyMedium = HigType.Footnote,
    bodySmall = HigType.Caption1,
    labelLarge = HigType.Footnote.copy(fontWeight = FontWeight.Bold),
    labelMedium = HigType.Caption1.copy(fontWeight = FontWeight.Bold),
    labelSmall = HigType.Caption1.copy(fontWeight = FontWeight.Medium),
)

@Composable
fun WalletzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val target = if (darkTheme) DarkWalletzPalette else LightWalletzPalette
    WalletzColors.activePalette = target

    val scheme = if (darkTheme) WalletzDarkColorScheme else WalletzLightColorScheme

    MaterialTheme(
        colorScheme = scheme,
        typography = WalletzTypography
    ) {
        ProvideTextStyle(
            value = TextStyle(
                fontFamily = WalletzFonts.SfProText,
                fontFeatureSettings = WalletzFonts.TABULAR
            ),
            content = content
        )
    }
}
