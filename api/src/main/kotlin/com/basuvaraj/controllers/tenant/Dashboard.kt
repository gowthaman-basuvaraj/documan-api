package com.basuvaraj.controllers.tenant

import com.basuvaraj.domain.*
import io.javalin.http.Context
import io.javalin.openapi.*
import org.slf4j.LoggerFactory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class DashboardData(
    val taskName: String,
    val taskStatus: WorkflowStatus,
    val customer: Customer,
    val user: User,
    val startDateTime: LocalDateTime?,
    val dueDateTime: LocalDateTime?,
    val startedOn: LocalDateTime?,
    val completedOn: LocalDateTime?
)

object Dashboard {
    private val logger = LoggerFactory.getLogger("Dashboard")

    @OpenApi(
        summary = "get dashboard data",
        path = "/api/tenant/dashboard",
        methods = [HttpMethod.GET],
        pathParams = [],
        operationId = "getTenantDashboard",
        description = "get dashboard data",
        tags = ["Dashboard"],
        queryParams = [
            OpenApiParam(name = "customer", description = "id of customer, skip or send 0 for all"),
            OpenApiParam(name = "user", description = "id of user, skip or send 0 for all"),
            OpenApiParam(name = "from", description = "from date in yyyy-MM-dd format, skip to take from start of this month as default"),
            OpenApiParam(name = "to", description = "to date in yyyy-MM-dd format, skip to take today as default"),
        ],
        responses = [
            OpenApiResponse("200", [OpenApiContent(from = Array<DashboardData>::class, mimeType = "application/json")])
        ],
    )
    fun dashboard(ctx: Context) {
        val customerId = ctx.queryParam("customer")?.toLongOrNull() ?: 0L
        val userId = ctx.queryParam("user")?.toLongOrNull() ?: 0L
        val datePattern = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val from = ctx.queryParam("from")
        val to = ctx.queryParam("to")

        val fromDate: LocalDate = (try {
            if (from == null || !from.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) null
            else LocalDate.parse(from, datePattern)
        } catch (e: Exception) {
            null
        }) ?: LocalDate.now().withDayOfMonth(1)

        val toDate: LocalDate = (try {
            if (to == null || !to.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) null
            else LocalDate.parse(to, datePattern)
        } catch (e: Exception) {
            null
        }) ?: LocalDate.now()

        logger.warn("parsed $from => $fromDate, and $to => $toDate")

        ctx.json(
            Session.database.find(WorkflowInstance::class.java)
                .where()
                .apply {
                    if (customerId != 0L) {
                        eq("customer_id", customerId)
                    }
                    if (userId != 0L) {
                        eq("assigned_to_id", userId)
                    }
                    ge(
                        "createdAt",
                        fromDate.atStartOfDay()
                    )
                    le(
                        "createdAt",
                        toDate
                            .plusDays(1)
                            .atStartOfDay()
                            .minusSeconds(1)
                    )
                }
                .findList()
                .map {
                    DashboardData(
                        taskName = it.workflow!!.name,
                        taskStatus = it.workflowStatus,
                        customer = it.customer!!,
                        user = it.assignedTo!!,
                        startDateTime = it.startDateTime,
                        dueDateTime = it.dueDateTime,
                        startedOn = it.startedOn,
                        completedOn = it.completedOn
                    )
                }

        )

    }
}