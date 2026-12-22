package com.cityguide.app.data

import android.content.Context
import android.net.Uri
import com.cityguide.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The single place where the screens get their data. It decides whether something
 * comes from the server (Retrofit) or from the phone's own database (Room).
 */
class Repository(
    private val context: Context,
    private val api: CityGuideApi,
    private val nominatim: NominatimApi,
    private val favoriteDao: FavoriteDao,
    private val session: Session,
) {
    val user: StateFlow<LoginResult?> = session.user

    // ---------- Login ----------

    suspend fun login(username: String, password: String) =
        startSession(api.login(Credentials(username, password)))

    suspend fun register(username: String, password: String) =
        startSession(api.register(Credentials(username, password)))

    private suspend fun startSession(login: LoginResult) {
        favoriteDao.deleteAll() // don't show the favourites of the previous user
        session.save(login)
    }

    suspend fun logout() {
        favoriteDao.deleteAll()
        session.clear()
    }

    // ---------- Places and reviews ----------

    suspend fun places(): List<Place> = api.places()

    suspend fun myPlaces(): List<Place> = api.places().filter { it.ownerId == user.value?.userId }

    suspend fun place(id: Int): Place = api.place(id)

    /** Creates a new place, or changes an existing one when [id] is given. */
    suspend fun savePlace(id: Int?, input: PlaceInput): Place =
        if (id == null) api.createPlace(input) else api.updatePlace(id, input)

    suspend fun deletePlace(id: Int) {
        api.deletePlace(id).orThrow()
        favoriteDao.delete(id)
    }

    suspend fun reviews(placeId: Int): List<Review> = api.reviews(placeId)

    suspend fun addReview(placeId: Int, rating: Int, comment: String): List<Review> =
        api.addReview(placeId, ReviewInput(rating, comment))

    /** Reads the chosen photo from the phone, sends it, and returns its name on the server. */
    suspend fun uploadPhoto(uri: Uri): String {
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } ?: throw IOException("Photo can't be read")
        val type = (context.contentResolver.getType(uri) ?: "image/jpeg").toMediaType()
        return api.uploadPhoto(
            MultipartBody.Part.createFormData("file", "photo.jpg", bytes.toRequestBody(type))
        ).fileName
    }

    // ---------- Favourites: saved on the server, copied to the phone ----------

    /** Always read from the phone, so the list also works offline. */
    val favorites: Flow<List<Place>> = favoriteDao.all()

    suspend fun cachedFavorite(id: Int): Place? = favoriteDao.find(id)

    /** Replaces the copy on the phone with the list on the server. */
    suspend fun refreshFavorites() = favoriteDao.replaceAll(api.favorites())

    suspend fun setFavorite(place: Place, favorite: Boolean) {
        if (favorite) {
            api.addFavorite(place.id).orThrow()
            favoriteDao.insert(listOf(place))
        } else {
            api.removeFavorite(place.id).orThrow()
            favoriteDao.delete(place.id)
        }
    }

    // ---------- Address search (OpenStreetMap) ----------

    /** Looks for an address or a place name around the given point. */
    suspend fun searchAddress(text: String, nearLat: Double, nearLng: Double): NominatimPlace? {
        val viewbox = "${nearLng - 0.5},${nearLat + 0.5},${nearLng + 0.5},${nearLat - 0.5}"
        return nominatim.search(text, viewbox).firstOrNull()
    }

    suspend fun addressOf(lat: Double, lng: Double): String = nominatim.reverse(lat, lng).displayName

    // ---------- Errors ----------

    /** Turns an exception into a message that can be shown to the user. */
    fun errorMessage(error: Exception): String = when (error) {
        // The server answered with an error: show the server's own message.
        is HttpException -> try {
            json.decodeFromString<ErrorResult>(error.response()!!.errorBody()!!.string()).message
        } catch (_: Exception) {
            context.getString(R.string.error_server)
        }
        // No answer at all.
        is IOException -> context.getString(R.string.error_connection)
        else -> context.getString(R.string.error_server)
    }

    /** Functions that return a Response don't throw by themselves when the server says "error". */
    private fun Response<Unit>.orThrow() {
        if (!isSuccessful) throw HttpException(this)
    }
}
