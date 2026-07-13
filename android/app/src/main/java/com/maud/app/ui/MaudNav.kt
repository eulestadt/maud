package com.maud.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.maud.app.ui.detail.DetailScreen
import com.maud.app.ui.record.RecordScreen
import com.maud.app.ui.search.SearchScreen
import com.maud.app.ui.timeline.TimelineScreen

object Routes {
    const val Record = "record"
    const val Timeline = "timeline"
    const val Search = "search"
    const val Detail = "detail/{id}"
    fun detail(id: String) = "detail/$id"
}

@Composable
fun MaudNav() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.Record) {
        composable(Routes.Record) {
            RecordScreen(
                onOpenTimeline = { nav.navigate(Routes.Timeline) },
                onOpenSearch = { nav.navigate(Routes.Search) },
            )
        }
        composable(Routes.Timeline) {
            TimelineScreen(
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate(Routes.detail(id)) },
            )
        }
        composable(Routes.Search) {
            SearchScreen(
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate(Routes.detail(id)) },
            )
        }
        composable(
            Routes.Detail,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            val id = entry.arguments?.getString("id") ?: return@composable
            DetailScreen(recordingId = id, onBack = { nav.popBackStack() })
        }
    }
}
