package com.basuvaraj.controllers

import com.basuvaraj.domain.*
import com.basuvaraj.domain.Session.database
import com.basuvaraj.domain.Session.om
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.annotation.JsonDeserialize
import io.ebean.RawSqlBuilder
import io.javalin.http.BadRequestResponse
import io.javalin.http.Context
import io.javalin.http.HttpStatus
import io.javalin.http.bodyAsClass
import io.javalin.openapi.*
import org.slf4j.LoggerFactory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

enum class QueryParamType {
    STRING, NUMBER, DATETIME, DATE
}


@JsonDeserialize(using = QueryParamDeSerializer::class)
sealed class QueryParam {
    data class StrParam(val str: String) : QueryParam()
    data class NumberParam(val nbr: Number) : QueryParam()
    data class BooleanParam(val bool: Boolean) : QueryParam()
    data class ComplexParam(val type: QueryParamType, val value: String) : QueryParam() {
        fun getValueComplex(): Any {
            return when (type) {
                QueryParamType.STRING -> value
                QueryParamType.NUMBER -> (if (value.matches(Regex("\\d+"))) value.toLongOrNull() else value.toDoubleOrNull())
                    ?: throw IllegalArgumentException("$value is not a number")

                QueryParamType.DATETIME -> try {
                    LocalDateTime.parse(
                        value,
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    )
                } catch (e: DateTimeParseException) {
                    throw IllegalArgumentException("unable to parse $value as datetime")
                }

                QueryParamType.DATE -> try {
                    LocalDate.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                } catch (e: DateTimeParseException) {
                    throw IllegalArgumentException("unable to parse $value as date")
                }
            }
        }
    }

    fun getValue(): Any {
        return when (this) {
            is ComplexParam -> getValueComplex()
            is StrParam -> str
            is NumberParam -> nbr
            is BooleanParam -> bool
        }
    }
}

class QueryParamDeSerializer : JsonDeserializer<QueryParam>() {
    override fun deserialize(p: JsonParser, ctxt: DeserializationContext?): QueryParam {
        val node = p.readValueAsTree<JsonNode>()
        return if (node.isTextual) {
            QueryParam.StrParam(node.asText())
        } else if (node.isNumber) {
            QueryParam.NumberParam(node.numberValue())
        } else if (node.isBoolean) {
            QueryParam.BooleanParam(node.booleanValue())
        } else if (node.isObject) {
            QueryParam.ComplexParam(
                QueryParamType.valueOf(node.get("type").textValue()),
                node.get("value").textValue(),
            )
        } else {
            throw BadRequestResponse("unable to find valid query param for $node")
        }
    }

}

object Entities {
    private val logger = LoggerFactory.getLogger("Entities")
    private val OK = mapOf("status" to true)

    @OpenApi(
        path = "/api/tenant/{entity}/{id}",
        methods = [HttpMethod.DELETE],
        tags = ["Entity"],
        operationId = "deleteAnEntity",

        summary = "delete an entity for a given id",
        description = "delete an entity for a given id",
        pathParams = [
            OpenApiParam(name = "entity", type = String::class),
            OpenApiParam(name = "id", type = String::class),
        ],
        responses = [
            OpenApiResponse("200"),
            OpenApiResponse("404"),
        ]
    )
    fun delete(ctx: Context) {
        val e = database.findDataModelByEntityAndUniqId(ctx.pathParam("entity"), ctx.pathParam("id"))
        e.deletedBy = Session.currentUser()
        e.deletedOn = LocalDateTime.now()
        e.update()
        e.delete()
        ctx.json(OK)
    }


