package ir.amiraligrr.motionx.feature.three

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.TransformChannels
import ir.amiraligrr.motionx.engine.three.io.ModelAssetCache
import ir.amiraligrr.motionx.engine.three.math.Mat4
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import ir.amiraligrr.motionx.engine.three.math.Picking
import ir.amiraligrr.motionx.engine.three.math.Vec3
import ir.amiraligrr.motionx.engine.three.render.RenderOptions
import ir.amiraligrr.motionx.engine.three.render.SceneSnapshot
import ir.amiraligrr.motionx.engine.three.render.SceneSurfaceView
import ir.amiraligrr.motionx.engine.three.scene.EvaluatedObject
import ir.amiraligrr.motionx.engine.three.scene.EvaluatedScene
import ir.amiraligrr.motionx.engine.three.scene.SceneEvaluator
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class ViewportTool(val label: String) {
    ORBIT("Orbit"),
    MOVE("Move"),
    ROTATE("Rotate"),
    SCALE("Scale"),
}

data class ViewProjection(
    val viewProj: Mat4,
    val view: Mat4,
    val camPos: Vec3,
    val forward: Vec3,
    val evaluated: EvaluatedScene,
)

private data class PickResult(val objectId: String, val distance: Float)

private fun buildViewProjection(
    evaluated: EvaluatedScene,
    useSceneCamera: Boolean,
    orbit: OrbitCamera,
    aspect: Float,
): ViewProjection {
    val cam = evaluated.activeCamera
    return if (useSceneCamera && cam != null) {
        ViewProjection(
            viewProj = cam.projectionMatrix(aspect) * cam.view,
            view = cam.view,
            camPos = cam.eye,
            forward = cam.forward,
            evaluated = evaluated,
        )
    } else {
        ViewProjection(
            viewProj = orbit.projectionMatrix(aspect) * orbit.viewMatrix(),
            view = orbit.viewMatrix(),
            camPos = orbit.eyePosition(),
            forward = (orbit.target - orbit.eyePosition()).normalized(),
            evaluated = evaluated,
        )
    }
}

private fun projectPoint(point: Vec3, vp: Mat4, width: Float, height: Float): Offset? {
    val p = SceneEvaluator.projectToScreen(point, vp, width, height) ?: return null
    if (!p.x.isFinite() || !p.y.isFinite()) return null
    return Offset(p.x, p.y)
}

private fun viewDataFor(state: ThreeEditorUiState, orbit: OrbitCamera, useSceneCamera: Boolean, size: IntSize): ViewProjection {
    val aspect = size.width.coerceAtLeast(1).toFloat() / size.height.coerceAtLeast(1).toFloat()
    val evaluated = SceneEvaluator.evaluate(state.scene, state.playheadMs)
    return buildViewProjection(evaluated, useSceneCamera, orbit, aspect)
}

private fun screenRayAt(pos: Offset, vp: ViewProjection, size: IntSize): Pair<Vec3, Vec3>? {
    val w = size.width.coerceAtLeast(1).toFloat()
    val h = size.height.coerceAtLeast(1).toFloat()
    return Picking.screenRay(pos.x / w * 2f - 1f, 1f - pos.y / h * 2f, vp.viewProj)
}

private fun pickData(obj: SceneObject3D, world: Mat4): Pair<Vec3, Float> {
    if (obj.type == Object3DType.MODEL) {
        val bounds = obj.modelId?.let { ModelAssetCache.get(it)?.bounds }
        if (bounds != null) {
            val localCenter = Vec3(
                (bounds.minX + bounds.maxX) * 0.5f,
                (bounds.minY + bounds.maxY) * 0.5f,
                (bounds.minZ + bounds.maxZ) * 0.5f,
            )
            val dx = bounds.maxX - bounds.minX; val dy = bounds.maxY - bounds.minY; val dz = bounds.maxZ - bounds.minZ
            val radius = 0.5f * sqrt(dx * dx + dy * dy + dz * dz)
            return world.transformPoint(localCenter) to (radius * SceneEvaluator.maxScale(world)).coerceAtLeast(0.15f)
        }
    }
    val radius = when (obj.type) {
        Object3DType.LIGHT, Object3DType.CAMERA, Object3DType.GROUP, Object3DType.EMPTY -> 0.42f
        else -> SceneEvaluator.localPickRadius(obj)
    }
    return world.translation() to (radius * SceneEvaluator.maxScale(world)).coerceAtLeast(0.08f)
}

