package com.walletz.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.ui.compose.BalanceHighlightCard
import com.walletz.app.ui.compose.LocalWalletzBackdrop
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.hig.rememberGlassBackdrop
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.theme.WalletzTheme
import com.walletz.app.util.BalanceSummary
import com.walletz.app.util.PocketBalance
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class WalletzScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleUiState(): WalletzUiState = WalletzUiState(
        isLoading = false,
        pockets = listOf(
            PocketEntity(id = 1L, name = "Tunai", iconKey = CategoryCatalog.ICON_CASH, colorHex = "#34C759", sortOrder = 0),
            PocketEntity(id = 2L, name = "Bank", iconKey = CategoryCatalog.ICON_BANK, colorHex = "#0A84FF", sortOrder = 1)
        ),
        balanceSummary = BalanceSummary(
            balance = 111_000L,
            income = 500_000L,
            expense = 389_000L
        ),
        pocketBalances = listOf(
            PocketBalance("Tunai", 61_000L, 300_000L, 239_000L),
            PocketBalance("Bank", 50_000L, 200_000L, 150_000L)
        )
    )

    @Test
    fun homeBalanceCard_lightMode() {
        val sample = sampleUiState()
        composeRule.setContent {
            WalletzTheme(darkTheme = false) {
                val backdrop = rememberGlassBackdrop()
                CompositionLocalProvider(LocalWalletzBackdrop provides backdrop) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(WalletzColors.MonoSurfaceElevated)
                            .padding(HigSpace.Card)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            BalanceHighlightCard(
                                uiState = sample,
                                isBalanceHidden = false,
                                isEntered = true,
                                onTogglePrivacy = {},
                                onToggleWallet = {},
                                onOpenManagePockets = {},
                                onOpenStats = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("home_balance_light.png")
    }

    @Test
    fun homeBalanceCard_darkMode() {
        val sample = sampleUiState()
        composeRule.setContent {
            WalletzTheme(darkTheme = true) {
                val backdrop = rememberGlassBackdrop()
                CompositionLocalProvider(LocalWalletzBackdrop provides backdrop) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(WalletzColors.MonoSurfaceElevated)
                            .padding(HigSpace.Card)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            BalanceHighlightCard(
                                uiState = sample,
                                isBalanceHidden = false,
                                isEntered = true,
                                onTogglePrivacy = {},
                                onToggleWallet = {},
                                onOpenManagePockets = {},
                                onOpenStats = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("home_balance_dark.png")
    }
}
