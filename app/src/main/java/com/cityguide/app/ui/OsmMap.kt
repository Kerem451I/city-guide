package com.cityguide.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

/** Centre of Antalya: used until we know where the phone is. */
val ANTALYA = GeoPoint(36.8841, 30.7056)

/** One pin on the map. */
data class MapPin(
    val point: GeoPoint,
    val emoji: String,
    val color: Color,
    val selected: Boolean = false,
    val onClick: () -> Unit = {},
)

/**
 * Remembers where the map is looking. It is kept in a ViewModel, so after the screen
 * is rotated the new map opens at the same position and zoom.
 */
class MapCamera(var center: GeoPoint = ANTALYA, var zoom: Double = 14.5) {
    /** When this changes, the map slides to the new point. */
    var target by mutableStateOf<GeoPoint?>(null)
        private set

    fun moveTo(point: GeoPoint) { target = point }
    fun targetReached() { target = null }
}

/**
 * OpenStreetMap inside Compose. osmdroid's MapView is a classic Android View,
 * and AndroidView { } is the bridge that places a classic View in a Compose screen.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmMap(
    camera: MapCamera,
    pins: List<MapPin>,
    myLocation: GeoPoint?,
    modifier: Modifier = Modifier,
    onMapClick: (GeoPoint) -> Unit = {},
) {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true) // zoom with two fingers
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 4.0
            isTilesScaledToDpi = true
            controller.setZoom(camera.zoom)
            controller.setCenter(camera.center)
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?) = saveCamera()
                override fun onZoom(event: ZoomEvent?) = saveCamera()
                private fun saveCamera(): Boolean {
                    if (width > 0) { // ignore events before the map has a size
                        camera.center = GeoPoint(mapCenter.latitude, mapCenter.longitude)
                        camera.zoom = zoomLevelDouble
                    }
                    return false
                }
            })
            // While a finger is on the map, a scrolling page around it must not scroll.
            setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_DOWN) view.parent.requestDisallowInterceptTouchEvent(true)
                false
            }
        }
    }

    // The map downloads tiles only while the screen is visible.
    LifecycleResumeEffect(mapView) {
        mapView.onResume()
        onPauseOrDispose { mapView.onPause() }
    }
    DisposableEffect(mapView) { onDispose { mapView.onDetach() } }

    LaunchedEffect(camera.target) {
        camera.target?.let {
            mapView.controller.animateTo(it, maxOf(camera.zoom, 15.0), 600L)
            camera.targetReached()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.clipToBounds(),
        // update runs again when the pins or the location change: draw everything from scratch.
        update = { map ->
            map.overlays.clear()
            map.overlays += MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean { onMapClick(p); return true }
                override fun longPressHelper(p: GeoPoint) = false
            })
            myLocation?.let { point ->
                map.overlays += Marker(map).apply {
                    position = point
                    icon = locationDot(context)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    setOnMarkerClickListener { _, _ -> true }
                }
            }
            // The selected pin is drawn last, so it is on top.
            pins.sortedBy { it.selected }.forEach { pin ->
                map.overlays += Marker(map).apply {
                    position = pin.point
                    icon = pinIcon(context, pin)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setOnMarkerClickListener { _, _ -> pin.onClick(); true }
                }
            }
            map.invalidate()
        },
    )
}

/** Draws a pin: a coloured circle with a point below it and the category's emoji inside. */
private fun pinIcon(context: Context, pin: MapPin): Drawable {
    val dp = context.resources.displayMetrics.density
    val size = (if (pin.selected) 52 else 40) * dp
    val height = size * 1.25f
    val bitmap = Bitmap.createBitmap(size.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val radius = size / 2
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pin.color.toArgb() }

    val tail = Path().apply {
        moveTo(radius * 0.45f, radius * 1.7f)
        lineTo(radius * 1.55f, radius * 1.7f)
        lineTo(radius, height)
        close()
    }
    canvas.drawPath(tail, paint)
    canvas.drawCircle(radius, radius, radius, paint)
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(radius, radius, radius * 0.8f, paint)

    paint.textSize = size * 0.45f
    paint.textAlign = Paint.Align.CENTER
    val middle = radius - (paint.ascent() + paint.descent()) / 2
    canvas.drawText(pin.emoji, radius, middle, paint)
    return BitmapDrawable(context.resources, bitmap)
}

/** The blue dot that shows where the user is. */
private fun locationDot(context: Context): Drawable {
    val size = 22 * context.resources.displayMetrics.density
    val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(size / 2, size / 2, size / 2, paint)
    paint.color = 0xFF1A73E8.toInt()
    canvas.drawCircle(size / 2, size / 2, size * 0.36f, paint)
    return BitmapDrawable(context.resources, bitmap)
}
