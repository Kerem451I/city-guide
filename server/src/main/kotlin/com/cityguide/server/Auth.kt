package com.cityguide.server

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Login with JWT (JSON Web Token).
 *
 * After a correct login the server gives the app a signed text (the token) that contains the
 * user's id. The app sends it back in the "Authorization: Bearer ..." header of every request.
 * Nobody can change the id inside the token, because the signature would no longer match.
 */
object Tokens {
    // The key that signs the tokens. For a real product it must be set as an environment variable.
    private val algorithm = Algorithm.HMAC256(System.getenv("JWT_SECRET") ?: "city-guide-demo-secret")

    val verifier = JWT.require(algorithm).build()

    fun create(userId: Int): String = JWT.create()
        .withClaim("userId", userId)
        .withExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS))
        .sign(algorithm)
}

/** Teaches Ktor how to check the token. Routes inside authenticate { } use this check. */
fun Application.installAuth(repository: Repository) {
    install(Authentication) {
        jwt {
            verifier(Tokens.verifier)
            validate { credential ->
                val userId = credential.payload.getClaim("userId").asInt()
                // The user must still exist (the database may have been reset).
                if (userId != null && repository.userExists(userId)) JWTPrincipal(credential.payload) else null
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorResult("Lütfen tekrar giriş yapın."))
            }
        }
    }
}

/** The id of the logged-in user who sent this request. */
val ApplicationCall.userId: Int
    get() = principal<JWTPrincipal>()!!.payload.getClaim("userId").asInt()
