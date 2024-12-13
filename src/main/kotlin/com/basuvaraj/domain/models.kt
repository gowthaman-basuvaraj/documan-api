package com.basuvaraj.domain

import io.ebean.Model
import io.ebean.annotation.*
import io.ebean.annotation.Index
import jakarta.persistence.*
import java.time.LocalDateTime

data class Comment(var text: String, val at: LocalDateTime, var by: String, var url: String? = null)
data class Attribute(val name: String, val description: String, val value: Any)

@MappedSuperclass
open class BaseModel : Model() {

    @Id
    @GeneratedValue
    var id: Long = 0L

    @WhenCreated
    var createdAt: LocalDateTime? = null

    @WhenModified
    var modifiedAt: LocalDateTime? = null

    @WhoCreated
    var createdBy: String? = null

    @WhoModified
    var modifiedBy: String? = null

    @Version
    var version: Long = 1L

    @SoftDelete
    var deleted: Boolean = false

    @DbArray
    var tags: List<String> = arrayListOf()

    @DbJsonB
    var comments: List<Comment> = arrayListOf()

    @DbJsonB
    var attributes: MutableMap<String, Attribute> = hashMapOf()
}


@Entity
@Index(name = "uniq_customer_type", columnNames = ["name"], unique = true)
open class CustomerType : BaseModel() {
    var name: String = ""
    var description: String = ""
}


@Entity
@Index(name = "uniq_doc_type", columnNames = ["name"], unique = true)
open class DocumentType : BaseModel() {
    var name: String = ""
    var description: String = ""
    var isPersonal: Boolean = false

    @DbArray
    var requiredAttributes: List<String> = arrayListOf()

}

@Entity
class Tenant : BaseModel() {

    var name: String = ""
    var domain: String = ""
    var gstins: List<String> = emptyList()
    var emails: List<String> = emptyList()
    var phones: List<String> = emptyList()

    var tenantType: String? = null

    @Column(columnDefinition = "text")
    var address: String = ""

}

@MappedSuperclass
open class BaseTenantModel : BaseModel() {
    @TenantId
    var tenantId: Long? = null
}


@Entity
class Customer : BaseTenantModel() {
    var name: String = ""
    var gstins: List<String> = emptyList()
    var emails: List<String> = emptyList()
    var phones: List<String> = emptyList()

    @Column(columnDefinition = "text")
    var address: String = ""

    var customerType: String? = null

}


@Entity
class CustomerPerson : BaseTenantModel() {
    @ManyToOne
    var customer: Customer? = null
    var name: String = ""
    var phones: List<String> = arrayListOf()
    var emails: List<String> = arrayListOf()

    @Column(columnDefinition = "text")
    var address: String = ""
}

@Entity
open class Document : BaseTenantModel() {
    var name: String = ""
    var url: String = ""
    var docType: String = ""

    @ManyToOne
    var person: CustomerPerson? = null

    @ManyToOne
    var customer: Customer? = null
}

data class WorkflowDocs(
    var docType: String,
    var description: String,
    var personId: Long?,
    var documentId: Long?
)

data class WorkflowStep(
    var idx: Index,
    var name: String,
    var description: String,
    var requiredDocs: List<WorkflowDocs>
)

@Entity
class Workflow : BaseModel() {
    var name: String = ""
    var description: String = ""

    @ManyToOne
    var tenant: Tenant? = null

    @DbJsonB
    var workflowSteps: MutableList<WorkflowStep> = arrayListOf()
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
    val comments: List<Comment> = arrayListOf()
)

data class WorkflowDetails(
    val currentStatus: WorkflowStatus,
    val history: List<WorkflowHistory> = arrayListOf()
)

@Entity
class WorkflowInstance : BaseTenantModel() {
    @ManyToOne
    var workflow: Workflow? = null
    var startDateTime: LocalDateTime? = null
    var dueDateTime: LocalDateTime? = null

    @Enumerated(EnumType.STRING)
    var workflowStatus: WorkflowStatus = WorkflowStatus.PENDING

    @DbJsonB
    var workflowDetails: WorkflowDetails = WorkflowDetails(currentStatus = WorkflowStatus.PENDING)

}