package com.basuvaraj.domain

import com.basuvaraj.auto.*
import com.basuvaraj.config.auto.DbOp
import io.ebean.Model
import io.ebean.annotation.*
import io.ebean.annotation.Index
import io.javalin.http.BadRequestResponse
import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.*

enum class AttributeType {
    TEXT, DATE, FILE
}

enum class UserType {
    ADMIN, USER
}

enum class CustomerType {
    INDIVIDUAL, BUSINESS
}

data class Tags(val tags: List<String>)
data class CommentDto(val text: String, val url: String = "") {
    fun toComment() = Comment(text = this.text, url = this.url, at = LocalDateTime.now(), by = Session.currentUser())
}
data class Comment(
    var text: String,
    val at: LocalDateTime = LocalDateTime.now(),
    var by: String = Session.currentUser(),
    var url: String? = null
) : Comparable<Comment> {
    override fun compareTo(other: Comment): Int {
        return at.compareTo(other.at)
    }

}

data class Attribute(
    val name: String,
    val description: String,
    val value: Any?,
    val attrType: AttributeType
)


@MappedSuperclass
abstract class SimpleBaseModel : Model() {

    @Id
    @GeneratedValue
    @ReadonlyDto
    var id: Long = 0L

    @WhenCreated
    @ReadonlyDto
    var createdAt: LocalDateTime = LocalDateTime.now()

    @WhenModified
    @ReadonlyDto
    var modifiedAt: LocalDateTime = LocalDateTime.now()

    @WhoCreated
    @ReadonlyDto
    var createdBy: String = ""

    @WhoModified
    @ReadonlyDto
    var modifiedBy: String = ""

    @Version
    @SkipDto
    var version: Long = 1L

    @SoftDelete
    @SkipDto
    var deleted: Boolean = false

}

@MappedSuperclass
open class BaseModel : SimpleBaseModel() {

    @DbArray
    @ReadonlyDto
    var tags: List<String> = arrayListOf()

    @DbJsonB
    @ReadonlyDto
    var comments: Set<Comment> = hashSetOf()

    @DbJsonB
    @ReadonlyDto
    var attributes: Map<String, Attribute> = hashMapOf()
}

@Entity
@Index(name = "uniq_doc_type", columnNames = ["name"], unique = true)
@Dto(extraDto = [ExtraDto("DocumentTypeViewDto", readonly = true)])
@Api(paths = [Path("/api/admin/documentType", readDto = "DocumentTypeViewDto")])
open class DocumentType : BaseModel() {
    var name: String = ""
    var description: String = ""
    var isPersonal: Boolean = false

    @DbJsonB
    var requiredAttr: List<Attribute> = arrayListOf()

}

@Entity
@Dto(extraDto = [ExtraDto("TenantViewDto", readonly = true)])
@Api(paths = [Path(path = "/api/admin/tenant", readDto = "TenantViewDto")])
class Tenant : BaseModel() {

    var name: String = ""
    var domain: String = ""

    @DbArray
    var gstins: List<String> = emptyList()

    @DbArray
    var emails: List<String> = emptyList()

    @DbArray
    var phones: List<String> = emptyList()

    @Column(columnDefinition = "text")
    var address: String = ""

}

@MappedSuperclass
open class BaseTenantModel : BaseModel() {
    @TenantId
    @SkipDto //this should not come from UI, this should be populated
    var tenantId: Long? = null
}

@Entity
@Table(name = "users")
@Index(name = "unique_users", unique = true, columnNames = ["user_name"])
@Dto(extraDto = [ExtraDto("UserViewDto", readonly = true)])
@Api(
    paths = [
        Path("/api/admin/user", readDto = "UserViewDto"),
        Path(
            "/api/tenant/user", "Tenant User", "UserDto", "UserViewDto",
            QueryFilters(QueryFilter("tenantId", DbOp.EQ, "Session.currentTenant()!!")),
            "this.tenantId = Session.currentTenant()"
        )
    ]
)
open class User : BaseModel() {
    var userName: String = ""

    @Enumerated(EnumType.STRING)
    var userType: UserType? = UserType.ADMIN

    @DbArray
    var roles: List<String> = emptyList()

    var tenantId: Long? = null

    @SkipDto
    var keycloakId: String? = null

