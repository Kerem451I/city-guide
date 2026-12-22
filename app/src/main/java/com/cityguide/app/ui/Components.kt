package com.cityguide.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.cityguide.app.R
import com.cityguide.app.data.Place
import com.cityguide.app.data.photoUrl
import org.osmdroid.util.GeoPoint
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Small pieces of UI and helper functions that more than one screen uses.

private val StarColor = Color(0xFFF5A623)

/** Shows a photo from the server, or the category's emoji when there is no photo. */
@Composable
fun PlacePhoto(photo: String?, category: Category, modifier: Modifier = Modifier) {
    Box(modifier.background(category.color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Text(category.emoji, style = MaterialTheme.typography.headlineLarge)
        if (photo != null) {
            AsyncImage(
                model = photoUrl(photo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** "★ 4.5 (12)" */
@Composable
fun RatingText(place: Place) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Star, null, tint = StarColor, modifier = Modifier.size(18.dp))
        Text(
            if (place.reviewCount == 0) stringResource(R.string.no_rating)
            else String.format(Locale.getDefault(), "%.1f (%d)", place.averageRating, place.reviewCount),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/** Five stars. They can be tapped only when [onChange] is given. */
@Composable
fun StarRow(rating: Int, onChange: ((Int) -> Unit)? = null) {
    Row {
        for (star in 1..5) {
            val color = if (star <= rating) StarColor else MaterialTheme.colorScheme.outlineVariant
            if (onChange == null) {
                Icon(Icons.Default.Star, null, tint = color, modifier = Modifier.size(18.dp))
            } else {
                IconButton(onClick = { onChange(star) }) {
                    Icon(
                        Icons.Default.Star, stringResource(R.string.give_stars, star),
                        tint = color, modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
    }
}

/** The summary card of a place. Used on the map, in the nearby list and on the saved screen. */
@Composable
fun PlaceCard(
    place: Place,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    distance: String? = null,
    actions: @Composable () -> Unit = {},
) {
    val category = Category.of(place.category)
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlacePhoto(place.photos.firstOrNull(), category, Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f)) {
                Text(
                    place.name, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(stringResource(category.label), distance).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = category.color,
                )
                RatingText(place)
                Text(
                    place.eventDate?.let(::formatEventDate) ?: place.hours,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            actions()
        }
    }
}

/** "2026-12-30T20:00" -> "30.12.2026 20:00" */
fun formatEventDate(date: String): String =
    LocalDateTime.parse(date).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))

/** Distance in metres between two points on the earth. */
fun distanceBetween(from: GeoPoint, place: Place): Double = from.distanceToAsDouble(GeoPoint(place.lat, place.lng))

/** 350.0 -> "350 m", 2400.0 -> "2.4 km" */
fun formatDistance(metres: Double): String =
    if (metres < 1000) "${metres.toInt()} m" else String.format(Locale.getDefault(), "%.1f km", metres / 1000)

// ---------- Implicit intents: we say WHAT we want, Android finds an app that can do it ----------

/** Opens the share menu (WhatsApp, e-mail, ...) with the given text. */
fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, null))
}

/** A web link that shows a point in Google Maps, on any phone or computer. */
fun mapsLink(lat: Double, lng: Double) = "https://www.google.com/maps/search/?api=1&query=$lat,$lng"

/** "Yol Tarifi Al": opens directions in Google Maps, or in another map app or the browser if it is missing. */
fun openDirections(context: Context, place: Place) {
    val point = "${place.lat},${place.lng}"
    val attempts = listOf(
        Intent(Intent.ACTION_VIEW, "google.navigation:q=$point".toUri()).setPackage("com.google.android.apps.maps"),
        Intent(Intent.ACTION_VIEW, "geo:$point?q=$point(${Uri.encode(place.name)})".toUri()),
        Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/dir/?api=1&destination=$point".toUri()),
    )
    for (intent in attempts) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // No app for this intent, try the next one.
        }
    }
    Toast.makeText(context, R.string.no_maps_app, Toast.LENGTH_LONG).show()
}
