package com.vladislav.carcontrol.ui.design

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.core.Feedback
import com.vladislav.carcontrol.ui.home.HomePreview
import com.vladislav.carcontrol.ui.theme.DesignStyle
import com.vladislav.carcontrol.ui.theme.LocalDesignStyle
import com.vladislav.carcontrol.ui.theme.LocalTokens
import com.vladislav.carcontrol.ui.theme.Theme
import com.vladislav.carcontrol.ui.theme.ThemeStore

/** Живое уменьшенное превью главного экрана в дизайне [d] (настоящие компоненты, демо/текущие данные). */
@Composable
fun DesignPreview(d: DesignStyle, store: CarStore, photo: Bitmap?, modifier: Modifier, light: Boolean? = null) {
    val tokens = ThemeStore.tokensForDesign(d, light ?: ThemeStore.modeWantsLight)
    CompositionLocalProvider(LocalTokens provides tokens, LocalDesignStyle provides d) {
        BoxWithConstraints(modifier.clip(RoundedCornerShape(20.dp)).background(tokens.background)) {
            val full = 393.dp
            val scale = maxWidth / full
            Box(Modifier.requiredSize(full, maxHeight / scale).graphicsLayer { scaleX = scale; scaleY = scale }) {
                HomePreview(store, photo)
            }
        }
    }
}

/** Выбор дизайна: листаемые живые превью, название и описание. Выбор применяется сразу. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesignPicker(store: CarStore, photo: Bitmap?) {
    val designs = DesignStyle.entries
    val pager = rememberPagerState(initialPage = designs.indexOf(ThemeStore.design)) { designs.size }
    LaunchedEffect(pager.settledPage) {
        val d = designs[pager.settledPage]
        if (d != ThemeStore.design) { Feedback.tap(); ThemeStore.chooseDesign(d) }
    }
    Column {
        HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 56.dp), pageSpacing = 14.dp) { i ->
            val d = designs[i]
            val sel = d == ThemeStore.design
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    DesignPreview(d, store, photo, Modifier.fillMaxWidth().aspectRatio(0.5f)
                        .border(if (sel) 2.5.dp else 1.dp, if (sel) Theme.accent else Theme.separator, RoundedCornerShape(20.dp)))
                    // превью не нажимается — нажатие выбирает дизайн
                    Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null) { ThemeStore.chooseDesign(d) })
                }
                Spacer(Modifier.height(10.dp))
                Text(d.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Theme.textPrimary)
                Text(d.description, fontSize = 13.sp, color = Theme.textSecondary, textAlign = TextAlign.Center, lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 4.dp))
                Text(when { d.supportsLight && d.supportsDark -> "тёмный и светлый"; d.supportsLight -> "только светлый"; else -> "только тёмный" },
                    fontSize = 12.sp, color = Theme.textTertiary)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            designs.forEachIndexed { i, _ ->
                Box(Modifier.padding(3.dp).size(if (i == pager.currentPage) 8.dp else 6.dp).clip(CircleShape)
                    .background(if (i == pager.currentPage) Theme.accent else Theme.track))
            }
        }
    }
}