    @SkipDto
    var keycloakSyncAt: LocalDateTime? = null
}

@Entity
open class UserSession : SimpleBaseModel() {
    @ManyToOne
    var user: User? = null
    var sessionId: UUID? = null
    var loginAt: LocalDateTime? = null
    var logoutAt: LocalDateTime? = null
    var authToken: String? = null
    var ipAddress: String? = null

    @DbArray
    var roles: List<String> = emptyList()
}

@Entity
@Table(name = "roles")
@Dto(extraDto = [ExtraDto(name = "RoleViewDto", readonly = true)])
@Api(
    paths = [
        Path("/api/admin/role", readDto = "RoleViewDto"),
    ]
)
open class Role : SimpleBaseModel() {
    @Index(unique = true)
    var name: String = ""

    var description: String = ""

    @SkipDto
    var keycloakId: String? = null

    @SkipDto
    var keycloakSyncAt: LocalDateTime? = null
}

@Entity
open class KeycloakCommunication : SimpleBaseModel() {
    @DbJsonB
    var request: Any? = null

    @DbJsonB
    var response: Any? = null
    var purpose: String? = null
    var requestOk: Boolean = false
    var responseCode: Int = 200
    var responseOk: Boolean = false
}

@Entity
@Dto(extraDto = [ExtraDto(name = "CustomerViewDto", readonly = true)])
@Api(paths = [Path("/api/tenant/customer", readDto = "CustomerViewDto", addComment = true, manageTags = true)])
class Customer : BaseTenantModel() {
    var name: String = ""

    @DbArray
    var gstins: List<String> = emptyList()

    @DbArray
    var emails: List<String> = emptyList()

    @DbArray
    var phones: List<String> = emptyList()

    @Column(columnDefinition = "text")
    var address: String = ""

    @Enumerated(EnumType.STRING)
    var customerType: CustomerType = CustomerType.BUSINESS
}


@Entity
@Dto(extraDto = [ExtraDto(name = "CustomerPersonViewDto", readonly = true)])
@Api(paths = [Path("/api/tenant/person", name = "Customer Contact", readDto = "CustomerPersonViewDto")])
class CustomerPerson : BaseTenantModel() {
    @ManyToOne(optional = false)
    @DbDefault("0")
    var customer: Customer? = null
    var name: String = ""

    @DbArray
    @DbDefault("{}")
    var phones: List<String> = arrayListOf()

    @DbArray
    @DbDefault("{}")
    var emails: List<String> = arrayListOf()

    @Column(columnDefinition = "text")
    var address: String = ""
}

@Entity
@Dto(
    extraDto = [
        ExtraDto(name = "DocumentViewDto", readonly = true),
        ExtraDto(name = "DocumentCreateDto", fields = ["attributes"])], makeDefault = false
)
@Api(paths = [Path(path = "/api/tenant/document", dto = "DocumentCreateDto", readDto = "DocumentViewDto", addComment = true, manageTags = true)])
open class Document : BaseTenantModel() {
    var name: String = ""
    var url: String = ""
    var docType: String = ""

    @ManyToOne
    var person: CustomerPerson? = null

    @ManyToOne(optional = false)
    @DbDefault("0")
    var customer: Customer? = null

    @PrePersist
    fun validateBeforeSave() {
        val dt = Session.database.find(DocumentType::class.java)
            .where()
            .eq("name", docType)
            .findOne() ?: throw BadRequestResponse("docType not found for $docType")

        if (dt.requiredAttr.isNotEmpty()) {
            for (reqAttr in dt.requiredAttr) {
                val found = attributes[reqAttr.name]?.value !== null
                if (!found) {
                    throw BadRequestResponse("Required Attribute ${reqAttr.name} is not present in request")
                }
            }
        }
        if (dt.isPersonal && person == null) {
            throw BadRequestResponse("docType $docType is personal, must have a person associated with it")
        }
    }
}

data class WorkflowDocs(
    var docType: String,
    var description: String,
    var personId: Long?,
    var documentId: Long?
)

data class WorkflowStep(
    var idx: Int,
    var name: String,
    var description: String,
    var requiredDocs: List<WorkflowDocs>
)

