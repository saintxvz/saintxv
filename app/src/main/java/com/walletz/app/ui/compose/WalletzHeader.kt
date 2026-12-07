package com.walletz.app.ui.compose
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walletz.app.R
import com.walletz.app.ui.hig.GlassActionGroup
import com.walletz.app.ui.hig.GlassIconButton
import com.walletz.app.ui.hig.HigChevron
import com.walletz.app.ui.hig.HigPlainIconButton
import com.walletz.app.ui.hig.HigShapes
import com.walletz.app.ui.hig.HigSize
import com.walletz.app.ui.hig.HigSpace
import com.walletz.app.ui.hig.HigType
import com.walletz.app.ui.theme.WalletzColors
import com.walletz.app.ui.theme.WalletzText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable

@Immutable
internal data class HeaderActions(
    val onAdd: () -> Unit,
    val onOpenMoreMenu: () -> Unit,
    val onOpenStats: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onScrollToTop: () -> Unit = {},
    val onToggleTheme: () -> Unit = {},
    val onResetThemeToSystem: () -> Unit = {},
)

internal class CoordsHolder {
    var coords: LayoutCoordinates? = null
}

@Composable
internal fun ToolbarSlot(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(WalletzMotion.enter(190)) +
            scaleIn(initialScale = 0.8f, animationSpec = WalletzMotion.pop()) +
            expandHorizontally(animationSpec = WalletzMotion.size(), expandFrom = Alignment.CenterHorizontally),
        exit = fadeOut(WalletzMotion.exit(140)) +
            scaleOut(targetScale = 0.8f, animationSpec = WalletzMotion.exit(140)) +
            shrinkHorizontally(animationSpec = WalletzMotion.size(), shrinkTowards = Alignment.CenterHorizontally)
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WalletzHeader(
    pageIndex: Int,
    fabHolder: CoordsHolder,
    actions: HeaderActions,
    collapseProgress: State<Float> = remember { mutableFloatStateOf(0f) }
) {
    val pullState = LocalHeaderPullOffset.current
    val haptics = rememberWalletzHaptics()
    val topTapInteraction = remember { MutableInteractionSource() }
    val titleRes = when (pageIndex) {
        1 -> R.string.tab_transactions
        2 -> R.string.tab_needs
        else -> R.string.tab_home
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HigSize.ControlVisual)
            .graphicsLayer { translationY = pullState.floatValue * 0.25f }
    ) {
        // Centered inline title fading in when scrolled (iOS 26 HIG Navigation Bar)
        Crossfade(
            targetState = titleRes,
            animationSpec = WalletzMotion.enter(180),
            label = "header_inline_title",
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.54f)
                .clickable(
                    interactionSource = topTapInteraction,
                    indication = null
                ) {
                    haptics.tick()
                    actions.onScrollToTop()
                }
                .graphicsLayer {
                    val p = collapseProgress.value
                    alpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    translationY = (1f - p) * 6f
                }
        ) { res ->
            Text(
                text = stringResource(res),
                style = HigType.Headline,
                color = WalletzColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Crossfade(
                targetState = titleRes,
                animationSpec = WalletzMotion.enter(180),
                label = "header_title",
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = topTapInteraction,
                        indication = null
                    ) {
                        haptics.tick()
                        actions.onScrollToTop()
                    }
                    .graphicsLayer {
                        val s = 1f + (pullState.floatValue / 420f).coerceIn(0f, 0.07f)
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
            ) { res ->
                Text(
                    text = stringResource(res),
                    style = HigType.LargeTitle,
                    color = WalletzColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        val p = collapseProgress.value
                        alpha = (1f - p * 1.45f).coerceIn(0f, 1f)
                        val sc = 1f - 0.14f * p
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                )
            }

        if (pageIndex == 0) {
            Box(modifier = Modifier.padding(start = HigSpace.Tight)) {
                GlassActionGroup(backdrop = currentWalletzBackdrop()) {
                    val isDarkTheme = WalletzColors.isDark
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 38.dp)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptics.selection()
                                    actions.onToggleTheme()
                                },
                                onLongClick = {
                                    haptics.confirm()
                                    actions.onResetThemeToSystem()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = isDarkTheme,
                            transitionSpec = {
                                (fadeIn(WalletzMotion.enter(190)) + scaleIn(initialScale = 0.72f, animationSpec = WalletzMotion.pop()))
                                    .togetherWith(fadeOut(WalletzMotion.exit(130)) + scaleOut(targetScale = 0.72f, animationSpec = WalletzMotion.exit(130)))
                            },
                            label = "theme_icon_morph"
                        ) { dark ->
                            Icon(
                                painter = painterResource(id = if (dark) R.drawable.ic_sun_hig else R.drawable.ic_moon_hig),
                                contentDescription = stringResource(R.string.cd_toggle_theme),
                                tint = WalletzColors.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HigPlainIconButton(
                        label = stringResource(R.string.cd_settings),
                        onClick = actions.onOpenSettings,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_settings_gear),
                            contentDescription = null,
                            tint = WalletzColors.TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        } else {
            Box(modifier = Modifier.padding(start = HigSpace.Tight)) {
                GlassIconButton(
                    backdrop = currentWalletzBackdrop(),
                    onClick = actions.onOpenMoreMenu,
                    label = stringResource(R.string.cd_more_menu)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_more),
                        contentDescription = null,
                        tint = WalletzColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        }
    }
}

@Composable
internal fun HeaderMenuItem(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
    index: Int,
    isDestructive: Boolean = false,
    showChevron: Boolean = false,
    trailingBadge: String? = null
) {
    HapticDropdownMenuItem(
        text = {
            Text(
                text = label,
                style = HigType.Footnote,
                color = if (isDestructive) WalletzColors.Danger else WalletzColors.TextPrimary
            )
        },
        leadingIcon = {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = if (isDestructive) WalletzColors.Danger else WalletzColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = when {
            trailingBadge != null -> {
                {
                    Box(
                        modifier = Modifier
                            .clip(HigShapes.Pill)
                            .background(WalletzColors.FillSubtle)
                            .border(0.75.dp, WalletzColors.Separator, HigShapes.Pill)
                            .padding(horizontal = HigSpace.Tight, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = trailingBadge,
                            style = WalletzText.ChipSelected,
                            color = WalletzColors.TextPrimary
                        )
                    }
                }
            }
            showChevron -> {
                { HigChevron(color = WalletzColors.TextTertiary) }
            }
            else -> null
        },
        onClick = onClick
    )
}

@Composable
internal fun HeaderMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = HigSpace.Micro),
        thickness = 1.dp,
        color = WalletzColors.Separator
    )
}
