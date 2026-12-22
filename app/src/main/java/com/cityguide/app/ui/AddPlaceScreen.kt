package com.cityguide.app.ui

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.cityguide.app.CityGuideApp
import com.cityguide.app.R
import com.cityguide.app.data.PlaceInput
import com.cityguide.app.data.photoUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.osmdroid.util.GeoPoint
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** The form for a new place. With a placeId it is filled in and used for editing. */
class AddPlaceViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {
    private val repository = (app as CityGuideApp).repository
    private val locationTracker = (app as CityGuideApp).locationTracker

    /** null = adding a new place. (0 is the default value in the navigation address.) */
    private val placeId: Int? = savedState.get<Int>("placeId")?.takeIf { it != 0 }
    val editing get() = placeId != null

    val camera = MapCamera()
    var point by mutableStateOf<GeoPoint?>(null)
        private set
    var name by mutableStateOf("")
    var category by mutableStateOf(Category.CAFE)
    var description by mutableStateOf("")
    var address by mutableStateOf("")
    var hours by mutableStateOf("")
    var eventDate by mutableStateOf<LocalDateTime?>(null)

    /** Photos already on the server (file names) and photos just chosen on the phone (Uri). */
    var oldPhotos by mutableStateOf(emptyList<String>())
    var newPhotos by mutableStateOf(emptyList<Uri>())

    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(false)
        private set

    private var addressJob: Job? = null

    val canSave
        get() = !busy && point != null && name.isNotBlank() && description.isNotBlank() &&
            (!category.isEvent || eventDate != null)

    init { if (placeId != null) loadPlace(placeId) }

    private fun loadPlace(id: Int) {
        busy = true
        viewModelScope.launch {
            try {
                val place = repository.place(id)
                name = place.name
                category = Category.of(place.category)
                description = place.description
                address = place.address
                hours = place.hours
                eventDate = place.eventDate?.let(LocalDateTime::parse)
                oldPhotos = place.photos
                point = GeoPoint(place.lat, place.lng).also(camera::moveTo)
            } catch (e: Exception) {
                error = repository.errorMessage(e)
            }
            busy = false
        }
    }

    /** Sets the pin and asks OpenStreetMap for the address of that point. */
    fun choosePoint(newPoint: GeoPoint) {
        point = newPoint
        addressJob?.cancel()
        addressJob = viewModelScope.launch {
            try {
                address = repository.addressOf(newPoint.latitude, newPoint.longitude)
            } catch (_: Exception) {
                // Not important: the user can also type the address.
            }
        }
    }

    fun hasLocationPermission() = locationTracker.hasPermission()

    /** "Mevcut Konumumu Kullan" */
    fun useMyLocation() {
        error = null
        viewModelScope.launch {
            // Wait at most 10 seconds for the GPS.
            val location = withTimeoutOrNull(10_000) { locationTracker.updates().first() }
            if (location != null) {
                val here = GeoPoint(location.latitude, location.longitude)
                camera.moveTo(here)
                choosePoint(here)
            } else {
                error = getApplication<Application>().getString(R.string.location_unknown)
            }
        }
    }

    fun save() {
        val point = point ?: return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                // First the photos, one by one. Finished ones move to oldPhotos,
                // so they are not sent twice if something fails and the user tries again.
                for (uri in newPhotos) {
                    oldPhotos = oldPhotos + repository.uploadPhoto(uri)
                    newPhotos = newPhotos - uri
                }
                repository.savePlace(
                    placeId,
                    PlaceInput(
                        name = name, category = category.name, description = description,
                        address = address, hours = hours,
                        eventDate = if (category.isEvent) eventDate?.toString() else null,
                        lat = point.latitude, lng = point.longitude, photos = oldPhotos,
                    ),
                )
                saved = true
            } catch (e: Exception) {
                error = repository.errorMessage(e)
            }
            busy = false
        }
    }
}

