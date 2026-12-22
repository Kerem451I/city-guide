package com.cityguide.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cityguide.app.CityGuideApp
import com.cityguide.app.R
import com.cityguide.app.data.Place
import com.cityguide.app.data.Review
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [savedState] contains the placeId from the navigation address "detail/{placeId}". */
class PlaceDetailViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {
    private val repository = (app as CityGuideApp).repository
    private val placeId: Int = savedState["placeId"]!!

    var place by mutableStateOf<Place?>(null)
        private set
    var reviews by mutableStateOf(emptyList<Review>())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var offline by mutableStateOf(false)
        private set

    // The review the user is writing.
    var myRating by mutableIntStateOf(0)
    var myComment by mutableStateOf("")
    var sending by mutableStateOf(false)
        private set

    /** True while this place is in the favourites table on the phone. */
    val isFavorite = repository.favorites
        .map { list -> list.any { it.id == placeId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init { load() }

    private fun load() = viewModelScope.launch {
        try {
            place = repository.place(placeId)
            reviews = repository.reviews(placeId)
        } catch (e: Exception) {
            error = repository.errorMessage(e)
            // No connection: if it is a favourite, show the copy that is stored on the phone.
            if (place == null) place = repository.cachedFavorite(placeId)
            offline = true
        }
    }

    fun toggleFavorite() = viewModelScope.launch {
        val current = place ?: return@launch
        try {
            repository.setFavorite(current, !isFavorite.value)
            error = null
        } catch (e: Exception) {
            error = repository.errorMessage(e)
        }
    }

    fun sendReview() {
        if (sending) return
        sending = true
        viewModelScope.launch {
            try {
                reviews = repository.addReview(placeId, myRating, myComment)
                place = repository.place(placeId) // the average rating has changed
                myRating = 0
                myComment = ""
                error = null
            } catch (e: Exception) {
                error = repository.errorMessage(e)
            }
            sending = false
        }
    }
}

/** Screen 3: everything about one place, its reviews, and a form for the user's own review. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailScreen(onBack: () -> Unit, viewModel: PlaceDetailViewModel = viewModel()) {
    val context = LocalContext.current
    val place = viewModel.place
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(place?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    if (place != null) {
                        IconButton(onClick = {
                            shareText(context, "${place.name}\n${place.address}\n${mapsLink(place.lat, place.lng)}")
                        }) { Icon(Icons.Default.Share, stringResource(R.string.share)) }
                        IconButton(onClick = { viewModel.toggleFavorite() }) {
                            Icon(
                                if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                stringResource(if (isFavorite) R.string.remove_favorite else R.string.add_favorite),
                                tint = if (isFavorite) Color(0xFFD32F2F) else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (place == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                val error = viewModel.error
                if (error == null) CircularProgressIndicator() else Text(error, Modifier.padding(24.dp))
            }
            return@Scaffold
        }

        LazyColumn(
            Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { PhotoPager(place) }
            item { PlaceInfo(place) }
            item {
                Button(
                    onClick = { openDirections(context, place) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Icon(Icons.Default.LocationOn, null)
                    Text(stringResource(R.string.directions), Modifier.padding(start = 8.dp))
                }
            }
            viewModel.error?.let { message ->
                item {
                    Text(message, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
                }
            }
            if (!viewModel.offline) {
                item { ReviewForm(viewModel) }
                item {
                    Text(
                        stringResource(R.string.reviews, viewModel.reviews.size),
                        Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge,
                    )
                }
                items(viewModel.reviews, key = { it.id }) { ReviewRow(it) }
            }
        }
    }
}

/** Photos that can be swiped left and right. */
@Composable
private fun PhotoPager(place: Place) {
    val pager = rememberPagerState { maxOf(1, place.photos.size) }
    Box {
        HorizontalPager(pager) { page ->
            PlacePhoto(place.photos.getOrNull(page), Category.of(place.category), Modifier.fillMaxWidth().height(230.dp))
        }
        if (place.photos.size > 1) {
            Text(
                "${pager.currentPage + 1} / ${place.photos.size}",
                Modifier.align(Alignment.BottomEnd).padding(12.dp), color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun PlaceInfo(place: Place) {
    val category = Category.of(place.category)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(place.name, style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${category.emoji} ${stringResource(category.label)}", color = category.color)
            RatingText(place)
        }
        Text(place.description)
        HorizontalDivider()
        place.eventDate?.let { InfoRow(Icons.Default.DateRange, formatEventDate(it)) }
        if (place.hours.isNotEmpty()) InfoRow(Icons.Default.Info, stringResource(R.string.hours_value, place.hours))
        if (place.address.isNotEmpty()) InfoRow(Icons.Default.LocationOn, place.address)
        InfoRow(Icons.Default.Person, stringResource(R.string.added_by, place.ownerName))
    }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ReviewForm(viewModel: PlaceDetailViewModel) {
    val focus = LocalFocusManager.current
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.your_review), style = MaterialTheme.typography.titleMedium)
            StarRow(viewModel.myRating, onChange = { viewModel.myRating = it })
            OutlinedTextField(
                value = viewModel.myComment,
                onValueChange = { viewModel.myComment = it.take(500) },
                label = { Text(stringResource(R.string.comment)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    focus.clearFocus()
                    viewModel.sendReview()
                },
                enabled = viewModel.myRating > 0 && viewModel.myComment.isNotBlank() && !viewModel.sending,
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.send)) }
        }
    }
}

@Composable
private fun ReviewRow(review: Review) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(review.username, style = MaterialTheme.typography.titleSmall)
            StarRow(review.rating)
        }
        Text(review.comment)
        // The server's date looks like "2026-12-22 10:15:00"; the first 10 letters are the day.
        Text(review.createdAt.take(10), style = MaterialTheme.typography.labelSmall)
        HorizontalDivider()
    }
}
