package com.cityguide.server

import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.http.content.staticFiles
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import io.ktor.util.cio.writeChannel
import io.ktor.utils.io.copyAndClose
import java.io.File
import java.util.UUID

/** Same list as Category.kt in the app. */
val CATEGORIES = setOf("CAFE", "STUDY", "RESTAURANT", "HISTORY", "NATURE", "CONCERT", "EXHIBITION")

/** The REST API: which address does what. */
fun Application.routes(repository: Repository, photoFolder: File) = routing {

    get("/") { call.respond(mapOf("status" to "City Guide server is running")) }

    // Photos are public, so the image library in the app can load them by address.
    staticFiles("/photos", photoFolder)

    // ---------- Register and login (no token needed) ----------

    post("/auth/register") {
        val input = call.receive<Credentials>()
        val username = input.username.trim()
        check(username.length in 3..20) { "Kullanıcı adı 3-20 karakter olmalı." }
        check(input.password.length in 6..50) { "Şifre 6-50 karakter olmalı." }
        val id = repository.createUser(username, input.password)
            ?: throw ApiException(HttpStatusCode.Conflict, "Bu kullanıcı adı alınmış.")
        call.respond(HttpStatusCode.Created, LoginResult(Tokens.create(id), id, username))
    }

    post("/auth/login") {
        val input = call.receive<Credentials>()
        val (id, username) = repository.checkLogin(input.username.trim(), input.password)
            ?: throw ApiException(HttpStatusCode.BadRequest, "Kullanıcı adı veya şifre yanlış.")
        call.respond(LoginResult(Tokens.create(id), id, username))
    }

    // ---------- Everything below needs a valid token ----------

    authenticate {
        get("/places") { call.respond(repository.allPlaces()) }

        get("/places/{id}") { call.respond(call.findPlace(repository)) }

        post("/places") {
            val input = call.receive<PlaceInput>().also(::validatePlace)
            val id = repository.createPlace(call.userId, input)
            call.respond(HttpStatusCode.Created, repository.place(id)!!)
        }

        put("/places/{id}") {
            val place = call.findOwnPlace(repository)
            val input = call.receive<PlaceInput>().also(::validatePlace)
            repository.updatePlace(place.id, input)
            call.respond(repository.place(place.id)!!)
        }

        delete("/places/{id}") {
            val place = call.findOwnPlace(repository)
            repository.deletePlace(place.id)
            call.respond(HttpStatusCode.NoContent)
        }

        get("/places/{id}/reviews") {
            call.respond(repository.reviews(call.findPlace(repository).id))
        }

        post("/places/{id}/reviews") {
            val place = call.findPlace(repository)
            val input = call.receive<ReviewInput>()
            check(input.rating in 1..5) { "Puan 1 ile 5 arasında olmalı." }
            check(input.comment.isNotBlank() && input.comment.length <= 500) { "Yorum 1-500 karakter olmalı." }
            repository.saveReview(place.id, call.userId, input)
            call.respond(HttpStatusCode.Created, repository.reviews(place.id))
        }

        get("/favorites") { call.respond(repository.favorites(call.userId)) }

        put("/favorites/{id}") {
            repository.addFavorite(call.userId, call.findPlace(repository).id)
            call.respond(HttpStatusCode.NoContent)
        }

        delete("/favorites/{id}") {
            repository.removeFavorite(call.userId, call.findPlace(repository).id)
            call.respond(HttpStatusCode.NoContent)
        }

        // The app first uploads each photo here, then sends the returned names with the place.
        post("/photos") {
            var savedName: String? = null
            call.receiveMultipart().forEachPart { part ->
                if (part is PartData.FileItem && savedName == null) {
                    // A random name, so two photos can never overwrite each other.
                    val name = "${UUID.randomUUID()}.jpg"
                    part.provider().copyAndClose(File(photoFolder, name).writeChannel())
                    savedName = name
                }
                part.release()
            }
            val name = savedName ?: throw ApiException(HttpStatusCode.BadRequest, "Fotoğraf bulunamadı.")
            call.respond(HttpStatusCode.Created, UploadResult(name))
        }
    }
}

// ---------- Small helpers ----------

/** Stops the request with "400 Bad Request" when [condition] is false. */
private fun check(condition: Boolean, message: () -> String) {
    if (!condition) throw ApiException(HttpStatusCode.BadRequest, message())
}

private fun validatePlace(input: PlaceInput) {
    check(input.name.isNotBlank() && input.name.length <= 80) { "Ad 1-80 karakter olmalı." }
    check(input.description.isNotBlank()) { "Açıklama boş olamaz." }
    check(input.category in CATEGORIES) { "Geçersiz kategori." }
    check(input.lat in -90.0..90.0 && input.lng in -180.0..180.0) { "Geçersiz konum." }
}

/** Reads {id} from the address and finds the place, or answers 404. */
private fun ApplicationCall.findPlace(repository: Repository): Place =
    parameters["id"]?.toIntOrNull()?.let(repository::place)
        ?: throw ApiException(HttpStatusCode.NotFound, "Mekan bulunamadı.")

/** Same as [findPlace], but only the user who added the place may continue. */
private fun ApplicationCall.findOwnPlace(repository: Repository): Place =
    findPlace(repository).also {
        if (it.ownerId != userId) {
            throw ApiException(HttpStatusCode.Forbidden, "Sadece kendi eklediğiniz mekanı değiştirebilirsiniz.")
        }
    }
