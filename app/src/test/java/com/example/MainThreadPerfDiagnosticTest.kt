package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.IndiaFormatting
import com.example.debug.DebugTestFixtures
import com.example.ui.state.GuestRedaction
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxxhdpi")
class MainThreadPerfDiagnosticTest {

    @Test
    fun `measure formatting redaction and synchronous drawable decode cost`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawables = listOf(
            R.drawable.img_hero_residential_1797619434534,
            R.drawable.img_residential_flat_1797619434805,
            R.drawable.img_independent_house_1797619433627,
            R.drawable.img_pg_hostel_1797619433758,
            R.drawable.img_flatmate_coliving_1797619456769
        )

        val t0 = System.nanoTime()
        var decodedBytes = 0L
        drawables.forEach { resId ->
            val bmp = BitmapFactory.decodeResource(context.resources, resId)
            decodedBytes += bmp.byteCount.toLong()
            bmp.recycle()
        }
        val syncDecodeMs = (System.nanoTime() - t0) / 1_000_000.0

        val now = System.currentTimeMillis()
        // Warm up once
        IndiaFormatting.formatIstDate(now)
        IndiaFormatting.formatInr(38000L)
        IndiaFormatting.formatArea(1160, false)

        val f0 = System.nanoTime()
        repeat(500) {
            IndiaFormatting.formatIstDate(now - it * 86_400_000L)
            IndiaFormatting.formatInr(20000L + it * 100L)
            IndiaFormatting.formatArea(600 + it, false)
        }
        val formattingMs = (System.nanoTime() - f0) / 1_000_000.0

        val p0 = System.nanoTime()
        val fixtures = DebugTestFixtures.allPropertyFixtures()
        val flatmates = DebugTestFixtures.allFlatmateFixtures()
        val sanitizedProps = fixtures.map { GuestRedaction.sanitizeProperty(it) }.sortedByDescending { it.updatedAt }
        val sanitizedMates = flatmates.map { GuestRedaction.sanitizeFlatmate(it) }.sortedByDescending { it.updatedAt }
        val fixturesMs = (System.nanoTime() - p0) / 1_000_000.0

        println(
            "PERF_BENCH: syncDecode5Jpegs=${"%.2f".format(syncDecodeMs)}ms " +
                "decodedMiB=${"%.2f".format(decodedBytes / (1024.0 * 1024.0))} " +
                "formatting500x=${"%.2f".format(formattingMs)}ms " +
                "fixturesAndRedact40=${"%.2f".format(fixturesMs)}ms " +
                "props=${sanitizedProps.size} mates=${sanitizedMates.size}"
        )
        assertTrue(sanitizedProps.size == 30)
        assertTrue(sanitizedMates.size == 10)
    }
}