private fun pickObjectAt(
    pos: Offset,
    vp: ViewProjection,
    size: IntSize,
): String? {
    val ray = screenRayAt(pos, vp, size) ?: return null
    var best: PickResult? = null
    vp.evaluated.objects.forEach { obj ->
        if (!obj.source.visible) return@forEach
        val selectable = obj.source.type in setOf(
            Object3DType.PRIMITIVE, Object3DType.MODEL, Object3DType.TEXT,
            Object3DType.LIGHT, Object3DType.CAMERA, Object3DType.GROUP,
        )
        if (!selectable) return@forEach
        val (center, radius) = pickData(obj.source, obj.world)
        val t = Picking.raySphere(ray.first, ray.second, center, radius) ?: return@forEach
        if (best == null || t < best!!.distance) best = PickResult(obj.source.id, t)
    }
    return best?.objectId
}

private fun gizmoAxes(world: Mat4, local: Boolean): List<Pair<String, Vec3>> {
    return if (local) {
        val x = world.transformDirection(Vec3(1f, 0f, 0f)).normalized()
        val y = world.transformDirection(Vec3(0f, 1f, 0f)).normalized()
        val z = world.transformDirection(Vec3(0f, 0f, 1f)).normalized()
        listOf("X" to safeDir(x, Vec3(1f, 0f, 0f)), "Y" to safeDir(y, Vec3(0f, 1f, 0f)), "Z" to safeDir(z, Vec3(0f, 0f, 1f)))
    } else {
        listOf("X" to Vec3(1f, 0f, 0f), "Y" to Vec3(0f, 1f, 0f), "Z" to Vec3(0f, 0f, 1f))
    }
}

private fun safeDir(v: Vec3, fallback: Vec3): Vec3 = if (v.length() > 0.01f) v else fallback

private fun gizmoLength(origin: Vec3, camPos: Vec3): Float =
    max(0.32f, (origin - camPos).length() * 0.14f)

private fun hitGizmoAxis(
    pos: Offset,
    vp: ViewProjection,
    selected: EvaluatedObject,
    size: IntSize,
    localAxes: Boolean,
    thresholdPx: Float,
): Vec3? {
    val w = size.width.toFloat(); val h = size.height.toFloat()
    val originWorld = selected.world.translation()
    val origin = projectPoint(originWorld, vp.viewProj, w, h) ?: return null
    val length = gizmoLength(originWorld, vp.camPos)
    var best: Pair<Vec3, Float>? = null
    gizmoAxes(selected.world, localAxes).forEach { (_, dir) ->
        val tip = projectPoint(originWorld + dir * length, vp.viewProj, w, h) ?: return@forEach
        val d = distancePointSegment(pos, origin, tip)
        if (d <= thresholdPx && (best == null || d < best!!.second)) best = dir to d
    }
    return best?.first
}

private fun distancePointSegment(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val len2 = ab.x * ab.x + ab.y * ab.y
    if (len2 < 1e-4f) return (p - a).getDistance()
    val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
    val proj = Offset(a.x + ab.x * t, a.y + ab.y * t)
    return (p - proj).getDistance()
}

private fun touchInsideObject(
    pos: Offset,
    vp: ViewProjection,
    selected: EvaluatedObject,
    size: IntSize,
    minPx: Float,
): Boolean {
    val w = size.width.toFloat(); val h = size.height.toFloat()
    val (centerWorld, radius) = pickData(selected.source, selected.world)
    val center = projectPoint(centerWorld, vp.viewProj, w, h) ?: return false
    val camRight = Vec3(vp.view.m[0], vp.view.m[4], vp.view.m[8])
    val edge = projectPoint(centerWorld + camRight * radius, vp.viewProj, w, h)
    val screenRadius = edge?.let { (it - center).getDistance() } ?: 0f
    return (pos - center).getDistance() <= max(minPx, screenRadius + minPx * 0.4f)
}