    @OpenApi(
        path = "/api/tenant/{entity}/{id}",
        methods = [HttpMethod.PUT],
        operationId = "updateAnEntity",

        description = "update an entity for a given id",
        pathParams = [
            OpenApiParam(name = "entity", type = String::class),
            OpenApiParam(name = "id", type = String::class),
        ],
        tags = ["Entity"],

        queryParams = [
        ],
        requestBody = OpenApiRequestBody(
            required = true,
            content = [
                OpenApiContent(from = Map::class, example = "{\"prop1\":\"value1\", \"prop2\", \"value2\"}")
            ]
        ),
        responses = [
            OpenApiResponse("200"),
            OpenApiResponse("404"),
        ]
    )
    fun update(ctx: Context) {
        val e = database.findDataModelByEntityAndUniqId(ctx.pathParam("entity"), ctx.pathParam("id"))

        val newData = ctx.bodyAsClass<Map<String, Any>>()
        verifyKeys(newData)
        e.data.putAll(newData)

        e.update()
        ctx.json(OK)
    }

    private fun verifyKeys(newData: Map<String, Any>) {
        newData.keys.forEach { key ->
            if (!SafeStringDeserializer.isSafe(key)) throw IllegalArgumentException("$key contains invalid characters")
        }
    }


    @OpenApi(
        summary = "Search all Entity",
        description = "Search all Entity",

        pathParams = [
            OpenApiParam(name = "entity", type = String::class),
        ],
        operationId = "searchAllEntity",
        path = "/api/tenant/{entity}/search",
        tags = ["Entity"],
        methods = [HttpMethod.POST],
        requestBody = OpenApiRequestBody(
            content = [
                OpenApiContent(
                    from = SearchParams::class, example = """{
  "dateRange": ["2024-05-01", "2024-05-24"],
  "createdBy":"gowthaman",
  "orderBy": "sysPk desc",
  "params": {
    "number": "KA01HD6677",
    "owner": "gowthaman"
  }
}"""
                )
            ]
        ),
        responses = [
            OpenApiResponse(
                "200",
                [OpenApiContent(from = Array<DataModel>::class, mimeType = "application/json")],
            )
        ],
    )
    fun search(ctx: Context) {
        val sql = ctx.bodyAsClass<SearchParams>()
        verifyKeys(sql.params)

        val entity = ctx.pathParam("entity").lowercase()
        val noCreatedFilter =
            Session.currentRoles().any { it.contains("ADMIN", ignoreCase = true) } || sql.createdBy.isNullOrEmpty()
        val createdFilter = if (noCreatedFilter) "" else "and created_by = :cBy"
        val searchJsonMap = sql.params.map { e -> Pair(e.key, e.value.getValue()) }
            .filter {
                val second = it.second
                if (second is String) {
                    second.isNotEmpty()
                } else {
                    true
                }
            }
            .toMap()
        logger.warn("convert ${sql.params} to $searchJsonMap")
        val fl = database.find(DataModel::class.java)
            .setRawSql(
                RawSqlBuilder.parse(
                    """
                select sys_pk,
                       deleted_on,
                       deleted,
                       version,
                       created_at,
                       modified_at,
                       deleted_by,
                       tags,
                       comments,
                       tenant_id,
                       unique_identifier,
                       entity_name,
                       data,
                       created_by,
                       modified_by
                from data_model
                where entity_name = :e
                  and created_at between :from and :to
                  and data @> cast(:search as jsonb)
                  and deleted = false
                  $createdFilter
                  order by ${sql.orderBy}
            """.trimIndent()
                ).create()
            )
            .setParameter("from", sql.dateRange.first())
            .setParameter("to", sql.dateRange.last().plusDays(1))
            .setParameter("e", entity)
            .setParameter("search", om.writeValueAsString(searchJsonMap))
            .apply {
                if (!noCreatedFilter) {
                    logger.warn("Set Created By Filter to ${Session.currentUser()}")
                    setParameter("cBy", Session.currentUser())
                }
            }
            .findList()

        logger.warn("Search jsonMap [$searchJsonMap] => ${fl.size} entries")

        ctx.json(fl)

    }


