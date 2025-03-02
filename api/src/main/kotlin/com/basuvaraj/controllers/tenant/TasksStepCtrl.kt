package com.basuvaraj.controllers.tenant

import com.basuvaraj.domain.*
import com.basuvaraj.domain.Session.currentUser
import com.basuvaraj.domain.Session.database
import com.basuvaraj.domain.dto.TaskDetailsDto
import com.basuvaraj.domain.dto.toTaskDetailsDto
import io.javalin.http.BadRequestResponse
import io.javalin.http.Context
import io.javalin.http.NotFoundResponse
import io.javalin.http.bodyAsClass
import io.javalin.openapi.*
import org.apache.commons.logging.LogFactory
import java.time.LocalDateTime

data class TaskStep(
    val action: TaskAction = TaskAction.NEXT,
    val step: WorkflowHistory,
    val status: WorkflowStatus,
    val comment: Comment? = null,
    val description: String = ""
)

object TasksStepCtrl {
    private val logger = LogFactory.getLog(TasksStepCtrl::class.java)

    @OpenApi(
        summary = "get task for viewing",
        path = "/api/tenant/task/{id}/view",
        methods = [HttpMethod.GET],
        pathParams = [OpenApiParam("id", type = Int::class, description = "id of task")],
        operationId = "viewTask",
        description = "get task for viewing (de-duping the history with only the latest step, or send detailed = true for non-dedup)",
        tags = ["Task"],
        queryParams = [OpenApiParam("detailed", type = Boolean::class, description = "show all steps in the workflow (false by default)")],
        responses = [
            OpenApiResponse("404", description = "task not found"),
            OpenApiResponse("200", [OpenApiContent(from = TaskDetailsDto::class, mimeType = "application/json")])
        ],
    )
    fun view(ctx: Context) {
        val taskId = ctx.pathParam("id")
        val detailed = ctx.queryParam("detailed")?.toBooleanStrictOrNull() ?: false
        val wi = database.find(WorkflowInstance::class.java, taskId) ?: throw NotFoundResponse("task not found")

        val wf = wi.workflow ?: throw NotFoundResponse("workflow not found")

        wi.workflowDetails = wi.workflowDetails.copy(
            history = if (detailed) wi.workflowDetails.history else filterHistoryToLatest(wi.workflowDetails.history, wf)
        )

        ctx.json(wi.toTaskDetailsDto())

    }

    private fun filterHistoryToLatest(history: List<WorkflowHistory>, wf: Workflow): List<WorkflowHistory> {

        return wf.workflowSteps.mapNotNull { step ->
            history.filter { it.stepId == step.idx }.sortedByDescending {
                when (it.status) {
                    WorkflowStatus.BLOCKED -> it.blockedOn
                    WorkflowStatus.COMPLETED -> it.completedOn
                    null, WorkflowStatus.STARTED, WorkflowStatus.PENDING -> it.startedOn
                }
            }.firstOrNull()
        }
    }

