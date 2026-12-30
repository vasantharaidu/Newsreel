package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppWorkspaceSettings
import com.example.data.CrashAutoRectifier
import com.example.data.CrashLogEntry
import com.example.data.ExportFpsPreset
import com.example.data.ExportQualityPreset
import com.example.data.ExportRecord
import com.example.data.LocalStudioStore
import com.example.data.RenderRecoveryCheckpoint
import com.example.data.ShortProject
import com.example.data.StudioWorkspaceStore
import com.example.data.VoiceProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.example.data.AudioRecorderHelper
import com.example.data.AutoPilotScheduleConfig
import com.example.data.ProLayoutCategory
import com.example.data.ProLayoutsCatalog
import com.example.data.SarvamTtsService
import com.example.data.ScriptLanguageMix
import com.example.data.VideoEditConfig
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `user generated files persist locally without cloud storage`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStudioStore(context)
        val uid = "local_test_user"

        val createdId = store.createShort(
            uid,
            ShortProject(
                userId = uid,
                title = "Chennai Metro Update",
                sourceHeadline = "Metro phase 2 test",
                scriptBody = "Test narration"
            )
        )
        assertTrue(createdId.isNotBlank())

        store.createVoiceProfile(
            uid,
            VoiceProfile(userId = uid, displayName = "Host Mic", provider = "PERSONAL_MIC")
        )

        store.logExportRecord(
            uid,
            ExportRecord(userId = uid, shortId = createdId, fileName = "metro_9x16.mp4", durationMs = 30_000L)
        )

        val shorts = store.observeShorts(uid).first()
        val voices = store.observeVoiceProfiles(uid).first()
        val exports = store.observeExports(uid).first()

        assertEquals(1, shorts.size)
        assertEquals("Chennai Metro Update", shorts.first().title)
        assertEquals(1, voices.size)
        assertEquals(1, exports.size)
        assertTrue(File(context.filesDir, "local_studio/$uid/shorts.json").exists())
        assertTrue(store.validateAndRepairAllLocalStores().isEmpty())
    }

    @Test
    fun `crash auto rectifier diagnoses OOM and repairs render settings automatically`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ws = StudioWorkspaceStore(context)
        ws.saveSettings(
            AppWorkspaceSettings(
                defaultExportQuality = ExportQualityPreset.RES_4K,
                defaultExportFps = ExportFpsPreset.FPS_60
            )
        )
        ws.saveRenderCheckpoint(
            RenderRecoveryCheckpoint(
                shortId = "s1",
                shortTitle = "Metro Update",
                formatName = "SHORTS_9_16",
                progressPercent = 45,
                savedAtMs = System.currentTimeMillis()
            )
        )

        val staleTemp = File(context.cacheDir, "exports/tmp_corrupt.mp4").apply {
            parentFile?.mkdirs()
            createNewFile()
        }
        assertTrue(staleTemp.exists())

        val crash = CrashLogEntry(
            id = "crash_oom_1",
            userId = "u1",
            exceptionType = "java.lang.OutOfMemoryError",
            message = "MediaCodec failed allocating 4K surface",
            stackTrace = "at com.example.data.YouTubeVideoRenderer.render(YouTubeVideoRenderer.kt:88)",
            isFatal = true
        )

        val fixed = CrashAutoRectifier.diagnoseAndRectify(context, crash, CrashAutoRectifier.TRIGGER_STARTUP)
        assertTrue(fixed.autoRectified)
        assertEquals("AUTO_RECTIFIED", fixed.rectificationStatus)
        assertEquals("RENDER_CODEC_OOM", fixed.diagnosisCategory)
        assertEquals(CrashAutoRectifier.TRIGGER_STARTUP, fixed.autoTriggerSource)

        val repairedSettings = ws.loadSettings()
        assertEquals(ExportQualityPreset.RES_1080P, repairedSettings.defaultExportQuality)
        assertEquals(ExportFpsPreset.FPS_30, repairedSettings.defaultExportFps)
        assertNull(ws.loadRenderCheckpoint())
        assertTrue(!staleTemp.exists())
    }

    @Test
    fun `pro layouts catalog has 128 searchable templates and applies cleanly`() {
        assertTrue("Expected at least 120 layouts", ProLayoutsCatalog.allLayouts.size >= 120)
        assertEquals(128, ProLayoutsCatalog.allLayouts.size)

        val cinemaResults = ProLayoutsCatalog.search("review", ProLayoutCategory.CINEMA_REVIEW)
        assertTrue(cinemaResults.isNotEmpty())

        val picked = cinemaResults.first()
        val updated = ProLayoutsCatalog.applyLayout(VideoEditConfig(), picked)
        assertEquals(picked.id, updated.activeLayoutId)
        assertEquals(picked.badgeText, updated.badgeText)
        assertEquals(picked.photoFitMode.name, updated.photoFitMode)
    }

    @Test
    fun `sarvam tts routes categories cleanly and persists key locally`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sarvam = SarvamTtsService(context, AudioRecorderHelper(context))

        assertEquals("meera", sarvam.recommendAnchorForCategory("Movies").speakerId)
        assertEquals("karun", sarvam.recommendAnchorForCategory("Funny Events").speakerId)
        assertEquals("abhilash", sarvam.recommendAnchorForCategory("Politics").speakerId)

        val pre = sarvam.preprocessForSarvam("₹250 Cr project jumps 18% in Chennai!", ScriptLanguageMix.TANGLISH)
        assertTrue(pre.contains("crore rupees"))
        assertTrue(pre.contains("percent"))

        sarvam.saveUserApiKey("test_sarvam_key_123")
        assertEquals("test_sarvam_key_123", sarvam.getSavedUserApiKey())
        sarvam.saveUserApiKey("")
        assertEquals("", sarvam.getSavedUserApiKey())
    }

    @Test
    fun `autopilot schedule config persists in local workspace store`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = StudioWorkspaceStore(context)
        val cfg = AutoPilotScheduleConfig(
            enabled = true,
            frequency = "3x Weekly",
            timeLabel = "06:30 PM IST",
            categoryLabel = "Movies",
            languageName = "TAMIL"
        )
        store.saveAutoPilotConfig(cfg)
        val loaded = store.loadAutoPilotConfig()
        assertEquals(cfg, loaded)
    }
}

