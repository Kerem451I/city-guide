package com.cityguide.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cityguide.app.CityGuideApp
import com.cityguide.app.R
import com.cityguide.app.data.Place
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SavedPlacesViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as CityGuideApp).repository

    val username: String = repository.user.value?.username.orEmpty()

    /** Comes from the phone's own database, so it works without a connection. */
    val favorites = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var myPlaces by mutableStateOf(emptyList<Place>())
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun load() = viewModelScope.launch {
        try {
            myPlaces = repository.myPlaces()
            repository.refreshFavorites()
            error = null
        } catch (e: Exception) {
            error = repository.errorMessage(e)
        }
    }

    fun delete(place: Place) = viewModelScope.launch {
        try {
            repository.deletePlace(place.id)
            myPlaces = myPlaces - place
        } catch (e: Exception) {
            error = repository.errorMessage(e)
        }
    }

    fun logout() = viewModelScope.launch { repository.logout() }
}

/** Screen 5: favourites (offline) and the places the user has added. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedPlacesScreen(
    onBack: () -> Unit,
    onOpenPlace: (Int) -> Unit,
    onEditPlace: (Int) -> Unit,
    viewModel: SavedPlacesViewModel = viewModel(),
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    // rememberSaveable keeps its value when the screen is rotated.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var deleteId by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("👤 ${viewModel.username}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.logout() }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, stringResource(R.string.logout))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.favorites)) })
                Tab(tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.my_places)) })
            }
            viewModel.error?.let {
                Text(it, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
            }
            val places = if (tab == 0) favorites else viewModel.myPlaces
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (places.isEmpty()) {
                    item { Text(stringResource(if (tab == 0) R.string.no_favorites else R.string.no_my_places)) }
                }
                items(places, key = { it.id }) { place ->
                    PlaceCard(place, onClick = { onOpenPlace(place.id) }, Modifier.fillMaxWidth()) {
                        if (tab == 1) {
                            Column {
                                IconButton(onClick = { onEditPlace(place.id) }) {
                                    Icon(Icons.Default.Edit, stringResource(R.string.edit_place))
                                }
                                IconButton(onClick = { deleteId = place.id }) {
                                    Icon(Icons.Default.Delete, stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Ask before deleting, because it can't be undone.
    viewModel.myPlaces.firstOrNull { it.id == deleteId }?.let { place ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text(stringResource(R.string.delete_question)) },
            text = { Text(place.name) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(place)
                    deleteId = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