@Entity
@Dto(
    [
        ExtraDto(name = "TenantWorkflowDto", fields = ["tenant"]),
        ExtraDto(name = "TenantWorkflowViewDto", fields = ["tenant"], readonly = true),
        ExtraDto(name = "SystemWorkflowViewDto", readonly = true)
    ]
)
@Api(
    paths = [
        Path(path = "/api/admin/workflow", name = "System Workflow", readDto = "SystemWorkflowViewDto"),
        Path(path = "/api/tenant/workflow", name = "Tenant Workflow", dto = "TenantWorkflowDto", readDto = "TenantWorkflowViewDto")]
)
class Workflow : BaseModel() {
    var name: String = ""
    var description: String = ""

    @SkipDto
    @ManyToOne
    var tenant: Tenant? = null

    @DbJsonB
    var workflowSteps: List<WorkflowStep> = arrayListOf()
}

enum class WorkflowStatus {
    PENDING, STARTED, COMPLETED, BLOCKED
}

data class WorkflowHistory(
    val stepId: Int,
    val name: String,
    val workflowStep: WorkflowStep,
    val startedOn: LocalDateTime?,
    val completedOn: LocalDateTime?,
    val blockedOn: LocalDateTime?,
    val description: String? = null,
    val status: WorkflowStatus? = null,
    val comments: List<Comment> = arrayListOf()
)

data class WorkflowDetails(
    val currentStatus: WorkflowStatus,
    val history: List<WorkflowHistory> = arrayListOf()
)


enum class TaskAction {
    SAVE, NEXT, BACK
}

@Entity
@Dto(
    extraDto = [
        ExtraDto(name = "TaskCreateDto"),
        ExtraDto(name = "TaskDetailsDto", readonly = true)
    ],
    makeDefault = false
)
@Api(
    paths = [Path(
        path = "/api/tenant/task", name = "Task",
        dto = "TaskCreateDto", readDto = "TaskDetailsDto", addComment = true, manageTags = true
    )]
)
class WorkflowInstance : BaseTenantModel() {
    @ManyToOne(optional = false)
    @EmbedDto(name = "TenantWorkflowViewDto")
    @DbDefault("0")
    var workflow: Workflow? = null
    var startDateTime: LocalDateTime? = null

    @ReadonlyDto
    var startedOn: LocalDateTime? = null

    @ReadonlyDto
    var completedOn: LocalDateTime? = null

    @ReadonlyDto
    var blockedOn: LocalDateTime? = null
    var dueDateTime: LocalDateTime? = null

    @ReadonlyDto
    var totalSteps: Int? = null

    @ReadonlyDto
    var currentStep: Int? = null

    @ReadonlyDto
    var nextStep: Int? = null

    @ManyToOne(optional = false)
    @EmbedDto(name = "CustomerViewDto")
    @DbDefault("0")
    var customer: Customer? = null

    @ManyToOne(optional = false)
    @EmbedDto(name = "UserViewDto")
    @DbDefault("0")
    var assignedTo: User? = null

    @Enumerated(EnumType.STRING)
    @ReadonlyDto
    var workflowStatus: WorkflowStatus = WorkflowStatus.PENDING

    @Enumerated(EnumType.STRING)
    @ReadonlyDto
    var lastAction: TaskAction? = null

    @DbJsonB
    @ReadonlyDto
    var workflowDetails: WorkflowDetails = WorkflowDetails(currentStatus = WorkflowStatus.PENDING)

}


data class RefreshHistory(
    var oldAt: String = "",
    var oldExpiryAt: String = "",
    var newAt: String = "",
    var newExpiryAt: String = "",
    var createdAt: String = ""
)

@Entity
open class AuthTokenCache : SimpleBaseModel() {
    @Column(columnDefinition = "text")
    var authToken: String = ""
    var issuedAt: LocalDateTime = LocalDateTime.now()
    var expiresAt: LocalDateTime = LocalDateTime.now()
    var refreshExpiresAt: LocalDateTime = LocalDateTime.now()

    @Column(columnDefinition = "text")
    var refreshToken: String = ""
    var userId: String = ""
    var expired: Boolean = false
    var loggedOut: Boolean = false

    @DbArray
    var roles: List<String> = emptyList()

    @DbJsonB
    var refreshHistory: MutableList<RefreshHistory>? = arrayListOf()
}