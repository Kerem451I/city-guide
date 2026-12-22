package com.cityguide.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

// These classes match the JSON of the server (see Models.kt in the server module).

/**
 * A place or an event.
 *
 * @Serializable: Retrofit can create it from the server's JSON.
 * @Entity: Room can store it in the phone's own database. We only store favourites there,
 * so they can be opened without a connection.
 */
@Serializable
@Entity(tableName = "favorites")
data class Place(
    @PrimaryKey val id: Int,
    val name: String,
    val category: String,
    val description: String,
    val address: String,
    val hours: String,
    val eventDate: String? = null, // "2026-12-30T20:00" for events, null for places
    val lat: Double,
    val lng: Double,
    val ownerId: Int,
    val ownerName: String,
    val averageRating: Double,
    val reviewCount: Int,
    val photos: List<String>,
)

@Serializable
data class PlaceInput(
    val name: String,
    val category: String,
    val description: String,
    val address: String,
    val hours: String,
    val eventDate: String?,
    val lat: Double,
    val lng: Double,
    val photos: List<String>,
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

@Serializable
data class Credentials(val username: String, val password: String)

@Serializable
data class LoginResult(val token: String, val userId: Int, val username: String)

@Serializable
data class UploadResult(val fileName: String)

@Serializable
data class ErrorResult(val message: String)
