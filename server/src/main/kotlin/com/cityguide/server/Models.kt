package com.cityguide.server

import kotlinx.serialization.Serializable

// The classes in this file describe the JSON that travels between the app and the server.
// @Serializable lets Kotlin convert them to JSON and back automatically.

/** Sent by the app for both register and login. */
@Serializable
data class Credentials(val username: String, val password: String)

/** Answer to a successful register/login. The app sends [token] with every later request. */
@Serializable
data class LoginResult(val token: String, val userId: Int, val username: String)

/** A place or an event on the map. It is an event when [eventDate] is filled in. */
@Serializable
data class Place(
    val id: Int,
    val name: String,
    val category: String,
    val description: String,
    val address: String,
    val hours: String,
    val eventDate: String?,      // for example "2026-12-30T20:00", null for normal places
    val lat: Double,
    val lng: Double,
    val ownerId: Int,            // the user who added it
    val ownerName: String,
    val averageRating: Double,   // 0.0 when there are no reviews yet
    val reviewCount: Int,
    val photos: List<String>,    // file names, downloaded from /photos/{name}
)

/** Sent by the app when a place is created or edited. */
@Serializable
data class PlaceInput(
    val name: String,
    val category: String,
    val description: String,
    val address: String = "",
    val hours: String = "",
    val eventDate: String? = null,
    val lat: Double,
    val lng: Double,
    val photos: List<String> = emptyList(),
)

@Serializable
data class Review(
    val id: Int,
    val placeId: Int,
    val username: String,
    val rating: Int,
    val comment: String,
    val createdAt: String,
)

@Serializable
data class ReviewInput(val rating: Int, val comment: String)

/** Answer to a photo upload: the name the server saved the file under. */
@Serializable
data class UploadResult(val fileName: String)

/** Every error answer looks like this. The app shows [message] to the user. */
@Serializable
data class ErrorResult(val message: String)