    @OpenApi(
        summary = "save/move task to next step",
        path = "/api/tenant/task/{id}/next",
        methods = [HttpMethod.POST],
        operationId = "nextStep",
        pathParams = [OpenApiParam("id", type = Int::class, description = "id of task")],
        description = "save/move task to next step",
        tags = ["Task"],
        requestBody = OpenApiRequestBody(content = [OpenApiContent(TaskStep::class)]),
        responses = [
            OpenApiResponse("400", description = "invalid step details"),
            OpenApiResponse("404", description = "task not found"),
            OpenApiResponse("404", description = "workflow not found"),
            OpenApiResponse("200", [OpenApiContent(from = TaskDetailsDto::class, mimeType = "application/json")])
        ]
    )
    fun next(ctx: Context) {
        val taskId = ctx.pathParam("id")
        val tn = ctx.bodyAsClass<TaskStep>()
        logger.warn("TaskStep for $taskId => $tn")
        val wi = database.find(WorkflowInstance::class.java, taskId) ?: throw NotFoundResponse("task not found")

        val wf = wi.workflow ?: throw NotFoundResponse("workflow not found")
        val wfAllSteps = wf.workflowSteps
        if (wfAllSteps.isEmpty()) throw BadRequestResponse("no steps found for workflow")

        val wfStep = wf.workflowSteps.firstOrNull { it.idx == tn.step.stepId }
            ?: throw NotFoundResponse("step not found for ${tn.step.stepId}")

        val lastStep = wf.workflowSteps.last()
        val firstStep = wf.workflowSteps.first()
        val nextStatus = tn.status
        val currStatus = wi.workflowStatus
        val uploadedCount = tn.step.workflowStep.requiredDocs.filter { it.documentId != null }.size
        val requiredCount = wfStep.requiredDocs.size
        val docsOK = requiredCount == uploadedCount

        if (tn.step.stepId == firstStep.idx) {
            if (tn.status != WorkflowStatus.STARTED) {
                throw BadRequestResponse("status should be STARTED for first step")
            }
        }

        if (!docsOK && tn.action == TaskAction.NEXT) {
            throw BadRequestResponse("required $requiredCount documents, but $uploadedCount is sent")
        }

        for (reqDoc in wfStep.requiredDocs) {
            for (sntDoc in tn.step.workflowStep.requiredDocs) {
                if (reqDoc.docType == sntDoc.docType) {
                    val dt = database.find(DocumentType::class.java)
                        .where()
                        .eq("name", reqDoc.docType)
                        .findOne() ?: throw BadRequestResponse("documentType not found for ${reqDoc.docType}")
                    if (dt.isPersonal && sntDoc.personId == null) {
                        throw BadRequestResponse("person is required for personal document type, ${reqDoc.docType}")
                    }
                }
            }
        }

        if (currStatus == WorkflowStatus.COMPLETED && tn.action == TaskAction.SAVE) {
            throw BadRequestResponse("Cannot Send Completed Status, when Save Action")
        }

        if (nextStatus == WorkflowStatus.COMPLETED) {
            if (currStatus != WorkflowStatus.STARTED &&
                currStatus != WorkflowStatus.BLOCKED
            ) {
                throw BadRequestResponse("step ${tn.step.stepId} is not started/blocked, so cannot be completed")
            }
        }

        if (nextStatus == WorkflowStatus.BLOCKED) {
            if (currStatus != WorkflowStatus.STARTED) {
                throw BadRequestResponse("step ${tn.step.stepId} is not started, so cannot be blocked")
            }
        }

        if (nextStatus == WorkflowStatus.COMPLETED) {
            if (lastStep.idx != tn.step.stepId) {
                throw BadRequestResponse("step ${tn.step.stepId} is not last step, so cannot be completed")
            }
        }

        wi.workflowDetails = wi.workflowDetails.copy(
            currentStatus = nextStatus,
            history = wi.workflowDetails.history + WorkflowHistory(
                stepId = tn.step.stepId,
                name = tn.step.name,
                startedOn = if (nextStatus == WorkflowStatus.STARTED) LocalDateTime.now() else null,
                blockedOn = if (nextStatus == WorkflowStatus.BLOCKED) LocalDateTime.now() else null,
                completedOn = if (nextStatus == WorkflowStatus.COMPLETED) LocalDateTime.now() else null,
                workflowStep = tn.step.workflowStep,
                comments = if (tn.comment == null) emptyList() else listOf(tn.comment),
                description = tn.description,
                status = nextStatus
            ),
        )
        wi.workflowStatus = nextStatus
        when (nextStatus) {
            WorkflowStatus.STARTED -> {
                wi.startedOn = LocalDateTime.now()
            }
            WorkflowStatus.COMPLETED -> {
                wi.completedOn = LocalDateTime.now()
            }
            WorkflowStatus.BLOCKED -> {
                wi.blockedOn = LocalDateTime.now()
            }
            else -> {
                logger.debug("step $nextStatus is not of interest")
            }
        }
        wi.lastAction = tn.action
        if (tn.comment != null && tn.comment.text.isNotEmpty()) {
            logger.warn("Saving Comment {}", tn.comment)
            wi.comments += tn.comment.copy(by = currentUser(), at = LocalDateTime.now())
        }

        if (tn.action == TaskAction.NEXT) {
            when (tn.status) {
                WorkflowStatus.COMPLETED -> {
                    logger.warn("task[${tn.step.name}] is completed, set current & next step to null")
                    wi.currentStep = null
                    wi.nextStep = null
                }

                WorkflowStatus.BLOCKED -> {
                    logger.warn("task[${tn.step.name}] is blocked, set current & next step to  ${tn.step.stepId}, ${tn.step.stepId + 1}")
                    wi.currentStep = tn.step.stepId
                    wi.nextStep = tn.step.stepId + 1
                }

                else -> {
                    logger.warn("task[${tn.step.name}] is started, set current & next step to  ${tn.step.stepId+1}, ${tn.step.stepId + 2}")

                    wi.currentStep = tn.step.stepId + 1
                    wi.nextStep = tn.step.stepId + 2
                }
            }
        } else if (tn.action == TaskAction.BACK) {
            if (tn.step.stepId == firstStep.idx) {
                throw BadRequestResponse("cannot go back from first step")
            }
            logger.warn("task[${tn.step.name}] is going back, set current & next step to  ${tn.step.stepId-1}, ${tn.step.stepId}")

            wi.currentStep = tn.step.stepId - 1
            wi.nextStep = tn.step.stepId
        } else { //save
            logger.warn("task[${tn.step.name}] is save, set current & next step to  ${tn.step.stepId}, ${tn.step.stepId+1}")

            wi.currentStep = tn.step.stepId
            //set this to null, if this is last step
            if (tn.step.stepId == lastStep.idx) {
                wi.nextStep = null
            } else {
                wi.nextStep = tn.step.stepId + 1
            }
        }
        wi.save()
        ctx.json(wi.toTaskDetailsDto())
    }
}