    @OpenApi(
        summary = "Get all Entity",
        description = "Get all Entity",
        operationId = "getAllEntity",
        path = "/api/tenant/{entity}",

        pathParams = [
            OpenApiParam(name = "entity", type = String::class),
        ],
        queryParams = [
            OpenApiParam("orderBy", example = "createdAt"),
            OpenApiParam("order", example = "desc"),
            OpenApiParam("page", example = "1", type = Int::class),
        ],
        tags = ["Entity"],
        methods = [HttpMethod.GET],
        responses = [
            OpenApiResponse(
                "200",
                [OpenApiContent(from = Array<DataModel>::class, mimeType = "application/json")],
                headers = [
                    OpenApiParam("x-max-pages", description = "maximum pages in this result", type = Int::class),
                    OpenApiParam("x-current-page", description = "current page of result", type = Int::class),
                    OpenApiParam("x-total-records", description = "total number of records", type = Int::class),
                    OpenApiParam("x-per-page", description = "number of records per page", type = Int::class)
                ]
            )
        ],
    )
    fun getAll(ctx: Context) {
        val entity = ctx.pathParam("entity").uppercase()
        val page = ctx.queryParam("page")?.toInt() ?: 1
        val perPage = ctx.queryParam("perPage")?.toInt() ?: 100
        val orderBy = ctx.queryParam("orderBy") ?: "sysPk"
        val order = ctx.queryParam("order") ?: "desc"
        val records = database.find(DataModel::class.java)
            .where()
            .eq("entityName", entity.lowercase())
            .setFirstRow((page - 1) * perPage)
            .setMaxRows(perPage)
            .orderBy("$orderBy $order")
            .findPagedList()

        ctx.json(records.list)
            .header("x-max-pages", records.totalPageCount.toString())
            .header("x-current-page", page.toString())
            .header("x-total-records", records.totalCount.toString())
            .header("x-per-page", perPage.toString())
    }


    @OpenApi(
        path = "/api/tenant/{entity}/next",
        methods = [HttpMethod.GET],
        description = "get next seq number entity",
        summary = "get next seq number entity",
        operationId = "getSeqNoOfEntity",
        tags = ["Entity"],
        pathParams = [
            OpenApiParam(name = "entity", type = String::class),
        ],
        responses = [
            OpenApiResponse("200", content = [OpenApiContent(from = SequenceNumber::class)]),
        ]
    )
    fun getNextSeqNo(ctx: Context) {
        val entity = ctx.pathParam("entity").uppercase()

        val prefix = "$entity/"

        val cnt = (database.find(DataModel::class.java)
            .where()
            .eq("entityName", entity.lowercase())
            .findCount() + 1)
            .toString()
            .padStart(6, '0')

        val seq = SequenceNumber(prefix + cnt)
        ctx.json(seq).status(HttpStatus.OK)
    }

    @OpenApi(
        path = "/api/tenant/{entity}/{id}",
        methods = [HttpMethod.GET],
        description = "get an entity",
        operationId = "getAnEntity",

        tags = ["Entity"],
        pathParams = [
            OpenApiParam(name = "entity", type = String::class),
            OpenApiParam(name = "id", type = String::class, description = "unique identifier"),
        ],
        responses = [
            OpenApiResponse("200", content = [OpenApiContent(from = DataModel::class)]),
            OpenApiResponse("404")
        ]
    )
    fun view(it: Context) {
        database.save(
            AuditLog().apply {
                auditType = AuditType.VIEW
                entity = it.pathParam("entity")
                uniqueIdentifier = it.pathParam("id")
            }
        )
        it.json(
            database.findDataModelByEntityAndUniqId(it.pathParam("entity"), it.pathParam("id"))
        )
    }


