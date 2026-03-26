package com.dickshmiggletm.androllama.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dickshmiggletm.androllama.ui.chat.ChatListScreen
import com.dickshmiggletm.androllama.ui.chat.ChatScreen
import com.dickshmiggletm.androllama.ui.logs.LogsScreen
import com.dickshmiggletm.androllama.ui.models.ModelsScreen
import com.dickshmiggletm.androllama.ui.rag.RagScreen
import com.dickshmiggletm.androllama.ui.settings.SettingsScreen
import com.dickshmiggletm.androllama.ui.tools.ToolDetailScreen
import com.dickshmiggletm.androllama.ui.tools.ToolsScreen

// ─── Route Constants ──────────────────────────────────────────────────────────

object Routes {
    const val CHAT_LIST = "chat_list"
    const val CHAT = "chat/{conversationId}"
    const val MODELS = "models"
    const val TOOLS = "tools"
    const val TOOL_DETAIL = "tools/{toolId}"
    const val RAG = "rag"
    const val SETTINGS = "settings"
    const val LOGS = "logs"

    fun chat(conversationId: String) = "chat/$conversationId"
    fun toolDetail(toolId: String) = "tools/$toolId"
}

// ─── Bottom Nav Items ─────────────────────────────────────────────────────────

data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem(Routes.CHAT_LIST, "Chats", Icons.Filled.Chat, Icons.Outlined.Chat),
    BottomNavItem(Routes.MODELS, "Models", Icons.Filled.ListAlt, Icons.Outlined.ListAlt),
    BottomNavItem(Routes.TOOLS, "Tools", Icons.Filled.Extension, Icons.Outlined.Extension),
    BottomNavItem(Routes.RAG, "RAG", Icons.Filled.Search, Icons.Outlined.Search),
    BottomNavItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
)

// ─── Nav Host ─────────────────────────────────────────────────────────────────

@Composable
fun AndrollamaNavHost(sharedFileUri: Uri? = null) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showBottomBar = currentDestination?.route?.let { route ->
        bottomNavItems.any { it.route == route } || route == Routes.LOGS
    } ?: true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) },
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.CHAT_LIST,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                fadeIn(tween(200)) + slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start, tween(200)
                )
            },
            exitTransition = {
                fadeOut(tween(200)) + slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start, tween(200)
                )
            },
            popEnterTransition = {
                fadeIn(tween(200)) + slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.End, tween(200)
                )
            },
            popExitTransition = {
                fadeOut(tween(200)) + slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End, tween(200)
                )
            }
        ) {
            composable(Routes.CHAT_LIST) {
                ChatListScreen(
                    onConversationClick = { id -> navController.navigate(Routes.chat(id)) },
                    onNewChat = { id -> navController.navigate(Routes.chat(id)) }
                )
            }

            composable(
                route = Routes.CHAT,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { backStackEntry ->
                val conversationId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                ChatScreen(
                    conversationId = conversationId,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.MODELS) {
                ModelsScreen()
            }

            composable(Routes.TOOLS) {
                ToolsScreen(
                    onToolClick = { toolId -> navController.navigate(Routes.toolDetail(toolId)) }
                )
            }

            composable(
                route = Routes.TOOL_DETAIL,
                arguments = listOf(navArgument("toolId") { type = NavType.StringType })
            ) { backStackEntry ->
                val toolId = backStackEntry.arguments?.getString("toolId") ?: return@composable
                ToolDetailScreen(
                    toolId = toolId,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.RAG) {
                RagScreen(sharedFileUri = sharedFileUri)
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onNavigateToLogs = { navController.navigate(Routes.LOGS) }
                )
            }

            composable(Routes.LOGS) {
                LogsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
