package com.cityguide.server

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Starts the real server with an empty temporary database and calls it like the app does. */
class ServerTest {

    private fun serverTest(block: suspend (HttpClient) -> Unit) = testApplication {
        val folder = Files.createTempDirectory("cityguide").toFile()
        application { cityGuide(folder) }
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.login(username: String): String =
        post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(Credentials(username, "123456"))
        }.body<LoginResult>().token

    private val newPlace = PlaceInput(
        name = "Test Kafe", category = "CAFE", description = "Deneme", lat = 36.88, lng = 30.70
    )

    @Test
    fun `seed data has places and events`() = serverTest { client ->
        val places = client.get("/places") { bearerAuth(client.login("ayse")) }.body<List<Place>>()
        assertEquals(CATEGORIES, places.map { it.category }.toSet())
        assertTrue(places.any { it.eventDate != null })
        assertEquals(4.5, places.first().averageRating)
    }

    @Test
    fun `register rejects taken names and short passwords`() = serverTest { client ->
        suspend fun register(name: String, password: String) = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(Credentials(name, password))
        }.status
        assertEquals(HttpStatusCode.Created, register("kerem", "secret1"))
        assertEquals(HttpStatusCode.Conflict, register("KEREM", "secret1"))
        assertEquals(HttpStatusCode.BadRequest, register("other", "123"))
    }

    @Test
    fun `wrong password and missing token are refused`() = serverTest { client ->
        val login = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(Credentials("ayse", "wrong-password"))
        }
        assertEquals(HttpStatusCode.BadRequest, login.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/places").status)
    }

    @Test
    fun `only the owner can edit or delete a place`() = serverTest { client ->
        val ayse = client.login("ayse")
        val mehmet = client.login("mehmet")
        val created = client.post("/places") {
            bearerAuth(ayse); contentType(ContentType.Application.Json); setBody(newPlace)
        }.body<Place>()

        val stranger = client.delete("/places/${created.id}") { bearerAuth(mehmet) }
        assertEquals(HttpStatusCode.Forbidden, stranger.status)

        val edited = client.put("/places/${created.id}") {
            bearerAuth(ayse); contentType(ContentType.Application.Json); setBody(newPlace.copy(name = "Yeni Ad"))
        }.body<Place>()
        assertEquals("Yeni Ad", edited.name)

        assertEquals(HttpStatusCode.NoContent, client.delete("/places/${created.id}") { bearerAuth(ayse) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/places/${created.id}") { bearerAuth(ayse) }.status)
    }

    @Test
    fun `a second review replaces the first one`() = serverTest { client ->
        val token = client.login("ayse")
        val place = client.post("/places") {
            bearerAuth(token); contentType(ContentType.Application.Json); setBody(newPlace)
        }.body<Place>()
        suspend fun review(rating: Int) = client.post("/places/${place.id}/reviews") {
            bearerAuth(token); contentType(ContentType.Application.Json); setBody(ReviewInput(rating, "Yorum"))
        }
        review(2)
        assertEquals(1, review(4).body<List<Review>>().size)
        assertEquals(HttpStatusCode.BadRequest, review(6).status)
        val updated = client.get("/places/${place.id}") { bearerAuth(token) }.body<Place>()
        assertEquals(4.0, updated.averageRating)
        assertEquals(1, updated.reviewCount)
    }

    @Test
    fun `favorites can be added and removed`() = serverTest { client ->
        val token = client.login("zeynep")
        suspend fun favorites() = client.get("/favorites") { bearerAuth(token) }.body<List<Place>>().map { it.id }
        client.put("/favorites/3") { bearerAuth(token) }
        client.put("/favorites/3") { bearerAuth(token) } // twice on purpose: must not fail
        assertEquals(listOf(3), favorites())
        client.delete("/favorites/3") { bearerAuth(token) }
        assertEquals(emptyList(), favorites())
    }

    @Test
    fun `an uploaded photo can be downloaded again`() = serverTest { client ->
        val bytes = byteArrayOf(1, 2, 3, 4)
        val result = client.submitFormWithBinaryData("/photos", formData {
            append("file", bytes, Headers.build {
                append(HttpHeaders.ContentType, "image/jpeg")
                append(HttpHeaders.ContentDisposition, "filename=\"photo.jpg\"")
            })
        }) { bearerAuth(client.login("ayse")) }.body<UploadResult>()
        assertContentEquals(bytes, client.get("/photos/${result.fileName}").readRawBytes())
    }
}