    @OpenApi(
        path = "/api/tenant/{entity}",
        methods = [HttpMethod.POST],
        description = "create an entity",
        summary = "create an entity",
        operationId = "createAnEntity",

        tags = ["Entity"],
        pathParams = [
            OpenApiParam(name = "entity", type = String::class),
        ],
        requestBody = OpenApiRequestBody(
            required = true,
            content = [
                OpenApiContent(from = DataModel::class)
            ]
        ),
        responses = [
            OpenApiResponse("200"),
        ]
    )
    fun create(ctx: Context) {

        val entity = ctx.pathParam("entity")


        //may be approval flow is configured?
        val setupEntity = database.find(EntityModel::class.java)
            .where()
            .eq("name", entity)
            .findOne()

        creatSeq(entity)
        val dataModel = ctx.bodyAsClass<DataModel>().apply {
            this.entityName = entity
            if (this.uniqueIdentifier.isEmpty()) {
                this.uniqueIdentifier = nextUniqId(entity)
            }
        }
        verifyKeys(dataModel.data)

        database.save(
            dataModel.apply {
                if (setupEntity != null) {

                    val allowedFields = setupEntity.allowedFields.map { it.lowercase() }
                    if (allowedFields.isNotEmpty()) {

                        val moreFields =
                            dataModel.data.keys.map { it.lowercase() }.filter { !allowedFields.contains(it) }

                        if (moreFields.isNotEmpty()) {
                            logger.warn("Data Keys = ${dataModel.data.keys} is more than $allowedFields, extra fields = $moreFields")
                            throw BadRequestResponse("data contains more fields than allowed")
                        }

                        setupEntity.allowedFieldTypes.forEach { (key, expectedType) ->

                            val valueFromUser = dataModel.data[key] ?: return@forEach
                            val isDate = expectedType.equals("date", ignoreCase = true)
                            val isDateTime = expectedType.equals("datetime", ignoreCase = true)
                            val isTime = expectedType.equals("time", ignoreCase = true)
                            if (isDate || isDateTime || isTime) {
                                //this should be a string of a particular format
                                if (valueFromUser !is String) {
                                    throw BadRequestResponse("field $key, is of type ${valueFromUser.javaClass.simpleName} expected $expectedType")
                                } else {
                                    val dtPattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")
                                    val dtmPattern = Regex("^\\d{4}-\\d{2}-\\d{2}\\s\\d{2}:\\d{2}$")
                                    val timePattern = Regex("^\\d{2}:\\d{2}$")


                                    if (isDate
                                        && !dtPattern.matches(valueFromUser)
                                        && !isValidDate(valueFromUser)
                                    ) {
                                        throw BadRequestResponse("field $key, is of type ${valueFromUser.javaClass.simpleName} expected $expectedType")
                                    }


                                    if (isDateTime
                                        && !dtmPattern.matches(valueFromUser)
                                        && !isValidDateTime(valueFromUser)
                                    ) {
                                        throw BadRequestResponse("field $key, is of type ${valueFromUser.javaClass.simpleName} expected $expectedType")
                                    }

                                    if (isTime
                                        && !timePattern.matches(valueFromUser)
                                        && !isValidTime(valueFromUser)
                                    ) {
                                        throw BadRequestResponse("field $key, is of type ${valueFromUser.javaClass.simpleName} expected $expectedType")
                                    }
                                }
                            }
                            if (valueFromUser.javaClass.simpleName != expectedType) {
                                throw BadRequestResponse("field $key, is of type ${valueFromUser.javaClass.simpleName} expected $expectedType")
                            }
                        }
                    }


                }
            }
        )



        database.save(
            AuditLog().apply {
                this.auditType = AuditType.CREATE
                this.entity = entity
                this.uniqueIdentifier = dataModel.uniqueIdentifier
                this.data = dataModel.data
            }
        )
        ctx.json(OK)
    }

    private fun isValidDate(f: String) = try {
        LocalDate.parse(f, DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        true
    } catch (e: Exception) {
        false
    }

    private fun isValidDateTime(f: String) = try {
        LocalDateTime.parse(f, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        true
    } catch (e: Exception) {
        false
    }

    private fun isValidTime(f: String) = try {
        LocalTime.parse(f, DateTimeFormatter.ofPattern("HH:mm"))
        true
    } catch (e: Exception) {
        false
    }
}

data class SearchParams(
    val params: Map<String, QueryParam> = mapOf(),
    val createdBy: String?,
    val dateRange: List<LocalDate> = listOf(LocalDate.now().minusDays(7), LocalDate.now()),
    val orderBy: String = "sysPk asc"
)

data class SequenceNumber(val uniqueIdentifier: String)

