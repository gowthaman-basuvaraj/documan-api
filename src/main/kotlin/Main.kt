package com.basuvaraj

import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder.get
import io.javalin.apibuilder.ApiBuilder.path

fun main() {
    val app = Javalin.create {
        it.http.brotliAndGzipCompression()
        it.router.apiBuilder {
            path("/api") {
                get("/") {}
            }
        }
    }

    app.start(7654)
}