@Composable
fun ThreeViewport(
    state: ThreeEditorUiState,
    quality: PreviewQualitySettings,
    orbit: OrbitCamera,
    onOrbitChange: (OrbitCamera) -> Unit,
    useSceneCamera: Boolean,
    tool: ViewportTool,
    showOutline: Boolean,
    showGuides: Boolean,
    axisLocal: Boolean,
    snapEnabled: Boolean,
    snapSize: Float,
    onSelectObject: (String?) -> Unit,
    onMoveBy: (Vec3) -> Unit,
    onSetRotation: (Float, Float) -> Unit,
    onSetUniformScale: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var surfaceView by remember { mutableStateOf<SceneSurfaceView?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }

    val latestState by rememberUpdatedState(state)
    val latestOrbit by rememberUpdatedState(orbit)
    val latestUseSceneCamera by rememberUpdatedState(useSceneCamera)
    val latestTool by rememberUpdatedState(tool)
    val latestAxisLocal by rememberUpdatedState(axisLocal)
    val latestSnapEnabled by rememberUpdatedState(snapEnabled)
    val latestSnapSize by rememberUpdatedState(snapSize)
    val latestOnOrbitChange by rememberUpdatedState(onOrbitChange)
    val latestOnSelect by rememberUpdatedState(onSelectObject)
    val latestOnMoveBy by rememberUpdatedState(onMoveBy)
    val latestOnSetRotation by rememberUpdatedState(onSetRotation)
    val latestOnSetScale by rememberUpdatedState(onSetUniformScale)

    val densityText = LocalDensity.current
    val labelPaint = remember(densityText) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val overlayEvaluated = remember(state.scene, state.playheadMs) {
        SceneEvaluator.evaluate(state.scene, state.playheadMs)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> surfaceView?.onHostResume()
                Lifecycle.Event.ON_PAUSE -> surfaceView?.onHostPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            surfaceView?.onHostPause()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF06070D))
            .onSizeChanged { viewportSize = it },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                SceneSurfaceView(ctx).also {
                    it.setStatsListener(null)
                    surfaceView = it
                }
            },
            update = { view ->
                surfaceView = view
                view.updateSnapshot(
                    SceneSnapshot(
                        document = state.scene,
                        timeMs = state.playheadMs,
                        orbit = orbit,
                        settings = quality,
                        options = RenderOptions(
                            selectedObjectId = state.primaryObjectId,
                            showSelectionOutline = showOutline,
                            useSceneCamera = useSceneCamera,
                            motionBlurEnabled = true,
                        ),
                    ),
                )
            },
        )

        // Compose overlay: selection gizmo, light/camera markers, camera guides, viewport tools.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        val startState = latestState
                        val startSize = viewportSize
                        val startVp = viewDataFor(startState, latestOrbit, latestUseSceneCamera, startSize)
                        val selected = startState.primaryObjectId?.let { id ->
                            startVp.evaluated.objects.firstOrNull { it.source.id == id }
                        }
                        val slop = viewConfiguration.touchSlop
                        val pxThreshold = 24.dp.toPx()

                        var dragType: DragType? = null
                        var axisDir: Vec3? = null
                        var startOriginWorld = Vec3()
                        var startAxisT = 0f
                        var appliedAxisLength = 0f
                        var startPlanePoint = Vec3()
                        var startPlaneHit = Vec3()
                        var planeNormal = startVp.forward
                        var appliedPlaneDelta = Vec3()
                        var startRotX = 0f
                        var startRotY = 0f
                        var startScale = 1f
                        var lastPos = startPos
                        var totalDx = 0f
                        var totalDy = 0f
                        var moved = false
                        var multiTouch = false

                        if (selected != null && !selected.source.locked && latestTool != ViewportTool.ORBIT) {
                            val time = startState.playheadMs
                            val transform = Scene3DEngine.transformAt(selected.source, time)
                            when (latestTool) {
                                ViewportTool.MOVE -> {
                                    val hitAxis = hitGizmoAxis(startPos, startVp, selected, startSize, latestAxisLocal, pxThreshold)
                                    if (hitAxis != null) {
                                        dragType = DragType.MOVE_AXIS
                                        axisDir = hitAxis
                                        startOriginWorld = selected.world.translation()
                                        val ray = screenRayAt(startPos, startVp, startSize)
                                        if (ray != null) {
                                            startAxisT = Picking.closestTOnLine(startOriginWorld, hitAxis, ray.first, ray.second) ?: 0f
                                        }
                                    } else if (touchInsideObject(startPos, startVp, selected, startSize, 18.dp.toPx())) {
                                        dragType = DragType.MOVE_PLANE
                                        startPlanePoint = selected.world.translation()
                                        val ray = screenRayAt(startPos, startVp, startSize)
                                        if (ray != null) {
                                            Picking.rayPlane(ray.first, ray.second, startPlanePoint, planeNormal)?.let {
                                                startPlaneHit = it
                                            }
                                        }
                                    }
                                }
                                ViewportTool.ROTATE -> {
                                    if (touchInsideObject(startPos, startVp, selected, startSize, 18.dp.toPx())) {
                                        dragType = DragType.ROTATE
                                        startRotX = transform.rotX
                                        startRotY = transform.rotY
                                    }
                                }
                                ViewportTool.SCALE -> {
                                    if (touchInsideObject(startPos, startVp, selected, startSize, 18.dp.toPx())) {
                                        dragType = DragType.SCALE
                                        startScale = (abs(transform.scaleX) + abs(transform.scaleY) + abs(transform.scaleZ)) / 3f
                                    }
                                }
                                else -> Unit
                            }
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2) {
                                multiTouch = true
                                val zoom = event.calculateZoom().takeIf { it.isFinite() && it > 0.01f } ?: 1f
                                val pan = event.calculatePan()
                                val twist = event.calculateRotation()
                                var nextOrbit = latestOrbit.withZoom(1f / zoom)
                                nextOrbit = nextOrbit.withPan(pan.x, pan.y)
                                if (abs(twist) > 0.05f) nextOrbit = nextOrbit.withOrbit(-twist, 0f)
                                latestOnOrbitChange(nextOrbit)
                                continue
                            }
                            if (multiTouch) continue
                            val change = pressed.first()
                            val pos = change.position
                            val dx = pos.x - lastPos.x
                            val dy = pos.y - lastPos.y
                            if (!moved && (pos - startPos).getDistance() > slop) moved = true
                            if (moved) {
                                change.consume()
                                totalDx += dx
                                totalDy += dy
                                when (dragType) {
                                    null -> {
                                        latestOnOrbitChange(latestOrbit.withOrbit(-dx * 0.35f, dy * 0.3f))
                                    }
                                    DragType.MOVE_AXIS -> {
                                        val dir = axisDir ?: return@awaitEachGesture
                                        val ray = screenRayAt(pos, startVp, startSize) ?: return@awaitEachGesture
                                        val tNow = Picking.closestTOnLine(startOriginWorld, dir, ray.first, ray.second) ?: return@awaitEachGesture
                                        var cumulative = tNow - startAxisT
                                        if (latestSnapEnabled) {
                                            val snap = latestSnapSize.coerceAtLeast(0.01f)
                                            cumulative = (cumulative / snap).roundToInt() * snap
                                        }
                                        val delta = cumulative - appliedAxisLength
                                        if (abs(delta) > 1e-4f) {
                                            latestOnMoveBy(dir * delta)
                                            appliedAxisLength = cumulative
                                        }
                                    }
                                    DragType.MOVE_PLANE -> {
                                        val ray = screenRayAt(pos, startVp, startSize) ?: return@awaitEachGesture
                                        val hit = Picking.rayPlane(ray.first, ray.second, startPlanePoint, planeNormal) ?: return@awaitEachGesture
                                        var delta = hit - startPlaneHit
                                        if (latestSnapEnabled) {
                                            val snap = latestSnapSize.coerceAtLeast(0.01f)
                                            delta = Vec3(
                                                (delta.x / snap).roundToInt() * snap,
                                                (delta.y / snap).roundToInt() * snap,
                                                (delta.z / snap).roundToInt() * snap,
                                            )
                                        }
                                        val incremental = delta - appliedPlaneDelta
                                        if (incremental.length() > 1e-4f) {
                                            latestOnMoveBy(incremental)
                                            appliedPlaneDelta = delta
                                        }
                                    }
                                    DragType.ROTATE -> {
                                        var newRotX = startRotX + totalDy * 0.45f
                                        var newRotY = startRotY + totalDx * 0.45f
                                        if (latestSnapEnabled) {
                                            newRotX = (newRotX / 15f).roundToInt() * 15f
                                            newRotY = (newRotY / 15f).roundToInt() * 15f
                                        }
                                        latestOnSetRotation(newRotX, newRotY)
                                    }
                                    DragType.SCALE -> {
                                        var factor = startScale * exp(-totalDy * 0.004f)
                                        if (latestSnapEnabled) factor = (factor * 10f).roundToInt() / 10f
                                        latestOnSetScale(factor.coerceIn(0.05f, 25f))
                                    }
                                }
                            }
                            lastPos = pos
                        }

                        if (!moved && !multiTouch) {
                            val pick = pickObjectAt(startPos, startVp, startSize)
                            latestOnSelect(pick)
                        }
                    }
                },
        ) {
            val width = size.width
            val height = size.height
            if (width <= 0f || height <= 0f) return@Canvas
            val evaluated = overlayEvaluated
            val aspect = width / height
            val vp = buildViewProjection(evaluated, useSceneCamera, orbit, aspect)
            val px = 1.dp.toPx()

            // Camera guides.
            if (showGuides) {
                val lineColor = Color.White.copy(alpha = 0.18f)
                for (i in 1..2) {
                    val x = width * i / 3f
                    val y = height * i / 3f
                    drawLine(lineColor, Offset(x, 0f), Offset(x, height), strokeWidth = 1f)
                    drawLine(lineColor, Offset(0f, y), Offset(width, y), strokeWidth = 1f)
                }
                val inset = minOf(width, height) * 0.06f
                drawRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(width - inset * 2, height - inset * 2),
                    style = Stroke(width = 1.2f),
                )
                drawLine(Color.White.copy(alpha = 0.4f), Offset(width / 2 - 12f, height / 2), Offset(width / 2 + 12f, height / 2), 1.5f)
                drawLine(Color.White.copy(alpha = 0.4f), Offset(width / 2, height / 2 - 12f), Offset(width / 2, height / 2 + 12f), 1.5f)
            }

            // Light & camera markers so they can be selected by tapping.
            evaluated.objects.forEach { obj ->
                if (!obj.source.visible) return@forEach
                val marker = when (obj.source.type) {
                    Object3DType.LIGHT -> true
                    Object3DType.CAMERA -> true
                    Object3DType.GROUP -> true
                    else -> false
                }
                if (!marker) return@forEach
                val screen = projectPoint(obj.world.translation(), vp.viewProj, width, height) ?: return@forEach
                if (screen.x < -40f || screen.y < -40f || screen.x > width + 40f || screen.y > height + 40f) return@forEach
                val isSelected = obj.source.id in state.selectedIds
                val baseColor = when (obj.source.type) {
                    Object3DType.LIGHT -> {
                        val c = obj.light?.color ?: SceneEvaluator.parseColor("#FFFFB547")
                        Color(c.x, c.y, c.z)
                    }
                    Object3DType.CAMERA -> Color(0xFFD7B8FF)
                    else -> Color(0xFF8FA1C7)
                }
                val r = (if (isSelected) 14f else 11f) * px
                drawCircle(color = Color(0xCC05070D), radius = r, center = screen)
                drawCircle(color = baseColor, radius = r, center = screen, style = Stroke(width = (if (isSelected) 2.5f else 1.5f) * px))
                if (isSelected) drawCircle(color = Color.White, radius = r + 4f * px, center = screen, style = Stroke(1.2f * px))
                val glyph = when (obj.source.type) {
                    Object3DType.LIGHT -> if (obj.light?.type == Light3DType.DIRECTIONAL) "D" else if (obj.light?.type == Light3DType.SPOT) "S" else "L"
                    Object3DType.CAMERA -> "C"
                    else -> "G"
                }
                labelPaint.color = android.graphics.Color.WHITE
                labelPaint.textSize = 11f * px
                labelPaint.textAlign = Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(glyph, screen.x, screen.y + 4f * px, labelPaint)
                if (obj.source.type == Object3DType.CAMERA && obj.source.id == evaluated.document.activeCameraId) {
                    labelPaint.textSize = 9f * px
                    labelPaint.textAlign = Paint.Align.LEFT
                    drawContext.canvas.nativeCanvas.drawText("ACTIVE", screen.x + 16f * px, screen.y + 3f * px, labelPaint)
                }
            }

            // Selected object's transform gizmo (pivot = object origin).
            val selected = state.primaryObjectId?.let { id -> evaluated.objects.firstOrNull { it.source.id == id } }
            if (selected != null) {
                val originWorld = selected.world.translation()
                val origin2d = projectPoint(originWorld, vp.viewProj, width, height)
                if (origin2d != null) {
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 3.5f * px, center = origin2d)
                    val length = gizmoLength(originWorld, vp.camPos)
                    val colors = mapOf(
                        "X" to Color(0xFFFF6577),
                        "Y" to Color(0xFF5CE39B),
                        "Z" to Color(0xFF54A7FF),
                    )
                    gizmoAxes(selected.world, axisLocal).forEach { (name, dir) ->
                        val tip = projectPoint(originWorld + dir * length, vp.viewProj, width, height) ?: return@forEach
                        val c = colors.getValue(name)
                        drawLine(c, origin2d, tip, strokeWidth = 3f * px)
                        drawCircle(c, radius = 5f * px, center = tip)
                        val labelPos = tip + (tip - origin2d).let { d ->
                            val len = max(1f, d.getDistance())
                            Offset(d.x / len * 12f * px, d.y / len * 12f * px)
                        }
                        labelPaint.color = android.graphics.Color.WHITE
                        labelPaint.textSize = 11f * px
                        labelPaint.textAlign = Paint.Align.CENTER
                        drawContext.canvas.nativeCanvas.drawText(name, labelPos.x, labelPos.y + 4f * px, labelPaint)
                    }
                }
            }

            // View mode badge.
            labelPaint.textAlign = Paint.Align.LEFT
            labelPaint.textSize = 10f * px
            labelPaint.color = if (useSceneCamera) android.graphics.Color.rgb(110, 231, 255) else android.graphics.Color.rgb(160, 170, 190)
            drawContext.canvas.nativeCanvas.drawText(
                if (useSceneCamera) "CAMERA VIEW" else "FREE VIEW",
                12f * px, 58f * px, labelPaint,
            )
            labelPaint.color = android.graphics.Color.rgb(160, 170, 190)
            drawContext.canvas.nativeCanvas.drawText(
                "${tool.label.uppercase()}${if (snapEnabled) " · SNAP ${"%.2f".format(snapSize)}" else ""}",
                12f * px, 74f * px, labelPaint,
            )

            // Orientation triad (camera-space projection of world axes).
            val triadOrigin = Offset(34f * px, height - 34f * px)
            val triadRadius = 20f * px
            val view = vp.view
            val right = Vec3(view.m[0], view.m[4], view.m[8])
            val up = Vec3(view.m[1], view.m[5], view.m[9])
            val worldAxes = listOf("X" to Vec3(1f, 0f, 0f), "Y" to Vec3(0f, 1f, 0f), "Z" to Vec3(0f, 0f, 1f))
            worldAxes.forEach { (name, axis) ->
                val sx = axis.dot(right) * triadRadius
                val sy = -axis.dot(up) * triadRadius
                val end = Offset(triadOrigin.x + sx, triadOrigin.y + sy)
                val c = when (name) {
                    "X" -> Color(0xFFFF6577)
                    "Y" -> Color(0xFF5CE39B)
                    else -> Color(0xFF54A7FF)
                }
                drawLine(c, triadOrigin, end, strokeWidth = 2f * px)
                drawCircle(c, 2.6f * px, end)
            }
            drawCircle(Color.White.copy(alpha = 0.7f), 2.5f * px, triadOrigin)
        }

    }
}

private enum class DragType { MOVE_AXIS, MOVE_PLANE, ROTATE, SCALE }

@Composable
fun ViewportChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) Color(0xFF8B5CF6).copy(alpha = 0.85f) else Color(0xCC151A26)
    val fg = if (active) Color.White else Color(0xFFD3D9E8)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(label, color = fg, fontSize = 11.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
    }
}
