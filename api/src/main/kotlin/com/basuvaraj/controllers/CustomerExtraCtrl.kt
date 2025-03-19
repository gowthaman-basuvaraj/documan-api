package com.basuvaraj.controllers

import com.basuvaraj.domain.Session
import io.javalin.http.Context
import io.javalin.openapi.HttpMethod
import io.javalin.openapi.OpenApi
import io.javalin.openapi.OpenApiContent
import io.javalin.openapi.OpenApiResponse

object CustomerExtraCtrl {

    @OpenApi(
        summary = "get all gstins in the system",
        path = "/api/tenant/customer/gstin",
        methods = [HttpMethod.GET],
        pathParams = [],
        operationId = "getGstin",
        description = "get all gstins for all customers",
        tags = ["Customer"],
        queryParams = [],
        responses = [
            OpenApiResponse("200", [OpenApiContent(from = Array<String>::class, mimeType = "application/json")])
        ],
    )
    fun getGstin(ctx: Context) {
        val q = Session.database.sqlQuery("select unnest(gstins) as gstin from customer where tenant_id = ?")
        q.setParameter(1, Session.currentTenant()!!)
        ctx.json(
            q.findList().map { x -> x["gstin"] }
        )
    }
}
