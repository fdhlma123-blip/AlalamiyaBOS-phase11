package com.alalamiya.bos

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** تبويبات علوية تتزامن مع صفحات تُسحب يمينًا ويسارًا (تتبع اتجاه اللغة تلقائيًا). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SwipeTabs(labels: List<String>, state: PagerState, modifier: Modifier = Modifier, page: @Composable (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    Column(modifier) {
        ScrollableTabRow(
            selectedTabIndex = state.currentPage.coerceIn(0, (labels.size - 1).coerceAtLeast(0)),
            edgePadding = 8.dp, containerColor = Color.White, contentColor = BosBlue
        ) {
            labels.forEachIndexed { i, l ->
                Tab(
                    selected = state.currentPage == i,
                    onClick = { scope.launch { state.animateScrollToPage(i) } },
                    text = { Text(l, maxLines = 1, fontWeight = if (state.currentPage == i) FontWeight.Bold else FontWeight.Normal) }
                )
            }
        }
        HorizontalPager(state = state, modifier = Modifier.weight(1f).fillMaxWidth()) { p -> page(p) }
    }
}
