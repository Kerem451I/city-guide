package com.cityguide.app.ui

import android.Manifest
import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cityguide.app.CityGuideApp
import com.cityguide.app.R
import com.cityguide.app.data.Place
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import java.util.Locale

/** Data and actions of the map screen. */
class ExploreViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as CityGuideApp).repository
    private val locationTracker = (app as CityGuideApp).locationTracker

    val camera = MapCamera()

    private var allPlaces by mutableStateOf(emptyList<Place>())
    var searchText by mutableStateOf("")
    var categories by mutableStateOf(emptySet<Category>()) // empty = show all
        private set
    var selectedId by mutableStateOf<Int?>(null)
    var myLocation by mutableStateOf<GeoPoint?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var loadFailed by mutableStateOf(false) // then the message gets a "try again" button
        private set

    private var locationJob: Job? = null
    private var centeredOnUser = false

    /** The places that match the chips and the search text, nearest first. */
    val visiblePlaces: List<Place>
        get() {
            val turkish = Locale.forLanguageTag("tr") // so that "İ" and "i" match
            val search = searchText.trim().lowercase(turkish)
            return allPlaces
                .filter { categories.isEmpty() || Category.of(it.category) in categories }
                .filter { it.name.lowercase(turkish).contains(search) }
                .sortedBy { distanceBetween(myLocation ?: ANTALYA, it) }
        }

    val selectedPlace: Place? get() = visiblePlaces.firstOrNull { it.id == selectedId }

    fun hasLocationPermission() = locationTracker.hasPermission()

    fun load() {
        loading = true
        viewModelScope.launch {
            try {
                allPlaces = repository.places()
                repository.refreshFavorites()
                message = null
                loadFailed = false
            } catch (e: Exception) {
                loadFailed = true
                message = repository.errorMessage(e)
            }
            loading = false
        }
    }

    /** Listens to the GPS while the map is visible. */
    fun startLocation() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            locationTracker.updates().collect { location ->
                val point = GeoPoint(location.latitude, location.longitude)
                myLocation = point
                if (!centeredOnUser) { // move the map only the first time, then leave it to the user
                    centeredOnUser = true
                    camera.moveTo(point)
                }
            }
        }
    }

    fun stopLocation() { locationJob?.cancel() }

    fun goToMyLocation() {
        val point = myLocation
        if (point != null) camera.moveTo(point)
        else message = getApplication<Application>().getString(R.string.location_unknown)
    }

    fun toggle(category: Category) {
        categories = if (category in categories) categories - category else categories + category
    }

    fun select(place: Place) {
        selectedId = place.id
        camera.moveTo(GeoPoint(place.lat, place.lng))
    }

    /**
     * Runs when the search key of the keyboard is pressed. First our own places are checked;
     * if none matches, the text is searched as an address on OpenStreetMap.
     */
    fun search() {
        if (searchText.isBlank()) return
        val match = visiblePlaces.firstOrNull()
        if (match != null) {
            select(match)
            return
        }
        loading = true
        viewModelScope.launch {
            try {
                val result = repository.searchAddress(searchText, camera.center.latitude, camera.center.longitude)
                if (result != null) {
                    camera.moveTo(GeoPoint(result.lat, result.lon))
                    selectedId = null
                    searchText = "" // show all pins again around the found address
                } else {
                    message = getApplication<Application>().getString(R.string.nothing_found)
                }
            } catch (e: Exception) {
                message = repository.errorMessage(e)
            }
            loading = false
        }
    }
}

