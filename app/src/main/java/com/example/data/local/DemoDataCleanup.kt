package com.example.data.local

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Deletes the demo rows that older versions stored on the phone.
 * Rows are matched by their exact demo IDs, so real listings, users and leads are never touched.
 */
object DemoDataCleanup {

    val demoIdsByTable: Map<String, List<String>> = mapOf(
        "user_profiles" to SeedData.users.map { it.id },
        "agencies" to SeedData.agencies.map { it.id },
        "properties" to SeedData.properties.map { it.id },
        "flatmate_listings" to SeedData.flatmateListings.map { it.id },
        "tenant_requirements" to SeedData.requirements.map { it.id },
        "enquiries" to SeedData.enquiries.map { it.id },
        "site_visits" to SeedData.siteVisits.map { it.id },
        "broker_collaborations" to SeedData.collaborations.map { it.id },
        "notifications" to SeedData.notifications.map { it.id },
        "reports" to SeedData.reports.map { it.id },
        "audit_logs" to SeedData.auditLogs.map { it.id }
    )

    fun removeDemoRows(db: SupportSQLiteDatabase) {
        demoIdsByTable.forEach { (table, ids) ->
            if (ids.isNotEmpty()) {
                val placeholders = ids.joinToString(",") { "?" }
                db.execSQL("DELETE FROM `$table` WHERE `id` IN ($placeholders)", ids.toTypedArray<Any>())
            }
        }
    }
}
