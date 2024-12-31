package com.basuvaraj.controllers.admin

import com.basuvaraj.domain.DocumentType
import com.basuvaraj.domain.Role
import com.basuvaraj.domain.Session.database
import com.basuvaraj.domain.Tenant
import com.basuvaraj.domain.User
import com.basuvaraj.domain.dto.*
import io.javalin.http.Context
import io.javalin.http.NotFoundResponse
import io.javalin.openapi.*

object AdminCtrl {
    object TenantCtrl {
        @OpenApi(
            summary = "Get all Tenants",
            operationId = "getAllTenants",
            tags = ["Tenant"],
            responses = [OpenApiResponse(
                "200",
                [OpenApiContent(from = Array<TenantDto>::class, mimeType = "application/json")]
            )],
            path = "/api/admin/tenants",
            methods = [HttpMethod.GET],
        )
        fun getAll(it: Context) {
            it.json(
                database.find(Tenant::class.java).findList().map { it.toDto() }
            )
        }

        @OpenApi(
            summary = "Save a Tenant",
            operationId = "saveTenant",
            tags = ["Tenant"],
            requestBody = OpenApiRequestBody([OpenApiContent(from = TenantDto::class, mimeType = "application/json")]),
            responses = [OpenApiResponse(
                "200",
                [OpenApiContent(from = TenantDto::class, mimeType = "application/json")]
            )],
            path = "/api/admin/tenants",
            methods = [HttpMethod.POST]
        )
        fun save(it: Context) {
            val t = it.bodyAsClass(TenantDto::class.java)
            if (t.id == 0L) {
                database.save(Tenant().apply {
                    fromDto(t)
                })
            } else {
                database.update(
                    database.find(Tenant::class.java, t.id)?.apply {
                        fromDto(t)
                    } ?: throw NotFoundResponse()
                )
            }
            it.json(t)
        }


        @OpenApi(
            summary = "Delete a Tenant",
            operationId = "deleteTenant",
            tags = ["Tenant"],
            pathParams = [OpenApiParam("id", String::class)],
            responses = [
                OpenApiResponse(
                    "200",
                    [OpenApiContent(from = TenantDto::class, mimeType = "application/json")]
                ),
            ],
            path = "/api/admin/tenants",
            methods = [HttpMethod.DELETE]
        )
        fun delete(it: Context) {
            it.json(
                database.find(Tenant::class.java, it.pathParam("id"))?.apply {
                    delete()
                }?.toDto() ?: throw NotFoundResponse()
            )
        }
    }

    object UserCtrl {

        @OpenApi(
            summary = "Get all Users",
            operationId = "getAllUsers",
            tags = ["User"],
            responses = [
                OpenApiResponse(
                    "200",
                    [OpenApiContent(from = Array<UserDto>::class, mimeType = "application/json")]
                ),
            ],
            path = "/api/admin/users",
            methods = [HttpMethod.GET]
        )
        fun getAll(it: Context) {
            it.json(
                database.find(User::class.java).findList().map { it.toDto() }
            )
        }

        @OpenApi(
            summary = "Save a User",
            operationId = "saveUser",
            tags = ["User"],
            requestBody = OpenApiRequestBody([OpenApiContent(from = UserDto::class, mimeType = "application/json")]),
            responses = [OpenApiResponse(
                "200",
                [OpenApiContent(from = UserDto::class, mimeType = "application/json")]
            )],
            path = "/api/admin/users",
            methods = [HttpMethod.POST]
        )
        fun save(it: Context) {
            val t = it.bodyAsClass(UserDto::class.java)
            if (t.id == 0L) {
                database.save(User().apply {
                    fromDto(t)
                })
            } else {
                database.update(
                    database.find(User::class.java, t.id)?.apply {
                        fromDto(t)
                    } ?: throw NotFoundResponse()
                )
            }
            it.json(t)
        }

        @OpenApi(
            summary = "Delete a User",
            operationId = "deleteUser",
            tags = ["User"],
            pathParams = [OpenApiParam("id", String::class)],
            responses = [OpenApiResponse("200", [OpenApiContent(UserDto::class)])],
            path = "/api/admin/users",
            methods = [HttpMethod.DELETE]
        )
        fun delete(it: Context) {
            it.json(
                database.find(User::class.java, it.pathParam("id"))?.apply {
                    delete()
                }?.toDto() ?: throw NotFoundResponse()
            )
        }
    }


