package com.cityguide.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cityguide.app.ui.AddPlaceScreen
import com.cityguide.app.ui.AuthScreen
import com.cityguide.app.ui.CityGuideTheme
import com.cityguide.app.ui.ExploreMapScreen
import com.cityguide.app.ui.PlaceDetailScreen
import com.cityguide.app.ui.SavedPlacesScreen

/** The only Activity. Every screen is a @Composable function shown inside it. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as CityGuideApp).repository
        setContent {
            CityGuideTheme {
                // Recomposes by itself when the user logs in or out.
                val user by repository.user.collectAsStateWithLifecycle()
                if (user == null) AuthScreen() else MainNavigation()
            }
        }
    }
}

/** Which screens exist and how the user moves between them. */
@Composable
private fun MainNavigation() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "explore") {
        composable("explore") {
            ExploreMapScreen(
                onOpenPlace = { id -> nav.navigate("detail/$id") },
                onAddPlace = { nav.navigate("add") },
                onOpenSaved = { nav.navigate("saved") },
            )
        }
        composable("detail/{placeId}", listOf(navArgument("placeId") { type = NavType.IntType })) {
            PlaceDetailScreen(onBack = nav::popBackStack)
        }
        // The same screen adds a new place (no id) or edits an existing one (with id).
        composable(
            "add?placeId={placeId}",
            listOf(navArgument("placeId") { type = NavType.IntType; defaultValue = 0 }),
        ) {
            AddPlaceScreen(onBack = nav::popBackStack)
        }
        composable("saved") {
            SavedPlacesScreen(
                onBack = nav::popBackStack,
                onOpenPlace = { id -> nav.navigate("detail/$id") },
                onEditPlace = { id -> nav.navigate("add?placeId=$id") },
            )
        }
    }
}
