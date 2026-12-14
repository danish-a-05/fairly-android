@file:OptIn(ExperimentalMaterial3Api::class)

package com.fairly.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow

enum class NavIcon { None, Back, Close }

/**
 * Every screen uses this, so the title, back button and primary action always sit
 * in the same place (Nielsen #4, consistency and standards).
 *
 * Top-level tabs use a large collapsing title; deeper screens use a compact bar.
 * "Close" (✕) is used for flows you can abandon, "Back" (←) for normal navigation,
 * so the icon itself tells users whether leaving loses their work.
 */
@Composable
fun ScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    navIcon: NavIcon = NavIcon.Back,
    onNav: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = if (large) TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    else TopAppBarDefaults.pinnedScrollBehavior()

    val nav: @Composable () -> Unit = {
        when (navIcon) {
            NavIcon.None -> Unit
            NavIcon.Back -> IconButton(onClick = onNav) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            NavIcon.Close -> IconButton(onClick = onNav) {
                Icon(Icons.Outlined.Close, contentDescription = "Close")
            }
        }
    }
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    )

    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        // The outer app scaffold already handles the bottom inset.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (large) {
                LargeTopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = nav, actions = actions, scrollBehavior = scroll, colors = colors,
                )
            } else {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = nav, actions = actions, scrollBehavior = scroll, colors = colors,
                )
            }
        },
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        content = content,
    )
}