    object DocumentTypeCtrl {

        @OpenApi(
            summary = "Get all DocumentTypes",
            operationId = "getAllDocumentTypes",
            tags = ["DocumentType"],
            responses = [OpenApiResponse(
                "200",
                [OpenApiContent(from = Array<DocumentTypeDto>::class, mimeType = "application/json")]
            )],
            path = "/api/admin/documentTypes",
            methods = [HttpMethod.GET]
        )
        fun getAll(it: Context) {
            it.json(
                database.find(DocumentType::class.java).findList().map { it.toDto() }
            )
        }

        @OpenApi(
            summary = "Save a DocumentType",
            operationId = "saveDocumentType",
            tags = ["DocumentType"],
            requestBody = OpenApiRequestBody(
                [OpenApiContent(
                    from = DocumentTypeDto::class,
                    mimeType = "application/json"
                )]
            ),
            responses = [OpenApiResponse(
                "200",
                [OpenApiContent(from = DocumentTypeDto::class, mimeType = "application/json")]
            )],
            path = "/api/admin/documentTypes",
            methods = [HttpMethod.POST]
        )
        fun save(it: Context) {
            val t = it.bodyAsClass(DocumentTypeDto::class.java)
            if (t.id == 0L) {
                database.save(DocumentType().apply {
                    fromDto(t)
                })
            } else {
                database.update(
                    database.find(DocumentType::class.java, t.id)?.apply {
                        fromDto(t)
                    } ?: throw NotFoundResponse()
                )
            }
            it.json(t)
        }

        @OpenApi(
            summary = "Delete a DocumentType",
            operationId = "deleteDocumentType",
            tags = ["DocumentType"],
            pathParams = [OpenApiParam("id", String::class)],
            responses = [OpenApiResponse("200", [OpenApiContent(DocumentTypeDto::class)])],
            path = "/api/admin/documentTypes",
            methods = [HttpMethod.DELETE]
        )
        fun delete(it: Context) {
            it.json(
                database.find(DocumentType::class.java, it.pathParam("id"))?.apply {
                    delete()
                }?.toDto() ?: throw NotFoundResponse()
            )
        }
    }


    object RoleCtrl {

        @OpenApi(
            summary = "Get all Roles",
            operationId = "getAllRoles",
            tags = ["Role"],
            responses = [OpenApiResponse("200", [OpenApiContent(Array<RoleDto>::class)])],
            path = "/api/admin/roles",
            methods = [HttpMethod.GET]
        )
        fun getAll(it: Context) {
            it.json(
                database.find(Role::class.java).findList().map { it.toDto() }
            )
        }

        @OpenApi(
            summary = "Save a Role",
            operationId = "saveRole",
            tags = ["Role"],
            requestBody = OpenApiRequestBody([OpenApiContent(RoleDto::class)]),
            responses = [OpenApiResponse("200", [OpenApiContent(RoleDto::class)])],
            path = "/api/admin/roles",
            methods = [HttpMethod.POST]
        )
        fun save(it: Context) {
            val t = it.bodyAsClass(RoleDto::class.java)
            if (t.id == 0L) {
                database.save(Role().apply {
                    fromDto(t)
                })
            } else {
                database.update(
                    database.find(Role::class.java, t.id)?.apply {
                        fromDto(t)
                    } ?: throw NotFoundResponse()
                )
            }
            it.json(t)
        }

        @OpenApi(
            summary = "Delete a Role",
            operationId = "deleteRole",
            tags = ["Role"],
            pathParams = [OpenApiParam("id", String::class)],
            responses = [OpenApiResponse("200", [OpenApiContent(RoleDto::class)])],
            path = "/api/admin/roles",
            methods = [HttpMethod.DELETE]
        )
        fun delete(it: Context) {
            it.json(
                database.find(Role::class.java, it.pathParam("id"))?.apply {
                    delete()
                }?.toDto() ?: throw NotFoundResponse()
            )
        }
    }


}