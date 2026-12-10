package com.example.fp_cabs.ui.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding")
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object Planner : Screen("planner")
    data object Album : Screen("album")
    data object Profile : Screen("profile")
    data object Settings : Screen("settings")

    data object Preview : Screen("preview/{itineraryId}") {
        fun createRoute(itineraryId: String): String =
            "preview/${Uri.encode(itineraryId)}"
    }

    data object ActiveTrip : Screen("active_trip/{itineraryId}") {
        fun createRoute(itineraryId: String): String =
            "active_trip/${Uri.encode(itineraryId)}"
    }

    data object Camera : Screen("camera/{itineraryId}/{dayNumber}?stopId={stopId}&stopName={stopName}") {
        fun createRoute(
            itineraryId: String,
            dayNumber: Int,
            stopId: String?,
            stopName: String
        ): String {
            val encodedId = Uri.encode(itineraryId)
            val encodedStopId = Uri.encode(stopId ?: "")
            val encodedStopName = Uri.encode(stopName)
            return "camera/$encodedId/$dayNumber?stopId=$encodedStopId&stopName=$encodedStopName"
        }
    }

    data object Recap : Screen("recap/{itineraryId}") {
        fun createRoute(itineraryId: String): String =
            "recap/${Uri.encode(itineraryId)}"
    }
}
