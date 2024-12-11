package com.basuvaraj.domain

import io.ebean.annotation.Platform
import io.ebean.dbmigration.DbMigration

object Migration {
    @JvmStatic
    fun main(args: Array<String>) {
        val  m = DbMigration.create()
        m.addPlatform(Platform.POSTGRES)
        m.generateMigration()
    }
}