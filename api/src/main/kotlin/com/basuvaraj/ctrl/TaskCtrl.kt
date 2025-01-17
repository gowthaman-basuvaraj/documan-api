package com.basuvaraj.ctrl

import com.basuvaraj.domain.Comment
import com.basuvaraj.domain.Session.database
import com.basuvaraj.domain.WorkflowInstance
import com.basuvaraj.domain.dto.TaskDto
import com.basuvaraj.domain.dto.toTaskDto
import io.javalin.http.BadRequestResponse
import io.javalin.http.Context
import io.javalin.http.NotFoundResponse
import io.javalin.http.bodyAsClass
import io.javalin.openapi.*

data class Tags(val tags: List<String>)
object TaskCtrl {
    @OpenApi(
        path = "/api/tenant/task/{id}/comment",
        description = "Add Comment",
        methods = [HttpMethod.POST],
        requestBody = OpenApiRequestBody(content = [OpenApiContent(from = Comment::class)]),
        pathParams = [OpenApiParam(name = "id", type = Int::class, required = true)],
        responses = [
            OpenApiResponse("404", description = "Task not found for given id"),
            OpenApiResponse("400", description = "given id is Not Proper"),
            OpenApiResponse("200", content = [OpenApiContent(from = TaskDto::class)])
        ]

    )
    fun addComment(ctx: Context) {
        val cmt = ctx.bodyAsClass<Comment>()
        val id = ctx.pathParam("id").toLongOrNull() ?: throw BadRequestResponse()
        ctx.json(
            database.find(WorkflowInstance::class.java, id)?.apply {
                this.comments += listOf(cmt)
                update()
            }?.toTaskDto() ?: throw NotFoundResponse()
        )
    }

    @OpenApi(
        path = "/api/tenant/task/{id}/tag",
        description = "Manage Tags (operation will replace tags)",
        methods = [HttpMethod.POST],
        requestBody = OpenApiRequestBody(content = [OpenApiContent(from = Tags::class)]),
        pathParams = [OpenApiParam(name = "id", type = Int::class, required = true)],
        responses = [
            OpenApiResponse("404", description = "Task not found for given id"),
            OpenApiResponse("400", description = "given id is Not Proper"),
            OpenApiResponse("200", content = [OpenApiContent(from = TaskDto::class)])
        ]

    )
    fun manageTags(ctx: Context) {
        val cmt = ctx.bodyAsClass<Tags>()
        val id = ctx.pathParam("id").toLongOrNull() ?: throw BadRequestResponse()
        ctx.json(
            database.find(WorkflowInstance::class.java, id)?.apply {
                this.tags = cmt.tags
                update()
            }?.toTaskDto() ?: throw NotFoundResponse()
        )
    }
}