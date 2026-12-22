package com.cityguide.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import java.io.File

/** Start of the back-end. Press the green arrow next to main() in Android Studio to run it. */
fun main() {
    // 0.0.0.0 = accept connections from the emulator and from phones on the same Wi-Fi.
    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
        cityGuide(dataFolder())
    }.start(wait = true)
}

/** Always server/data, whether we start from Android Studio (project folder) or from Gradle (server folder). */
private fun dataFolder() = if (File("server").isDirectory) File("server/data") else File("data")

/** Connects all parts of the server. Tests call it with a temporary folder. */
fun Application.cityGuide(dataFolder: File) {
    val photoFolder = File(dataFolder, "photos").apply { mkdirs() }
    val repository = Repository(Database(File(dataFolder, "cityguide.db")))
    seedIfEmpty(repository, photoFolder)

    install(ContentNegotiation) { json() }   // objects <-> JSON
    installAuth(repository)                   // token check
    install(StatusPages) {                    // errors -> JSON error messages
        exception<ApiException> { call, e -> call.respond(e.status, ErrorResult(e.message!!)) }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResult("Geçersiz istek."))
        }
        exception<Throwable> { call, e ->
            call.application.environment.log.error("Unexpected error", e)
            call.respond(HttpStatusCode.InternalServerError, ErrorResult("Sunucu hatası."))
        }
    }
    routes(repository, photoFolder)
}

/** Thrown by a route when the request can't be done; StatusPages turns it into an answer. */
class ApiException(val status: HttpStatusCode, message: String) : Exception(message)
