package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DemoDataCleanup
import com.example.data.local.SeedData
import com.example.data.local.VyaparDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DemoDataCleanupTest {

    @Test
    fun `cleanup removes every demo listing and keeps real ones`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            VyaparDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val real = SeedData.properties.first().copy(id = "prop_a1b2c3d4", title = "Real listing")
            db.dao().insertProperties(SeedData.properties + real)

            DemoDataCleanup.removeDemoRows(db.openHelper.writableDatabase)

            assertEquals(listOf("prop_a1b2c3d4"), db.dao().getAllPropertiesOnce().map { it.id })
        } finally {
            db.close()
        }
    }
}
