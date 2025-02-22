package com.basuvaraj.domain

import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.annotation.JsonDeserialize
import io.ebean.Database
import io.ebean.annotation.*
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

class SafeStringDeserializer : JsonDeserializer<String>() {

    companion object {
        private val regex = Regex("^[a-zA-Z0-9\\-_\\.]+$")

        fun isSafe(s: String) = regex.matches(s)
    }

    override fun deserialize(p: JsonParser, ctxt: DeserializationContext?): String {

        val text = p.text
        if (!isSafe(text)) throw IllegalArgumentException()
        return text
    }
}

enum class AuditType {
    CREATE, UPDATE, DELETE, VIEW
}


object DataNotFoundException : Exception() {
    private fun readResolve(): Any = DataNotFoundException
}

fun Database.findDataModelByEntityAndUniqId(entity: String, uniqId: String): DataModel {
    return find(DataModel::class.java)
        .where()
        .eq("uniqueIdentifier", uniqId)
        .eq("entityName", entity)
        .findOne() ?: throw DataNotFoundException
}

private fun seqName(entity: String) = "sequence_${entity}_${Session.currentTenant()}"

private val seqCreationCache = ConcurrentHashMap<String, Int>()
fun creatSeq(entity: String): Int {
    return seqCreationCache.computeIfAbsent(entity) {
        Session.database.sqlUpdate("CREATE SEQUENCE IF NOT EXISTS ${seqName(entity)} START 1;").execute()
    }
}

fun nextUniqId(entity: String): String {
    val s = Session.database
        .sqlQuery("SELECT nextval('${seqName(entity)}');")
        .findOne()?.getLong("nextval") ?: throw DataNotFoundException
    return "$entity-${"$s".padStart(6, '0')}"
}

@Entity
@Index(columnNames = ["audit_type", "entity", "unique_identifier", "tenant_id", "created_by"])
open class AuditLog : BaseTenantModel() {
    @Enumerated(EnumType.STRING)
    var auditType: AuditType = AuditType.CREATE

    var entity: String = ""
    var uniqueIdentifier: String = ""

    @DbJsonB
    @Index(
        definition = "create index audit_log_values_idx on audit_log using GIN (data)", platforms = [Platform.POSTGRES]
    )
    var data: Map<String, Any> = hashMapOf()

    @DbJsonB
    @Index(
        definition = "create index audit_log_changes_idx on audit_log using GIN (changes)",
        platforms = [Platform.POSTGRES]
    )
    var changes: Map<String, Any> = hashMapOf()
}

@Entity
@Index(unique = true, name = "entity_unique_id", columnNames = ["entity_name", "unique_identifier", "tenant_id"])
open class DataModel : BaseTenantModel() {

    @JsonDeserialize(using = SafeStringDeserializer::class)
    var uniqueIdentifier: String = ""

    @JsonDeserialize(using = SafeStringDeserializer::class)
    var entityName: String = ""

    @Index(definition = "create index data_jsonb_idx on data_model using GIN (data) ", platforms = [Platform.POSTGRES])
    @DbJsonB
    var data: MutableMap<String, Any> = hashMapOf()

    var deletedBy: String? = null
    var deletedOn: LocalDateTime? = null

}

@Entity
open class EntityModel : BaseTenantModel() {
    @Index(unique = true)
    @JsonDeserialize(using = SafeStringDeserializer::class)
    var name: String = ""

    //a kts script that will return true/false along with errors before saving
    var preSaveScript: String? = ""

    //a kts script that will do something ... returns void
    var postSaveScript: String? = ""

    //this will create extra actions/roles in keycloak
    //the default actions are create, update, view, delete
    @DbArray
    @DbDefault("{}")
    var actions: List<String> = emptyList()

    //allow only these fields, if this is empty, then all fields are allowed
    @DbArray
    @DbDefault("{}")
    var allowedFields: List<String> = emptyList()

    //enforce field types, if this is present, only fields that are present is validated
    @DbJsonB
    @DbDefault("{}")
    var allowedFieldTypes: Map<String, String> = hashMapOf()

    //when an entity is saved/updated audit logs will be populated, when this is empty, all fields are logged
    @DbArray
    @DbDefault("{}")
    var auditLogFields: List<String> = emptyList()

    @DbJsonB
    @DbDefault("{}")
    var preferences: MutableMap<String, Any> = hashMapOf()

    //if '0' then its auto saved, no approval steps are required, for further steps,
    //a user needs to have ROLE_ENTITY_APPROVE_LEVEL1, ROLE_ENTITY_APPROVE_LEVEL2 roles for further approvals
    @DbDefault("0")
    var approvalLevels: Int = 0
}