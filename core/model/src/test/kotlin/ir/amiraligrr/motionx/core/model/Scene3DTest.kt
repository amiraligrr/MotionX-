package ir.amiraligrr.motionx.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Scene3DTest {

    @Test
    fun `default scene has objects materials camera and keyframes`() {
        val scene = Scene3DFactory.defaultScene()
        assertTrue(scene.objects.any { it.type == Object3DType.PRIMITIVE })
        assertTrue(scene.objects.any { it.type == Object3DType.LIGHT })
        assertTrue(scene.objects.any { it.type == Object3DType.CAMERA })
        assertNotNull(scene.activeCameraId)
        assertTrue(scene.materials.isNotEmpty())
        assertTrue(scene.objects.first { it.id == "obj-hero" }.animation.isNotEmpty())
    }

    @Test
    fun `position animation interpolates and updating one channel keeps others`() {
        val scene = Scene3DFactory.newScene()
        val id = scene.objects.first { it.type == Object3DType.PRIMITIVE }.id
        var next = Scene3DEngine.upsertKeyframe(scene, id, TransformChannels.POS_X, 0, 0f)
        next = Scene3DEngine.upsertKeyframe(next, id, TransformChannels.POS_X, 1000, 10f)
        next = Scene3DEngine.upsertKeyframe(next, id, TransformChannels.POS_Y, 0, 1f)
        val obj = Scene3DEngine.objectById(next, id)!!
        assertEquals(5f, Scene3DEngine.transformAt(obj, 500).posX, 0.001f)
        assertEquals(1f, Scene3DEngine.transformAt(obj, 500).posY, 0.01f)
        // Changing X at a new time while animated adds a keyframe instead of altering Y.
        val changed = Scene3DEngine.setTransformValue(next, id, TransformChannels.POS_X, 3f, 250)
        val changedObj = Scene3DEngine.objectById(changed, id)!!
        assertEquals(3, changedObj.animation[TransformChannels.POS_X]!!.size)
        assertEquals(1, changedObj.animation[TransformChannels.POS_Y]!!.size)
        assertEquals(1f, changedObj.animation[TransformChannels.POS_Y]!!.first().value, 0.001f)
    }

    @Test
    fun `toggling keyframes adds and removes at playhead`() {
        val scene = Scene3DFactory.newScene()
        val id = scene.objects.first { it.type == Object3DType.PRIMITIVE }.id
        val withKey = Scene3DEngine.toggleKeyframe(scene, id, TransformChannels.ROT_Y, 1000)
        assertTrue(Scene3DEngine.hasKeyframe(withKey, id, TransformChannels.ROT_Y, 1000))
        val removed = Scene3DEngine.toggleKeyframe(withKey, id, TransformChannels.ROT_Y, 1000)
        assertFalse(Scene3DEngine.hasKeyframe(removed, id, TransformChannels.ROT_Y, 1000))
    }

    @Test
    fun `effect parameters animate independently and stack order changes`() {
        val scene = Scene3DFactory.newScene()
        val id = scene.objects.first { it.type == Object3DType.PRIMITIVE }.id
        var next = scene
        val (withGlow, glowId) = Scene3DEngine.addEffect(next, id, "mx3d.glow")
        next = withGlow
        val (withBlur, blurId) = Scene3DEngine.addEffect(next, id, "mx3d.gaussianBlur")
        next = withBlur
        assertNotNull(glowId)
        assertNotNull(blurId)

        next = Scene3DEngine.toggleEffectKeyframe(next, id, glowId!!, "intensity", 0)
        next = Scene3DEngine.setEffectParam(next, id, glowId, "intensity", 0.2f, 0)
        next = Scene3DEngine.setEffectParam(next, id, glowId, "intensity", 1.5f, 1000)
        next = Scene3DEngine.toggleEffectKeyframe(next, id, glowId, "radius", 0)
        next = Scene3DEngine.setEffectParam(next, id, glowId, "radius", 3f, 0)
        val fx = Scene3DEngine.objectById(next, id)!!.effects.first { it.id == glowId }
        assertEquals(2, fx.keyframes["intensity"]!!.size)
        assertEquals(1, fx.keyframes["radius"]!!.size)
        assertEquals(0.85f, fx.valueAt("intensity", 500, 0f), 0.01f)
        assertEquals(3f, fx.valueAt("radius", 999, 0f), 0.01f)

        // Reorder effect stack: order is preserved by moveEffect.
        val before = Scene3DEngine.objectById(next, id)!!.effects.map { it.id }
        assertEquals(listOf(glowId, blurId), before)
        val moved = Scene3DEngine.moveEffect(next, id, glowId, +1)
        assertEquals(listOf(blurId, glowId), Scene3DEngine.objectById(moved, id)!!.effects.map { it.id })

        // Effect keyframes move and interpolation changes.
        val interp = Scene3DEngine.setEffectKeyframeInterpolation(next, id, glowId, "intensity", 1000, Interpolation.EASE_IN_OUT)
        val interpFx = Scene3DEngine.objectById(interp, id)!!.effects.first { it.id == glowId }
        assertEquals(Interpolation.EASE_IN_OUT, interpFx.keyframes["intensity"]!!.first { it.timeMs == 1000L }.interpolation)
        val movedKey = Scene3DEngine.moveEffectKeyframe(next, id, glowId, "intensity", 1000, 2000)
        val movedFx = Scene3DEngine.objectById(movedKey, id)!!.effects.first { it.id == glowId }
        assertTrue(movedFx.keyframes["intensity"]!!.any { it.timeMs == 2000L })
        assertFalse(movedFx.keyframes["intensity"]!!.any { it.timeMs == 1000L })
    }

    @Test
    fun `effect catalog covers all required families with real parameters`() {
        val categories = Effect3DCatalog.definitions.map { it.category }.toSet()
        assertEquals(Effect3DCategory.entries.toSet(), categories)
        assertTrue(Effect3DCatalog.definitions.size >= 30)
        Effect3DCatalog.definitions.forEach { def ->
            assertTrue("${def.name} has params", def.params.isNotEmpty())
            val keys = def.params.map { it.key }
            assertEquals("${def.name} unique param keys", keys.size, keys.toSet().size)
            def.params.forEach { assertTrue(it.min <= it.default && it.default <= it.max) }
        }
        assertTrue(Material3DPresets.presets.size >= 8)
        assertTrue(Effect3DCatalog.builtInPresets.any { it.effectTypeId == "mx3d.glow" })
    }

    @Test
    fun `scene project round trips through codec with all animation and effects`() {
        val scene = Scene3DFactory.defaultScene()
        val project = TimelineEngine.newProject("3D Test", ProjectType.THREE_D).copy(
            scene3d = scene,
            canvas = CanvasSpec(1080, 1920, 30),
        )
        val encoded = ProjectCodec.encode(project)
        val decoded = ProjectCodec.decode(encoded)
        assertEquals(ProjectType.THREE_D, decoded.type)
        assertEquals(scene, decoded.scene3d)
        assertEquals(5000L, TimelineEngine.durationMs(decoded))
        val hero = decoded.scene3d!!.objects.first { it.id == "obj-hero" }
        assertTrue(hero.effects.first().keyframes["intensity"]!!.size == 3)
        assertTrue(hero.animation[TransformChannels.POS_Y]!!.size == 3)
    }

    @Test
    fun `duplicate remove group and parent operations keep valid hierarchy`() {
        val scene = Scene3DFactory.defaultScene()
        val (duplicated, copyId) = Scene3DEngine.duplicateObject(scene, "obj-hero")
        assertNotNull(copyId)
        assertNotEquals("obj-hero", copyId)
        assertEquals(scene.objects.size + 1, duplicated.objects.size)
        // Duplicated effect ids must be unique.
        val originalFx = scene.objects.first { it.id == "obj-hero" }.effects.first().id
        val copyFx = duplicated.objects.first { it.id == copyId }.effects.first().id
        assertNotEquals(originalFx, copyFx)

        val (grouped, groupId) = Scene3DEngine.groupObjects(scene, listOf("obj-hero", "obj-sphere"))
        assertNotNull(groupId)
        assertEquals(groupId, Scene3DEngine.objectById(grouped, "obj-hero")!!.parentId)
        val ungrouped = Scene3DEngine.ungroup(grouped, groupId!!)
        assertEquals(null, Scene3DEngine.objectById(ungrouped, "obj-hero")!!.parentId)
        // Cycle prevention.
        val cyclic = Scene3DEngine.setParent(grouped, "obj-hero", groupId)
        assertEquals(groupId, Scene3DEngine.objectById(cyclic, "obj-hero")!!.parentId)
        // Removing a parent re-parents children.
        val removed = Scene3DEngine.removeObject(grouped, groupId)
        assertEquals(null, Scene3DEngine.objectById(removed, "obj-hero")!!.parentId)
    }

    @Test
    fun `preview quality presets reduce real render workload`() {
        val sizes = listOf(
            PreviewQualityPreset.ULTRA_LOW,
            PreviewQualityPreset.LOW,
            PreviewQualityPreset.MEDIUM,
            PreviewQualityPreset.HIGH,
            PreviewQualityPreset.ULTRA,
        )
        val budgets = sizes.map { RenderBudgetCalculator.budget(PreviewQualityPresets.settingsFor(it), 1080, 1920) }
        for (i in 1 until budgets.size) {
            assertTrue("workload must grow from preset ${sizes[i - 1]} to ${sizes[i]}", budgets[i].workloadScore > budgets[i - 1].workloadScore)
            assertTrue(budgets[i].renderWidth >= budgets[i - 1].renderWidth)
            assertTrue(budgets[i].shadowMapSize >= budgets[i - 1].shadowMapSize)
            assertTrue(budgets[i].motionBlurSamples >= budgets[i - 1].motionBlurSamples)
            assertTrue(budgets[i].particleCount >= budgets[i - 1].particleCount)
        }
        assertTrue(budgets.first().workloadScore < budgets.last().workloadScore * 0.15)
        // Advanced overrides change real budget fields.
        val low = PreviewQualityPresets.settingsFor(PreviewQualityPreset.MEDIUM).copy(resolutionScale = 0.25f, shadowQuality = 0)
        val custom = RenderBudgetCalculator.budget(low, 1080, 1080)
        val medium = RenderBudgetCalculator.budget(PreviewQualityPresets.settingsFor(PreviewQualityPreset.MEDIUM), 1080, 1080)
        assertTrue(low.resolutionScale < 0.5f)
        assertTrue(custom.renderWidth < medium.renderWidth)
        assertEquals(0, custom.shadowMapSize)
    }

    @Test
    fun `export quality is independent from preview settings`() {
        val export = PreviewQualityPresets.exportQuality()
        val exportBudget = RenderBudgetCalculator.budget(export, 1920, 1080)
        val worstPreview = RenderBudgetCalculator.budget(PreviewQualityPresets.settingsFor(PreviewQualityPreset.ULTRA), 1920, 1080)
        val lowPreview = RenderBudgetCalculator.budget(PreviewQualityPresets.settingsFor(PreviewQualityPreset.ULTRA_LOW), 1920, 1080)
        assertEquals(1920, exportBudget.renderWidth)
        assertEquals(1080, exportBudget.renderHeight)
        assertEquals(4096, exportBudget.textureLimit)
        assertTrue(exportBudget.effectSampleLimit >= worstPreview.effectSampleLimit)
        assertTrue(exportBudget.motionBlurSamples >= 8)
        assertTrue(exportBudget.workloadScore > lowPreview.workloadScore * 10)
        // No preview field participates in export settings.
        assertEquals(PreviewQualityPreset.ULTRA, export.preset)
        assertEquals(1f, export.resolutionScale)
    }

    @Test
    fun `adaptive controller downgrades under load and stabilizes without oscillating`() {
        val controller = AdaptivePreviewController(
            initialPreset = PreviewQualityPreset.HIGH,
            targetFps = 60f,
            windowMs = 1000L,
            downgradeCooldownMs = 2000L,
            upgradeCooldownMs = 6000L,
            upgradeHoldWindows = 3,
        )
        controller.reset(0)
        var now = 0L
        var decision = controller.currentDecision()
        // Simulate 30 fps (30 frames per second) for a few seconds.
        var changes = 0
        for (window in 0 until 8) {
            for (frame in 0 until 30) {
                now += 33
                val d = controller.onFrame(now)
                if (d.changed) { changes++; decision = d }
            }
            now += 1000
        }
        assertTrue("controller should downgrade under sustained low fps", changes >= 1)
        assertTrue(
            "preset must be lower or resolution scaled down",
            PreviewQualityPresets.ranking(decision.preset) < PreviewQualityPresets.ranking(PreviewQualityPreset.HIGH) || decision.resolutionScale < 1f,
        )
        // Now simulate 60 fps for long enough to recover without oscillation.
        var recoveryChanges = 0
        for (window in 0 until 15) {
            for (frame in 0 until 60) {
                now += 16
                val d = controller.onFrame(now)
                if (d.changed) recoveryChanges++
            }
            now += 1000
        }
        assertTrue("controller should recover when fps has sustained headroom", recoveryChanges >= 1)
        // Hysteresis: a single slow window must not immediately reverse an upgrade.
        val before = controller.currentDecision()
        for (frame in 0 until 25) {
            now += 40
            controller.onFrame(now)
        }
        now += 1000
        val after = controller.currentDecision()
        assertEquals(before.preset, after.preset)
    }
}
