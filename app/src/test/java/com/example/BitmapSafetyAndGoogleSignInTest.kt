package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.config.AppDataEnvironment
import com.example.config.BuildEnvironmentBridge
import com.example.data.local.SeedData
import com.example.data.local.VyaparDatabase
import com.example.ui.screens.GoogleSignInFailureKind
import com.example.ui.screens.classifyGoogleSignInFailure
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxxhdpi")
class BitmapSafetyAndGoogleSignInTest {

    @Test
    fun `nodpi hero and property drawables never upscale at xxxhdpi density`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val heroOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.img_hero_residential_1797619434534, heroOptions)
        assertTrue("Hero width ${heroOptions.outWidth} must stay <= 1376 (nodpi)", heroOptions.outWidth in 1..1376)
        assertTrue("Hero height ${heroOptions.outHeight} must stay <= 768 (nodpi)", heroOptions.outHeight in 1..768)

        val flatOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.img_residential_flat_1797619434805, flatOptions)
        assertTrue("Flat card width ${flatOptions.outWidth} must stay <= 1200 (nodpi)", flatOptions.outWidth in 1..1200)
        assertTrue("Flat card height ${flatOptions.outHeight} must stay <= 896 (nodpi)", flatOptions.outHeight in 1..896)

        val logoOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.vyaparspace_icon_fg, logoOptions)
        assertTrue("Logo width ${logoOptions.outWidth} must stay <= 1024 (nodpi)", logoOptions.outWidth in 1..1024)
        assertTrue("Logo height ${logoOptions.outHeight} must stay <= 1024 (nodpi)", logoOptions.outHeight in 1..1024)
    }

    @Test
    fun `classifyGoogleSignInFailure maps NoCredentialException to actionable Add Google Account state`() {
        val en = classifyGoogleSignInFailure(NoCredentialException("No credentials available"), "en")
        assertEquals(GoogleSignInFailureKind.NO_GOOGLE_ACCOUNT, en.kind)
        assertTrue(en.showAddAccountAction)
        assertTrue(en.message.contains("Add a Google account", ignoreCase = true))
        assertTrue(en.message.contains("Guest", ignoreCase = true))

        val hi = classifyGoogleSignInFailure(NoCredentialException("No credentials available"), "hi")
        assertEquals(GoogleSignInFailureKind.NO_GOOGLE_ACCOUNT, hi.kind)
        assertTrue(hi.showAddAccountAction)
        assertTrue(hi.message.contains("Google"))
    }

    @Test
    fun `classifyGoogleSignInFailure handles cancellation, Play Services unavailable, and generic exceptions`() {
        val cancel = classifyGoogleSignInFailure(GetCredentialCancellationException("User cancelled"), "en")
        assertEquals(GoogleSignInFailureKind.CANCELLED, cancel.kind)
        assertFalse(cancel.showAddAccountAction)
        assertTrue(cancel.message.contains("Guest", ignoreCase = true))

        val providerMissing = classifyGoogleSignInFailure(
            GetCredentialProviderConfigurationException("Provider missing"),
            "en"
        )
        assertEquals(GoogleSignInFailureKind.PLAY_SERVICES_UNAVAILABLE, providerMissing.kind)
        assertFalse(providerMissing.showAddAccountAction)

        val unsupported = classifyGoogleSignInFailure(
            GetCredentialUnsupportedException("Unsupported"),
            "en"
        )
        assertEquals(GoogleSignInFailureKind.PLAY_SERVICES_UNAVAILABLE, unsupported.kind)

        val customCredErr = classifyGoogleSignInFailure(
            GetCredentialCustomException("custom_type", "Network timeout"),
            "en"
        )
        assertEquals(GoogleSignInFailureKind.AUTH_OR_NETWORK_ERROR, customCredErr.kind)
        assertEquals("Network timeout", customCredErr.message)

        val generic = classifyGoogleSignInFailure(IllegalStateException("Unexpected failure"), "en")
        assertEquals(GoogleSignInFailureKind.AUTH_OR_NETWORK_ERROR, generic.kind)
        assertFalse(generic.showAddAccountAction)
    }

    @Test
    fun `local test fixtures isolation keeps production Firestore client null`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firestore = BuildEnvironmentBridge.createFirestoreForEnvironment(
            context = context,
            environment = AppDataEnvironment.LOCAL_TEST_FIXTURES,
            liveDatabaseId = "ai-studio-android-propsetu-43dfcb64-c823-48ae-95e1-22f1ecea34ce"
        )
        assertNull(firestore)
    }

    @Test
    fun `upgrading stale pre-update v5 Room database to v6 recovers cleanly without crash`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "stale_v5_upgrade_test.db"
        context.deleteDatabase(dbName)

        val preExistingV5 = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        // Intentionally mismatched legacy table schema at version 5
                        db.execSQL("CREATE TABLE IF NOT EXISTS `properties` (`id` TEXT NOT NULL, `legacyOnlyCol` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        preExistingV5.writableDatabase.close()
        preExistingV5.close()

        val upgradedDb = Room.databaseBuilder(context, VyaparDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .addMigrations(
                VyaparDatabase.MIGRATION_1_2,
                VyaparDatabase.MIGRATION_2_3,
                VyaparDatabase.MIGRATION_3_4,
                VyaparDatabase.MIGRATION_4_5
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

        try {
            upgradedDb.dao().insertProperties(listOf(SeedData.properties.first()))
            val loaded = upgradedDb.dao().observeAllProperties().first()
            assertEquals(1, loaded.size)
        } finally {
            upgradedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
