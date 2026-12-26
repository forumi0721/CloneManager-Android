package kr.stonecold.clonemanager.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class AppTabItem(
    val id: String,
    val label: String,
    val icon: (@Composable () -> Unit)? = null,
)

@Composable
fun SwipeableTabScaffold(
    tabs: List<AppTabItem>,
    modifier: Modifier = Modifier,
    initialTabIndex: Int = 0,
    pagerState: PagerState = rememberPagerState(initialPage = initialTabIndex.coerceIn(0, tabs.lastIndex), pageCount = { tabs.size }),
    topBar: @Composable () -> Unit = {},
    useTopTabs: Boolean = false,
    userScrollEnabled: Boolean = true,
    onTabChanged: ((Int) -> Unit)? = null,
    pageContent: @Composable (tabIndex: Int, contentPadding: PaddingValues) -> Unit,
) {
    require(tabs.isNotEmpty()) { "tabs must not be empty" }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState, onTabChanged) {
        if (onTabChanged == null) return@LaunchedEffect
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page -> onTabChanged(page) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = topBar,
        bottomBar = {
            if (!useTopTabs) {
                NavigationBar {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = pagerState.currentPage == index,
                            onClick = {
                                if (pagerState.currentPage != index) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                            },
                            icon = tab.icon ?: {},
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize()) {
            if (useTopTabs) {
                PrimaryTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = {
                                if (pagerState.currentPage != index) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                            },
                            text = { Text(tab.label) },
                            icon = tab.icon,
                        )
                    }
                }
            }
            val pagerPadding = if (useTopTabs) {
                PaddingValues(bottom = innerPadding.calculateBottomPadding())
            } else {
                innerPadding
            }
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = userScrollEnabled,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                pageContent(page, pagerPadding)
            }
        }
    }
}
