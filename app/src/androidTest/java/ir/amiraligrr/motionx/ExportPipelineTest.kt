package ir.amiraligrr.motionx

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ir.amiraligrr.motionx.core.model.AssetKind
import ir.amiraligrr.motionx.core.model.CanvasSpec
import ir.amiraligrr.motionx.core.model.MediaAsset
import ir.amiraligrr.motionx.core.model.ProjectType
import ir.amiraligrr.motionx.core.model.TextSpec
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.model.VideoCodec
import ir.amiraligrr.motionx.core.model.VideoExportOptions
import ir.amiraligrr.motionx.core.model.ExportResolution
import ir.amiraligrr.motionx.engine.effects.EffectCatalog
import ir.amiraligrr.motionx.engine.video.VideoExporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class ExportPipelineTest {

    @Test
    fun exportsCompositionWithTextGlowAndWatermark(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testAssets = InstrumentationRegistry.getInstrumentation().context.assets
        val video = File(context.cacheDir, "pipeline_test.mp4")
        testAssets.open("test.mp4").use { input ->
            FileOutputStream(video).use { output -> input.copyTo(output) }
        }
        val asset = MediaAsset(
            id = "asset-1",
            uri = Uri.fromFile(video).toString(),
            displayName = "test.mp4",
            kind = AssetKind.VIDEO,
            durationMs = 6000,
            width = 1280,
            height = 720,
        )
        var project = TimelineEngine.newProject("Export pipeline", ProjectType.VIDEO, CanvasSpec(1280, 720, 30))
        project = TimelineEngine.appendVideoClip(project, asset)
        val clip = TimelineEngine.videoClips(project).first()
        val glow = EffectCatalog.create("motionx.glow.soft", endMs = clip.durationMs)!!
        project = TimelineEngine.updateClip(project, clip.copy(effects = listOf(glow)))
        project = TimelineEngine.addTextClip(project, TextSpec("MotionX"), startMs = 500, durationMs = 2500)

        val output = File(context.cacheDir, "pipeline_export.mp4")
        if (output.exists()) output.delete()
        val summary = VideoExporter(context).export(
            project = project,
            options = VideoExportOptions(
                resolution = ExportResolution.P480,
                fps = 30,
                bitrate = 0,
                codec = VideoCodec.H264,
                includeWatermark = true,
            ),
            includeWatermark = true,
            outputFile = output,
        ) { }

        assertTrue("Output must exist", output.exists())
        assertTrue("Output must not be empty", output.length() > 0)
        assertTrue("Duration should match the source", summary.durationMs in 4500L..7500L)
        assertEquals(852, summary.width)
        assertEquals(480, summary.height)

        // Persist a frame so the rendered result can be inspected manually as well.
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(output.absolutePath)
        val frame = retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        retriever.release()
        assertTrue("A frame must be decodable", frame != null)
        frame?.let { bitmap ->
            val dir = context.getExternalFilesDir("test-artifacts") ?: context.cacheDir
            dir.mkdirs()
            FileOutputStream(File(dir, "export_frame.png")).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
        }
    }
}
