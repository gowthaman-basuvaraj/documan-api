package com.basuvaraj.com.basuvaraj

import com.basuvaraj.auth.Auth
import com.basuvaraj.domain.Session
import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder.*
import io.javalin.http.UnauthorizedResponse

fun main() {
    val app = Javalin.create { cfg ->
        cfg.http.brotliAndGzipCompression()
        cfg.router.apiBuilder {
            path("/auth") {
                get("/init", Auth::init)
                get("/code", Auth::code)
                get("/logout", Auth::logout)
                get("/refresh", Auth::refreshToken)
            }
            path("/api") {
                before {
                    try {
                        val authToken = it.header("authorization")
                            ?.replace("bearer", "", ignoreCase = true)
                            ?.replace("bearer:", "", ignoreCase = true)
                            ?.trim() ?: throw UnauthorizedResponse("authorization not sent")

                        Session.setAuthorizedUser(
                            Auth.validateAuthToken(authToken, skipValidate = false)
                        )

                    } catch (e: Exception) {
                        throw UnauthorizedResponse("unable to validate auth-token")
                    }
                }
                get("/") {}
            }
        }
    }

    app.start(7654)
}