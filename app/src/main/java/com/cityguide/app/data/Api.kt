package com.cityguide.app.data

import com.cityguide.app.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** Our own server. Retrofit writes the code behind these functions for us. */
interface CityGuideApi {
    @POST("auth/register") suspend fun register(@Body body: Credentials): LoginResult
    @POST("auth/login") suspend fun login(@Body body: Credentials): LoginResult

    @GET("places") suspend fun places(): List<Place>
    @GET("places/{id}") suspend fun place(@Path("id") id: Int): Place
    @POST("places") suspend fun createPlace(@Body body: PlaceInput): Place
    @PUT("places/{id}") suspend fun updatePlace(@Path("id") id: Int, @Body body: PlaceInput): Place
    @DELETE("places/{id}") suspend fun deletePlace(@Path("id") id: Int): Response<Unit>

    @GET("places/{id}/reviews") suspend fun reviews(@Path("id") id: Int): List<Review>
    @POST("places/{id}/reviews") suspend fun addReview(@Path("id") id: Int, @Body body: ReviewInput): List<Review>

    @GET("favorites") suspend fun favorites(): List<Place>
    @PUT("favorites/{id}") suspend fun addFavorite(@Path("id") id: Int): Response<Unit>
    @DELETE("favorites/{id}") suspend fun removeFavorite(@Path("id") id: Int): Response<Unit>

    @Multipart
    @POST("photos") suspend fun uploadPhoto(@Part file: MultipartBody.Part): UploadResult
}

/** Nominatim: the free address search of OpenStreetMap. */
interface NominatimApi {
    /** Text -> coordinates. [viewbox] makes results near the visible map come first. */
    @GET("search?format=jsonv2&limit=1&accept-language=tr")
    suspend fun search(@Query("q") text: String, @Query("viewbox") viewbox: String): List<NominatimPlace>

    /** Coordinates -> address. */
    @GET("reverse?format=jsonv2&accept-language=tr")
    suspend fun reverse(@Query("lat") lat: Double, @Query("lon") lng: Double): NominatimPlace
}

@Serializable
data class NominatimPlace(
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    @SerialName("display_name") val displayName: String = "",
)

/** Ignore JSON fields that we have no property for. */
val json = Json { ignoreUnknownKeys = true }

/** Full address of a photo that is stored on the server. */
fun photoUrl(fileName: String) = "${BuildConfig.SERVER_URL}photos/$fileName"

fun createCityGuideApi(session: Session): CityGuideApi {
    // The interceptor runs for every request: it adds the login token to the header.
    val client = OkHttpClient.Builder().addInterceptor { chain ->
        val token = session.user.value?.token
        val request = chain.request().newBuilder()
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()
        val response = chain.proceed(request)
        // 401 = the token is not valid any more, so go back to the login screen.
        if (response.code == 401) session.clear()
        response
    }.build()
    return retrofit(BuildConfig.SERVER_URL, client).create(CityGuideApi::class.java)
}

fun createNominatimApi(): NominatimApi {
    // Nominatim's rules ask every app to introduce itself with a User-Agent.
    val client = OkHttpClient.Builder().addInterceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", BuildConfig.APPLICATION_ID).build())
    }.build()
    return retrofit("https://nominatim.openstreetmap.org/", client).create(NominatimApi::class.java)
}

private fun retrofit(baseUrl: String, client: OkHttpClient) = Retrofit.Builder()
    .baseUrl(baseUrl)
    .client(client)
    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
    .build()