/** Screen 2, the main screen: map with pins, search bar and chips on top, summary card at the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreMapScreen(
    onOpenPlace: (Int) -> Unit,
    onAddPlace: () -> Unit,
    onOpenSaved: () -> Unit,
    viewModel: ExploreViewModel = viewModel(),
) {
    val context = LocalContext.current
    var showList by rememberSaveable { mutableStateOf(false) }
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.startLocation() }
    fun requestLocation() = askPermission.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    )

    // Load again every time this screen opens, so a new place shows up right after adding it.
    LaunchedEffect(Unit) {
        viewModel.load()
        if (!viewModel.hasLocationPermission() && !permissionAsked) {
            permissionAsked = true
            requestLocation()
        }
    }
    // GPS is on only while the screen is visible.
    LifecycleResumeEffect(Unit) {
        viewModel.startLocation()
        onPauseOrDispose { viewModel.stopLocation() }
    }

    val places = viewModel.visiblePlaces
    val selected = viewModel.selectedPlace
    val myLocation = viewModel.myLocation

    Box(Modifier.fillMaxSize()) {
        OsmMap(
            camera = viewModel.camera,
            pins = places.map { place ->
                val category = Category.of(place.category)
                MapPin(
                    point = GeoPoint(place.lat, place.lng),
                    emoji = category.emoji,
                    color = category.color,
                    selected = place.id == viewModel.selectedId,
                    onClick = { viewModel.select(place) },
                )
            },
            myLocation = myLocation,
            modifier = Modifier.fillMaxSize(),
            onMapClick = { viewModel.selectedId = null },
        )

        Column(Modifier.fillMaxSize().safeDrawingPadding(), verticalArrangement = Arrangement.SpaceBetween) {
            // ---------- Top: search bar and category chips ----------
            Column {
                SearchBar(viewModel, onOpenSaved)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Category.entries.forEach { category ->
                        FilterChip(
                            selected = category in viewModel.categories,
                            onClick = { viewModel.toggle(category) },
                            label = { Text("${category.emoji} ${stringResource(category.label)}") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White,
                                selectedContainerColor = category.color,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
            }

            // ---------- Bottom: buttons, message and summary card ----------
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Using OpenStreetMap is free, but its licence requires this line.
                    Box(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.osm_credit),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.background(Color.White.copy(alpha = 0.7f)).padding(horizontal = 4.dp),
                        )
                    }
                    SmallFloatingActionButton(
                        onClick = {
                            val text = myLocation?.let {
                                context.getString(R.string.share_location_text, mapsLink(it.latitude, it.longitude))
                            }
                            if (text != null) shareText(context, text)
                            else viewModel.message = context.getString(R.string.location_unknown)
                        },
                        containerColor = Color.White,
                    ) { Icon(Icons.Default.Share, stringResource(R.string.share_location)) }
                    SmallFloatingActionButton(onClick = { showList = true }, containerColor = Color.White) {
                        Icon(Icons.AutoMirrored.Filled.List, stringResource(R.string.nearby))
                    }
                    SmallFloatingActionButton(
                        onClick = {
                            if (viewModel.hasLocationPermission()) viewModel.goToMyLocation() else requestLocation()
                        },
                        containerColor = Color.White,
                    ) { Icon(Icons.Default.LocationOn, stringResource(R.string.my_location)) }
                    FloatingActionButton(onClick = onAddPlace) {
                        Icon(Icons.Default.Add, stringResource(R.string.add_place))
                    }
                }
                viewModel.message?.let { message ->
                    Snackbar(action = {
                        if (viewModel.loadFailed) {
                            TextButton(onClick = viewModel::load) {
                                Text(stringResource(R.string.retry), color = MaterialTheme.colorScheme.inversePrimary)
                            }
                        }
                    }, dismissAction = {
                        IconButton(onClick = { viewModel.message = null }) {
                            Icon(Icons.Default.Clear, stringResource(R.string.close))
                        }
                    }) { Text(message) }
                }
                if (selected != null) {
                    PlaceCard(
                        place = selected,
                        onClick = { onOpenPlace(selected.id) },
                        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                        distance = myLocation?.let { formatDistance(distanceBetween(it, selected)) },
                    )
                }
            }
        }
    }

    // ---------- The list of nearby places ----------
    if (showList) {
        ModalBottomSheet(onDismissRequest = { showList = false }) {
            // LazyColumn is the Compose version of RecyclerView: it only creates the visible rows.
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { Text(stringResource(R.string.nearby), style = MaterialTheme.typography.titleLarge) }
                if (places.isEmpty()) item { Text(stringResource(R.string.nothing_found)) }
                items(places, key = { it.id }) { place ->
                    PlaceCard(
                        place = place,
                        onClick = {
                            showList = false
                            viewModel.select(place)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        distance = myLocation?.let { formatDistance(distanceBetween(it, place)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchBar(viewModel: ExploreViewModel, onOpenSaved: () -> Unit) {
    val focus = LocalFocusManager.current
    Surface(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
        shape = CircleShape, shadowElevation = 4.dp, color = Color.White,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = viewModel.searchText,
                    onValueChange = { viewModel.searchText = it },
                    placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (viewModel.searchText.isNotEmpty()) {
                            IconButton(onClick = { viewModel.searchText = "" }) {
                                Icon(Icons.Default.Clear, stringResource(R.string.clear))
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        focus.clearFocus()
                        viewModel.search()
                    }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onOpenSaved) {
                    Icon(
                        Icons.Default.AccountCircle, stringResource(R.string.saved_title),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (viewModel.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}
