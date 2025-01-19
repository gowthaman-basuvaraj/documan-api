package com.basuvaraj.controllers.tenant

import com.basuvaraj.domain.Session.database
import com.basuvaraj.domain.WorkflowHistory
import com.basuvaraj.domain.WorkflowInstance
import com.basuvaraj.domain.WorkflowStatus
import com.basuvaraj.domain.dto.TaskDto
import com.basuvaraj.domain.dto.toTaskDto
import io.javalin.http.BadRequestResponse
import io.javalin.http.Context
import io.javalin.http.NotFoundResponse
import io.javalin.http.bodyAsClass
import io.javalin.openapi.*

data class TaskNext(
    val step: WorkflowHistory,
    val status: WorkflowStatus,
)

object TasksStepCtrl {
    @OpenApi(
        path = "/api/tenant/task/{id}/next",
        methods = [HttpMethod.POST],
        operationId = "nextStep",
        description = "move task to next step",
        tags = ["Task"],
        requestBody = OpenApiRequestBody(content = [OpenApiContent(TaskNext::class)]),
        responses = [
            OpenApiResponse("400", description = "invalid step details"),
            OpenApiResponse("404", description = "task not found"),
            OpenApiResponse("404", description = "workflow not found"),
            OpenApiResponse("200", [OpenApiContent(from = TaskDto::class, mimeType = "application/json")])
        ],

        )
    fun next(ctx: Context) {
        val taskId = ctx.pathParam("id")
        val tn = ctx.bodyAsClass<TaskNext>()
        val wi = database.find(WorkflowInstance::class.java, taskId) ?: throw NotFoundResponse("task not found")
        //no history, or step = prev + 1
        val isStepOK =
            (wi.workflowDetails.history.isEmpty() && tn.step.stepId == 1)
                    || tn.step.stepId == wi.workflowDetails.history.last().stepId + 1
        if (!isStepOK) throw BadRequestResponse("step ${tn.step.stepId} is not valid")
        val wf = wi.workflow ?: throw NotFoundResponse("workflow not found")
        val wfStep = wf.workflowSteps.firstOrNull { it.idx == tn.step.stepId }
            ?: throw NotFoundResponse("step not found for ${tn.step.stepId}")
        val docsOK = wfStep.requiredDocs.size == tn.step.workflowStep.requiredDocs.filter { it.documentId != null }.size
        if (!docsOK) throw BadRequestResponse("docs mismatch")
        //todo: do more through check

        wi.workflowDetails = wi.workflowDetails.copy(
            currentStatus = tn.status,
            history = wi.workflowDetails.history + WorkflowHistory(
                stepId = tn.step.stepId,
                name = tn.step.name,
                startedOn = tn.step.startedOn,
                blockedOn = tn.step.blockedOn,
                completedOn = tn.step.completedOn,
                workflowStep = tn.step.workflowStep
            ),
        )
        wi.workflowStatus = tn.status
        wi.save()
        ctx.json(wi.toTaskDto())
    }
}