/** Screen 4: add a new place or event (or edit one of your own). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPlaceScreen(onBack: () -> Unit, viewModel: AddPlaceViewModel = viewModel()) {
    // Go back to the previous screen when the server has accepted the place.
    LaunchedEffect(viewModel.saved) { if (viewModel.saved) onBack() }

    val askPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.useMyLocation() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (viewModel.editing) R.string.edit_place else R.string.add_place)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------- Where is it? ----------
            Text(stringResource(R.string.pick_point), style = MaterialTheme.typography.titleMedium)
            OsmMap(
                camera = viewModel.camera,
                pins = listOfNotNull(viewModel.point?.let {
                    MapPin(it, viewModel.category.emoji, viewModel.category.color, selected = true)
                }),
                myLocation = null,
                modifier = Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(16.dp)),
                onMapClick = viewModel::choosePoint,
            )
            Text(stringResource(R.string.osm_credit), style = MaterialTheme.typography.labelSmall)
            OutlinedButton(
                onClick = {
                    if (viewModel.hasLocationPermission()) viewModel.useMyLocation()
                    else askPermission.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION,
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.LocationOn, null)
                Text(stringResource(R.string.use_my_location), Modifier.padding(start = 8.dp))
            }

            // ---------- What is it? ----------
            FormField(R.string.name, viewModel.name) { viewModel.name = it.take(80) }
            CategoryMenu(viewModel.category) { viewModel.category = it }
            if (viewModel.category.isEvent) {
                EventDateButton(viewModel.eventDate) { viewModel.eventDate = it }
            }
            FormField(R.string.description, viewModel.description, singleLine = false) { viewModel.description = it }
            FormField(R.string.address, viewModel.address, singleLine = false) { viewModel.address = it }
            FormField(R.string.hours, viewModel.hours) { viewModel.hours = it }

            PhotoChooser(viewModel)

            viewModel.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = viewModel::save, enabled = viewModel.canSave, modifier = Modifier.fillMaxWidth()) {
                if (viewModel.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(stringResource(R.string.save))
            }
        }
    }
}

@Composable
private fun FormField(label: Int, value: String, singleLine: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(stringResource(label)) },
        singleLine = singleLine, modifier = Modifier.fillMaxWidth(),
    )
}

/** A dropdown list with all categories. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryMenu(selected: Category, onSelect: (Category) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = "${selected.emoji} ${stringResource(selected.label)}",
            onValueChange = {}, readOnly = true,
            label = { Text(stringResource(R.string.category)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Category.entries.forEach { category ->
                DropdownMenuItem(
                    text = { Text("${category.emoji} ${stringResource(category.label)}") },
                    onClick = {
                        onSelect(category)
                        open = false
                    },
                )
            }
        }
    }
}

/** Events need a date and a time: first a calendar opens, then a clock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventDateButton(value: LocalDateTime?, onChange: (LocalDateTime) -> Unit) {
    // "" = closed, "date" = calendar is open, "time" = clock is open
    var step by rememberSaveable { mutableStateOf("") }
    val dateState = rememberDatePickerState(value?.toInstant(ZoneOffset.UTC)?.toEpochMilli())
    val timeState = rememberTimePickerState(value?.hour ?: 20, value?.minute ?: 0, is24Hour = true)

    OutlinedButton(onClick = { step = "date" }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.DateRange, null)
        Text(
            value?.let { formatEventDate(it.toString()) } ?: stringResource(R.string.pick_date),
            Modifier.padding(start = 8.dp),
        )
    }
    if (step == "date") {
        DatePickerDialog(
            onDismissRequest = { step = "" },
            confirmButton = {
                TextButton(onClick = { step = "time" }, enabled = dateState.selectedDateMillis != null) {
                    Text(stringResource(R.string.next))
                }
            },
        ) { DatePicker(dateState, Modifier.verticalScroll(rememberScrollState())) }
    }
    if (step == "time") {
        AlertDialog(
            onDismissRequest = { step = "" },
            text = { TimePicker(timeState, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = {
                    val day = Instant.ofEpochMilli(dateState.selectedDateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
                    onChange(LocalDateTime.of(day, LocalTime.of(timeState.hour, timeState.minute)))
                    step = ""
                }) { Text(stringResource(R.string.ok)) }
            },
        )
    }
}

/** A row with the chosen photos and a button that opens Android's photo picker (up to 5 photos). */
@Composable
private fun PhotoChooser(viewModel: AddPlaceViewModel) {
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris -> viewModel.newPhotos = (viewModel.newPhotos + uris).distinct() }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) {
            Icon(Icons.Default.Add, null)
            Text(stringResource(R.string.add_photo))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(viewModel.oldPhotos) { name ->
                PhotoThumbnail(photoUrl(name)) { viewModel.oldPhotos = viewModel.oldPhotos - name }
            }
            items(viewModel.newPhotos) { uri ->
                PhotoThumbnail(uri) { viewModel.newPhotos = viewModel.newPhotos - uri }
            }
        }
    }
}

/** A small photo. Tapping it removes the photo from the form. */
@Composable
private fun PhotoThumbnail(model: Any, onRemove: () -> Unit) {
    Box(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onRemove)) {
        AsyncImage(model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Icon(
            Icons.Default.Clear, stringResource(R.string.remove_photo),
            Modifier.align(Alignment.TopEnd), tint = MaterialTheme.colorScheme.error,
        )
    }
}
