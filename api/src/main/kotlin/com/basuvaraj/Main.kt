package com.basuvaraj

import com.basuvaraj.auth.Auth
import com.basuvaraj.controllers.admin.AdminCtrl
import com.basuvaraj.domain.Session
import com.basuvaraj.domain.Session.currentRoles
import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder.*
import io.javalin.http.UnauthorizedResponse
import io.javalin.openapi.OpenApiInfo
import io.javalin.openapi.plugin.OpenApiPlugin
import io.javalin.openapi.plugin.redoc.ReDocPlugin
import io.javalin.openapi.plugin.swagger.SwaggerPlugin

fun main() {
    Class.forName("org.postgresql.Driver")
    val app = Javalin.create { cfg ->
        cfg.registerPlugin(OpenApiPlugin { pluginConfig ->
            pluginConfig.withDefinitionConfiguration { version, definition ->
                definition.withInfo { info: OpenApiInfo ->
                    info.title = "Documan API v$version"
                }
            }
        })
        cfg.registerPlugin(SwaggerPlugin())
        cfg.registerPlugin(ReDocPlugin())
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
                path("/admin") {
                    before {
                        if (!currentRoles().contains("ROLE_ADMIN")) {
                            throw UnauthorizedResponse("user does not have role role_admin")
                        }
                    }
                    path("/tenants") {
                        get("", AdminCtrl.TenantCtrl::getAll)
                        post("", AdminCtrl.TenantCtrl::save)
                        delete("/{id}", AdminCtrl.TenantCtrl::delete)
                    }
                    path("/roles") {
                        get("", AdminCtrl.RoleCtrl::getAll)
                        post("", AdminCtrl.RoleCtrl::save)
                        delete("/{id}", AdminCtrl.RoleCtrl::delete)
                    }
                    path("/users") {
                        get("", AdminCtrl.UserCtrl::getAll)
                        post("", AdminCtrl.UserCtrl::save)
                        delete("/{id}", AdminCtrl.UserCtrl::delete)
                    }
                    path("/documentTypes") {
                        get("", AdminCtrl.DocumentTypeCtrl::getAll)
                        post("", AdminCtrl.DocumentTypeCtrl::save)
                        delete("/{id}", AdminCtrl.DocumentTypeCtrl::delete)
                    }
                }
            }
        }
    }

    app.start(7654)
}