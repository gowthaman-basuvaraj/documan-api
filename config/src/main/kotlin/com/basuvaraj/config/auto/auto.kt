package com.basuvaraj.config.auto


enum class DbOp(val dbOps: String) {
    EQ("eq"), NE("ne"), GT("gt"), GTE("gte"), LT("lt"), LTE("lte"), CONTAINS("in"),
    NOT_CONTAINS("not in"), BETWEEN("between"),
    IN_ARRAY("arrayContains"), NOT_IN_ARRAY("arrayNotContains"),
}
data class DbFilter(val op: DbOp, val value: Any, val type: String? = null)