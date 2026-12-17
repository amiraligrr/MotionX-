package ir.amiraligrr.motionx.core.model

import kotlin.math.max

/**
 * Pure, immutable editing operations and animation evaluation for 3D scenes.
 * Every mutation returns a new [Scene3DDocument]; the UI feeds the result to
 * undo/redo and autosave. Preview and final export evaluate the exact same
 * functions so animated values match.
 */
object Scene3DEngine {

    // ---------------------------------------------------------------- evaluation

    fun transformAt(obj: SceneObject3D, timeMs: Long): Transform3D {
        val t = obj.transform
        return Transform3D(
            posX = channelAt(obj, TransformChannels.POS_X, timeMs, t.posX),
            posY = channelAt(obj, TransformChannels.POS_Y, timeMs, t.posY),
            posZ = channelAt(obj, TransformChannels.POS_Z, timeMs, t.posZ),
            rotX = channelAt(obj, TransformChannels.ROT_X, timeMs, t.rotX),
            rotY = channelAt(obj, TransformChannels.ROT_Y, timeMs, t.rotY),
            rotZ = channelAt(obj, TransformChannels.ROT_Z, timeMs, t.rotZ),
            scaleX = channelAt(obj, TransformChannels.SCALE_X, timeMs, t.scaleX),
            scaleY = channelAt(obj, TransformChannels.SCALE_Y, timeMs, t.scaleY),
            scaleZ = channelAt(obj, TransformChannels.SCALE_Z, timeMs, t.scaleZ),
        )
    }

    fun channelAt(obj: SceneObject3D, channel: String, timeMs: Long, fallback: Float): Float {
        val frames = obj.animation[channel]
        if (frames.isNullOrEmpty()) return fallback
        return KeyframeEngine.evaluate(frames, timeMs, fallback)
    }

    fun channelValueAt(obj: SceneObject3D, channel: String, timeMs: Long): Float {
        val t = obj.transform
        val base = when (channel) {
            TransformChannels.POS_X -> t.posX
            TransformChannels.POS_Y -> t.posY
            TransformChannels.POS_Z -> t.posZ
            TransformChannels.ROT_X -> t.rotX
            TransformChannels.ROT_Y -> t.rotY
            TransformChannels.ROT_Z -> t.rotZ
            TransformChannels.SCALE_X -> t.scaleX
            TransformChannels.SCALE_Y -> t.scaleY
            TransformChannels.SCALE_Z -> t.scaleZ
            TransformChannels.LIGHT_INTENSITY -> obj.light?.intensity ?: 1f
            TransformChannels.CAMERA_FOV -> obj.camera?.fovDeg ?: 45f
            TransformChannels.TEXT_SIZE -> obj.text?.size ?: 0.6f
            TransformChannels.OPACITY -> 1f
            else -> 0f
        }
        return channelAt(obj, channel, timeMs, base)
    }

    fun lightIntensityAt(obj: SceneObject3D, timeMs: Long): Float =
        channelAt(obj, TransformChannels.LIGHT_INTENSITY, timeMs, obj.light?.intensity ?: 0f)

    fun cameraFovAt(obj: SceneObject3D, timeMs: Long): Float =
        channelAt(obj, TransformChannels.CAMERA_FOV, timeMs, obj.camera?.fovDeg ?: 45f)

    fun materialAt(material: Material3D, timeMs: Long): Material3D = material.copy(
        metallic = materialChannel(material, MaterialChannels.METALLIC, timeMs, material.metallic),
        roughness = materialChannel(material, MaterialChannels.ROUGHNESS, timeMs, material.roughness),
        emission = materialChannel(material, MaterialChannels.EMISSION, timeMs, material.emission),
        opacity = materialChannel(material, MaterialChannels.OPACITY, timeMs, material.opacity),
    )

    fun materialChannel(material: Material3D, channel: String, timeMs: Long, fallback: Float): Float {
        val frames = material.tracks[channel]
        if (frames.isNullOrEmpty()) return fallback
        return KeyframeEngine.evaluate(frames, timeMs, fallback)
    }

    fun objectValueForChannel(channel: String, obj: SceneObject3D, fallback: Float): Float = when (channel) {
        TransformChannels.POS_X -> obj.transform.posX
        TransformChannels.POS_Y -> obj.transform.posY
        TransformChannels.POS_Z -> obj.transform.posZ
        TransformChannels.ROT_X -> obj.transform.rotX
        TransformChannels.ROT_Y -> obj.transform.rotY
        TransformChannels.ROT_Z -> obj.transform.rotZ
        TransformChannels.SCALE_X -> obj.transform.scaleX
        TransformChannels.SCALE_Y -> obj.transform.scaleY
        TransformChannels.SCALE_Z -> obj.transform.scaleZ
        TransformChannels.LIGHT_INTENSITY -> obj.light?.intensity ?: fallback
        TransformChannels.CAMERA_FOV -> obj.camera?.fovDeg ?: fallback
        TransformChannels.TEXT_SIZE -> obj.text?.size ?: fallback
        else -> fallback
    }

    fun effectAt(effect: EffectInstance, timeMs: Long): EffectInstance = effect

    fun effectParam(effect: EffectInstance, param: String, timeMs: Long): Float =
        effect.valueAt(param, timeMs, defaultValue(effect.typeId, param))

    fun effectDefaults(typeId: String): Map<String, Float> =
        Effect3DCatalog.definition(typeId)?.params?.associate { it.key to it.default } ?: emptyMap()

    private fun defaultValue(typeId: String, param: String): Float =
        Effect3DCatalog.definition(typeId)?.params?.firstOrNull { it.key == param }?.default ?: 0f

    /** Longest keyframe time across objects, materials and effect stacks. */
    fun lastKeyframeTime(scene: Scene3DDocument): Long {
        var latest = scene.durationMs
        scene.objects.forEach { obj ->
            obj.animation.values.forEach { frames -> frames.forEach { latest = max(latest, it.timeMs) } }
            obj.effects.forEach { effect ->
                effect.keyframes.values.forEach { frames -> frames.forEach { latest = max(latest, it.timeMs) } }
            }
        }
        scene.materials.forEach { mat ->
            mat.tracks.values.forEach { frames -> frames.forEach { latest = max(latest, it.timeMs) } }
        }
        return latest
    }

    // ---------------------------------------------------------------- object CRUD

    fun objectById(scene: Scene3DDocument, id: String?): SceneObject3D? =
        scene.objects.firstOrNull { it.id == id }

    fun materialById(scene: Scene3DDocument, id: String?): Material3D? =
        scene.materials.firstOrNull { it.id == id }

    fun updateObject(scene: Scene3DDocument, id: String, transform: (SceneObject3D) -> SceneObject3D): Scene3DDocument =
        scene.copy(objects = scene.objects.map { if (it.id == id) transform(it) else it })

    fun updateMaterial(scene: Scene3DDocument, id: String, transform: (Material3D) -> Material3D): Scene3DDocument =
        scene.copy(materials = scene.materials.map { if (it.id == id) transform(it) else it })

    /** Adds a new material and assigns it to the given object. */
    fun addMaterialAndAssign(scene: Scene3DDocument, objectId: String, material: Material3D): Scene3DDocument =
        updateObject(scene.copy(materials = scene.materials + material), objectId) { it.copy(materialId = material.id) }

    fun addObject(scene: Scene3DDocument, obj: SceneObject3D, material: Material3D? = null): Scene3DDocument =
        scene.copy(
            objects = scene.objects + obj,
            materials = if (material != null) scene.materials + material else scene.materials,
        )

    fun removeObject(scene: Scene3DDocument, id: String): Scene3DDocument {
        val target = objectById(scene, id) ?: return scene
        var next = scene.copy(
            objects = scene.objects.filter { it.id != id }.map { child ->
                if (child.parentId == id) child.copy(parentId = target.parentId) else child
            },
        )
        if (next.activeCameraId == id) {
            next = next.copy(activeCameraId = next.objects.firstOrNull { it.type == Object3DType.CAMERA }?.id)
        }
        return next
    }

    fun renameObject(scene: Scene3DDocument, id: String, name: String): Scene3DDocument =
        updateObject(scene, id) { it.copy(name = name.trim().take(60).ifBlank { it.name }) }

    fun setVisible(scene: Scene3DDocument, id: String, visible: Boolean): Scene3DDocument =
        updateObject(scene, id) { it.copy(visible = visible) }

    fun setLocked(scene: Scene3DDocument, id: String, locked: Boolean): Scene3DDocument =
        updateObject(scene, id) { it.copy(locked = locked) }

    fun duplicateObject(scene: Scene3DDocument, id: String): Pair<Scene3DDocument, String?> {
        val source = objectById(scene, id) ?: return scene to null
        val idMap = mutableMapOf<String, String>()
        val copies = mutableListOf<SceneObject3D>()
        val subtree = collectSubtree(scene, id)
        subtree.forEach { obj ->
            val newId = Scene3DFactory.newId(obj.id.substringBefore("-"))
            idMap[obj.id] = newId
        }
        subtree.forEach { obj ->
            copies += obj.copy(
                id = idMap.getValue(obj.id),
                name = if (obj.id == source.id) "${obj.name} copy" else obj.name,
                parentId = if (obj.id == source.id) source.parentId else obj.parentId?.let { idMap[it] ?: source.parentId },
                effects = obj.effects.map { it.copy(id = Scene3DFactory.newId("fx")) },
            )
        }
        val insertAt = scene.objects.indexOfFirst { it.id == id }.let { if (it < 0) scene.objects.size else it + 1 }
        val newList = scene.objects.toMutableList().apply { addAll(insertAt, copies) }
        return scene.copy(objects = newList) to idMap[id]
    }

    private fun collectSubtree(scene: Scene3DDocument, rootId: String): List<SceneObject3D> {
        val result = mutableListOf<SceneObject3D>()
        fun visit(id: String) {
            val obj = objectById(scene, id) ?: return
            result += obj
            scene.objects.filter { it.parentId == id }.forEach { visit(it.id) }
        }
        visit(rootId)
        return result
    }

    fun descendants(scene: Scene3DDocument, id: String): List<SceneObject3D> = collectSubtree(scene, id).drop(1)

    fun moveObject(scene: Scene3DDocument, id: String, delta: Int): Scene3DDocument {
        val index = scene.objects.indexOfFirst { it.id == id }
        if (index < 0) return scene
        val target = (index + delta).coerceIn(0, scene.objects.lastIndex)
        if (target == index) return scene
        val list = scene.objects.toMutableList()
        val item = list.removeAt(index)
        list.add(target, item)
        return scene.copy(objects = list)
    }

    fun setParent(scene: Scene3DDocument, childId: String, parentId: String?): Scene3DDocument {
        if (childId == parentId) return scene
        if (parentId != null) {
            val parent = objectById(scene, parentId) ?: return scene
            if (parent.type == Object3DType.CAMERA || parent.type == Object3DType.LIGHT) return scene
            if (parentId in collectSubtree(scene, childId).map { it.id }) return scene
        }
        return updateObject(scene, childId) { it.copy(parentId = parentId) }
    }

    fun groupObjects(scene: Scene3DDocument, ids: List<String>, name: String = "Group"): Pair<Scene3DDocument, String?> {
        val members = ids.distinct().mapNotNull { objectById(scene, it) }
        if (members.isEmpty()) return scene to null
        val group = SceneObject3D(
            id = Scene3DFactory.newId("group"),
            name = name,
            type = Object3DType.GROUP,
            parentId = members.first().parentId,
        )
        val memberIds = members.map { it.id }.toSet()
        val updated = scene.objects.map { if (it.id in memberIds) it.copy(parentId = group.id) else it } + group
        return scene.copy(objects = updated) to group.id
    }

    fun ungroup(scene: Scene3DDocument, groupId: String): Scene3DDocument {
        val group = objectById(scene, groupId) ?: return scene
        if (group.type != Object3DType.GROUP) return scene
        val childrenIds = scene.objects.filter { it.parentId == groupId }.map { it.id }
        var next = scene.copy(
            objects = scene.objects.filter { it.id != groupId }.map { obj ->
                if (obj.parentId == groupId) obj.copy(parentId = group.parentId) else obj
            },
        )
        if (next.activeCameraId == groupId) {
            next = next.copy(activeCameraId = next.objects.firstOrNull { it.id in childrenIds && it.type == Object3DType.CAMERA }?.id)
        }
        return next
    }

    /** Wrap a camera as group? Cameras/lights can't be group children; this returns a safe group of meshes. */
    fun groupableIds(scene: Scene3DDocument, ids: List<String>): List<String> =
        ids.filter { id ->
            val obj = objectById(scene, id) ?: return@filter false
            obj.type != Object3DType.CAMERA
        }

    // ---------------------------------------------------------------- transforms

    fun setTransformValue(scene: Scene3DDocument, id: String, channel: String, value: Float, timeMs: Long): Scene3DDocument {
        val obj = objectById(scene, id) ?: return scene
        val animated = !obj.animation[channel].isNullOrEmpty()
        if (animated) return upsertKeyframe(scene, id, channel, timeMs, value)
        return when (channel) {
            TransformChannels.POS_X -> updateObject(scene, id) { it.copy(transform = it.transform.copy(posX = value)) }
            TransformChannels.POS_Y -> updateObject(scene, id) { it.copy(transform = it.transform.copy(posY = value)) }
            TransformChannels.POS_Z -> updateObject(scene, id) { it.copy(transform = it.transform.copy(posZ = value)) }
            TransformChannels.ROT_X -> updateObject(scene, id) { it.copy(transform = it.transform.copy(rotX = value)) }
            TransformChannels.ROT_Y -> updateObject(scene, id) { it.copy(transform = it.transform.copy(rotY = value)) }
            TransformChannels.ROT_Z -> updateObject(scene, id) { it.copy(transform = it.transform.copy(rotZ = value)) }
            TransformChannels.SCALE_X -> updateObject(scene, id) { it.copy(transform = it.transform.copy(scaleX = value)) }
            TransformChannels.SCALE_Y -> updateObject(scene, id) { it.copy(transform = it.transform.copy(scaleY = value)) }
            TransformChannels.SCALE_Z -> updateObject(scene, id) { it.copy(transform = it.transform.copy(scaleZ = value)) }
            TransformChannels.LIGHT_INTENSITY -> updateObject(scene, id) { it.copy(light = (it.light ?: return@updateObject it).copy(intensity = value)) }
            TransformChannels.CAMERA_FOV -> updateObject(scene, id) { it.copy(camera = (it.camera ?: return@updateObject it).copy(fovDeg = value)) }
            TransformChannels.TEXT_SIZE -> updateObject(scene, id) { it.copy(text = (it.text ?: return@updateObject it).copy(size = value)) }
            else -> scene
        }
    }

    fun setScaleUniform(scene: Scene3DDocument, id: String, scale: Float, timeMs: Long): Scene3DDocument {
        var next = setTransformValue(scene, id, TransformChannels.SCALE_X, scale, timeMs)
        next = setTransformValue(next, id, TransformChannels.SCALE_Y, scale, timeMs)
        next = setTransformValue(next, id, TransformChannels.SCALE_Z, scale, timeMs)
        return next
    }

    fun resetTransform(scene: Scene3DDocument, id: String): Scene3DDocument = updateObject(scene, id) {
        it.copy(transform = Transform3D())
    }

    fun resetTransformChannel(scene: Scene3DDocument, id: String, channel: String): Scene3DDocument =
        updateObject(scene, id) { obj ->
            val t = obj.transform
            val next = when (channel) {
                TransformChannels.POS_X -> t.copy(posX = 0f)
                TransformChannels.POS_Y -> t.copy(posY = 0f)
                TransformChannels.POS_Z -> t.copy(posZ = 0f)
                TransformChannels.ROT_X -> t.copy(rotX = 0f)
                TransformChannels.ROT_Y -> t.copy(rotY = 0f)
                TransformChannels.ROT_Z -> t.copy(rotZ = 0f)
                TransformChannels.SCALE_X -> t.copy(scaleX = 1f)
                TransformChannels.SCALE_Y -> t.copy(scaleY = 1f)
                TransformChannels.SCALE_Z -> t.copy(scaleZ = 1f)
                else -> t
            }
            obj.copy(transform = next, animation = obj.animation - channel)
        }

    // ---------------------------------------------------------------- keyframes

    fun keyframesFor(scene: Scene3DDocument, id: String, channel: String): List<Keyframe> =
        objectById(scene, id)?.animation?.get(channel).orEmpty()

    fun hasKeyframe(scene: Scene3DDocument, id: String, channel: String, timeMs: Long): Boolean =
        keyframesFor(scene, id, channel).any { it.timeMs == timeMs }

    fun upsertKeyframe(
        scene: Scene3DDocument,
        id: String,
        channel: String,
        timeMs: Long,
        value: Float,
        interpolation: Interpolation = Interpolation.LINEAR,
        bezier: List<Float>? = null,
    ): Scene3DDocument = updateObject(scene, id) { obj ->
        val existing = obj.animation[channel].orEmpty()
        val previous = existing.firstOrNull { it.timeMs == timeMs }
        val frame = Keyframe(
            timeMs = timeMs,
            value = value,
            interpolation = previous?.interpolation ?: interpolation,
            bezier = previous?.bezier ?: bezier,
        )
        val updated = (existing.filter { it.timeMs != timeMs } + frame).sortedBy { it.timeMs }
        obj.copy(animation = obj.animation + (channel to updated))
    }

    fun removeKeyframe(scene: Scene3DDocument, id: String, channel: String, timeMs: Long): Scene3DDocument =
        updateObject(scene, id) { obj ->
            val updated = obj.animation[channel].orEmpty().filter { it.timeMs != timeMs }
            obj.copy(animation = if (updated.isEmpty()) obj.animation - channel else obj.animation + (channel to updated))
        }

    fun clearChannelAnimation(scene: Scene3DDocument, id: String, channel: String): Scene3DDocument =
        updateObject(scene, id) { obj -> obj.copy(animation = obj.animation - channel) }

    fun clearObjectAnimation(scene: Scene3DDocument, id: String): Scene3DDocument =
        updateObject(scene, id) { obj -> obj.copy(animation = emptyMap()) }

    fun moveKeyframe(scene: Scene3DDocument, id: String, channel: String, fromMs: Long, toMs: Long): Scene3DDocument =
        updateObject(scene, id) { obj ->
            val frames = obj.animation[channel].orEmpty()
            val moving = frames.firstOrNull { it.timeMs == fromMs } ?: return@updateObject obj
            val rest = frames.filter { it.timeMs != fromMs && it.timeMs != toMs }
            val updated = (rest + moving.copy(timeMs = toMs.coerceAtLeast(0L))).sortedBy { it.timeMs }
            obj.copy(animation = obj.animation + (channel to updated))
        }

    fun setKeyframeInterpolation(
        scene: Scene3DDocument,
        id: String,
        channel: String,
        timeMs: Long,
        interpolation: Interpolation,
        bezier: List<Float>? = null,
    ): Scene3DDocument = updateObject(scene, id) { obj ->
        val frames = obj.animation[channel].orEmpty().map { frame ->
            if (frame.timeMs == timeMs) frame.copy(interpolation = interpolation, bezier = bezier ?: frame.bezier) else frame
        }
        obj.copy(animation = obj.animation + (channel to frames))
    }

    fun toggleKeyframe(scene: Scene3DDocument, id: String, channel: String, timeMs: Long): Scene3DDocument {
        if (hasKeyframe(scene, id, channel, timeMs)) return removeKeyframe(scene, id, channel, timeMs)
        val value = channelValueAt(objectById(scene, id) ?: return scene, channel, timeMs)
        return upsertKeyframe(scene, id, channel, timeMs, value)
    }

    /** Adds an animation track for a channel at [timeMs] using its current base value. */
    fun addKeyframe(scene: Scene3DDocument, id: String, channel: String, timeMs: Long): Scene3DDocument {
        if (hasKeyframe(scene, id, channel, timeMs)) return scene
        val obj = objectById(scene, id) ?: return scene
        val value = channelValueAt(obj, channel, timeMs)
        return upsertKeyframe(scene, id, channel, timeMs, value)
    }

    // ---------------------------------------------------------------- effects

    fun addEffect(scene: Scene3DDocument, objectId: String, typeId: String, label: String = ""): Pair<Scene3DDocument, String?> {
        val def = Effect3DCatalog.definition(typeId) ?: return scene to null
        val id = Scene3DFactory.newId("fx")
        val effect = EffectInstance(
            id = id,
            typeId = typeId,
            params = def.params.associate { it.key to it.default },
            colors = mapOf("color" to (def.defaultColor)),
            label = label,
        )
        val next = updateObject(scene, objectId) { it.copy(effects = it.effects + effect) }
        return next to id
    }

    fun removeEffect(scene: Scene3DDocument, objectId: String, effectId: String): Scene3DDocument =
        updateObject(scene, objectId) { obj -> obj.copy(effects = obj.effects.filter { it.id != effectId }) }

    fun updateEffect(scene: Scene3DDocument, objectId: String, effectId: String, transform: (EffectInstance) -> EffectInstance): Scene3DDocument =
        updateObject(scene, objectId) { obj ->
            obj.copy(effects = obj.effects.map { if (it.id == effectId) transform(it) else it })
        }

    fun moveEffect(scene: Scene3DDocument, objectId: String, effectId: String, delta: Int): Scene3DDocument =
        updateObject(scene, objectId) { obj ->
            val index = obj.effects.indexOfFirst { it.id == effectId }
            if (index < 0) return@updateObject obj
            val target = (index + delta).coerceIn(0, obj.effects.lastIndex)
            if (target == index) return@updateObject obj
            val list = obj.effects.toMutableList()
            val item = list.removeAt(index)
            list.add(target, item)
            obj.copy(effects = list)
        }

    fun duplicateEffect(scene: Scene3DDocument, objectId: String, effectId: String): Scene3DDocument =
        updateObject(scene, objectId) { obj ->
            val index = obj.effects.indexOfFirst { it.id == effectId }
            if (index < 0) return@updateObject obj
            val copy = obj.effects[index].copy(id = Scene3DFactory.newId("fx"))
            val list = obj.effects.toMutableList().apply { add(index + 1, copy) }
            obj.copy(effects = list)
        }

    fun setEffectEnabled(scene: Scene3DDocument, objectId: String, effectId: String, enabled: Boolean): Scene3DDocument =
        updateEffect(scene, objectId, effectId) { it.copy(enabled = enabled) }

    fun resetEffect(scene: Scene3DDocument, objectId: String, effectId: String): Scene3DDocument =
        updateEffect(scene, objectId, effectId) { effect ->
            val def = Effect3DCatalog.definition(effect.typeId) ?: return@updateEffect effect
            effect.copy(
                params = def.params.associate { it.key to it.default },
                colors = mapOf("color" to def.defaultColor),
                keyframes = emptyMap(),
            )
        }

    fun setEffectParam(
        scene: Scene3DDocument,
        objectId: String,
        effectId: String,
        param: String,
        value: Float,
        timeMs: Long,
    ): Scene3DDocument = updateEffect(scene, objectId, effectId) { effect ->
        val keys = effect.keyframes[param]
        when {
            keys.isNullOrEmpty() -> effect.copy(params = effect.params + (param to value))
            keys.any { it.timeMs == timeMs } -> effect.copy(
                keyframes = effect.keyframes + (param to keys.map {
                    if (it.timeMs == timeMs) it.copy(value = value) else it
                }),
            )
            // Parameter is animated: changing it at a new time adds a keyframe there instead
            // of overwriting the base value or any other parameter's track.
            else -> effect.copy(
                keyframes = effect.keyframes + (param to (keys + Keyframe(timeMs, value)).sortedBy { it.timeMs }),
            )
        }
    }

    fun setEffectColor(scene: Scene3DDocument, objectId: String, effectId: String, color: String): Scene3DDocument =
        updateEffect(scene, objectId, effectId) { it.copy(colors = it.colors + ("color" to color)) }

    fun toggleEffectKeyframe(
        scene: Scene3DDocument,
        objectId: String,
        effectId: String,
        param: String,
        timeMs: Long,
    ): Scene3DDocument = updateEffect(scene, objectId, effectId) { effect ->
        val keys = effect.keyframes[param].orEmpty()
        if (keys.any { it.timeMs == timeMs }) {
            val remaining = keys.filter { it.timeMs != timeMs }
            effect.copy(keyframes = if (remaining.isEmpty()) effect.keyframes - param else effect.keyframes + (param to remaining))
        } else {
            val value = effect.valueAt(param, timeMs, defaultValue(effect.typeId, param))
            effect.copy(keyframes = effect.keyframes + (param to (keys + Keyframe(timeMs, value)).sortedBy { it.timeMs }))
        }
    }

    fun setEffectKeyframeInterpolation(
        scene: Scene3DDocument,
        objectId: String,
        effectId: String,
        param: String,
        timeMs: Long,
        interpolation: Interpolation,
        bezier: List<Float>? = null,
    ): Scene3DDocument = updateEffect(scene, objectId, effectId) { effect ->
        val keys = effect.keyframes[param].orEmpty().map { frame ->
            if (frame.timeMs == timeMs) frame.copy(interpolation = interpolation, bezier = bezier ?: frame.bezier) else frame
        }
        effect.copy(keyframes = effect.keyframes + (param to keys))
    }

    fun moveEffectKeyframe(
        scene: Scene3DDocument,
        objectId: String,
        effectId: String,
        param: String,
        fromMs: Long,
        toMs: Long,
    ): Scene3DDocument = updateEffect(scene, objectId, effectId) { effect ->
        val keys = effect.keyframes[param].orEmpty()
        val moving = keys.firstOrNull { it.timeMs == fromMs } ?: return@updateEffect effect
        val rest = keys.filter { it.timeMs != fromMs && it.timeMs != toMs }
        val updated = (rest + moving.copy(timeMs = toMs.coerceAtLeast(0L))).sortedBy { it.timeMs }
        effect.copy(keyframes = effect.keyframes + (param to updated))
    }

    fun removeEffectKeyframe(scene: Scene3DDocument, objectId: String, effectId: String, param: String, timeMs: Long): Scene3DDocument =
        updateEffect(scene, objectId, effectId) { effect ->
            val remaining = effect.keyframes[param].orEmpty().filter { it.timeMs != timeMs }
            effect.copy(keyframes = if (remaining.isEmpty()) effect.keyframes - param else effect.keyframes + (param to remaining))
        }

    // ---------------------------------------------------------------- materials

    fun setMaterialValue(scene: Scene3DDocument, materialId: String, field: String, value: Float, timeMs: Long): Scene3DDocument =
        updateMaterial(scene, materialId) { mat ->
            val channel = field.takeIf { it in MaterialChannels.all }
            if (channel != null && !mat.tracks[channel].isNullOrEmpty()) {
                val keys = mat.tracks[channel].orEmpty()
                val updated = if (keys.any { it.timeMs == timeMs }) {
                    keys.map { if (it.timeMs == timeMs) it.copy(value = value) else it }
                } else {
                    (keys + Keyframe(timeMs, value)).sortedBy { it.timeMs }
                }
                return@updateMaterial mat.copy(tracks = mat.tracks + (channel to updated))
            }
            when (field) {
                "metallic" -> mat.copy(metallic = value)
                "roughness" -> mat.copy(roughness = value)
                "emission" -> mat.copy(emission = value)
                "opacity" -> mat.copy(opacity = value)
                else -> mat
            }
        }

    fun toggleMaterialKeyframe(scene: Scene3DDocument, materialId: String, field: String, timeMs: Long): Scene3DDocument =
        updateMaterial(scene, materialId) { mat ->
            val keys = mat.tracks[field].orEmpty()
            if (keys.any { it.timeMs == timeMs }) {
                val remaining = keys.filter { it.timeMs != timeMs }
                mat.copy(tracks = if (remaining.isEmpty()) mat.tracks - field else mat.tracks + (field to remaining))
            } else {
                val value = materialChannel(mat, field, timeMs, when (field) {
                    "metallic" -> mat.metallic
                    "roughness" -> mat.roughness
                    "emission" -> mat.emission
                    "opacity" -> mat.opacity
                    else -> 0f
                })
                mat.copy(tracks = mat.tracks + (field to (keys + Keyframe(timeMs, value)).sortedBy { it.timeMs }))
            }
        }

    fun updateMaterialProps(scene: Scene3DDocument, materialId: String, transform: (Material3D) -> Material3D): Scene3DDocument =
        updateMaterial(scene, materialId, transform)

    // ---------------------------------------------------------------- scene-level

    fun setDuration(scene: Scene3DDocument, durationMs: Long): Scene3DDocument =
        scene.copy(durationMs = durationMs.coerceIn(500L, 600_000L))

    fun setFps(scene: Scene3DDocument, fps: Int): Scene3DDocument =
        scene.copy(fps = fps.coerceIn(1, 120))

    fun setActiveCamera(scene: Scene3DDocument, cameraId: String): Scene3DDocument {
        if (objectById(scene, cameraId)?.type != Object3DType.CAMERA) return scene
        return scene.copy(activeCameraId = cameraId)
    }

    fun addCamera(scene: Scene3DDocument, camera: SceneObject3D): Scene3DDocument =
        scene.copy(objects = scene.objects + camera, activeCameraId = scene.activeCameraId ?: camera.id)

    fun addModel(
        scene: Scene3DDocument,
        model: ModelAsset3D,
        objectName: String? = null,
    ): Pair<Scene3DDocument, String> {
        val obj = SceneObject3D(
            id = Scene3DFactory.newId("model"),
            name = objectName ?: model.name,
            type = Object3DType.MODEL,
            transform = Transform3D(posY = 0.5f, scaleX = 1f, scaleY = 1f, scaleZ = 1f),
            modelId = model.id,
        )
        val next = scene.copy(objects = scene.objects + obj, models = scene.models + model)
        return next to obj.id
    }

    fun setEnvironment(scene: Scene3DDocument, transform: (SceneEnvironment3D) -> SceneEnvironment3D): Scene3DDocument =
        scene.copy(environment = transform(scene.environment))

    fun setMotionBlur(scene: Scene3DDocument, transform: (MotionBlurSettings3D) -> MotionBlurSettings3D): Scene3DDocument =
        scene.copy(motionBlur = transform(scene.motionBlur))

    fun setBackground(scene: Scene3DDocument, transform: (SceneBackground3D) -> SceneBackground3D): Scene3DDocument =
        scene.copy(background = transform(scene.background))

    /** Flat list of an object's animatable channels with current animated values, for timeline rows. */
    fun animatableChannels(obj: SceneObject3D): List<String> = when (obj.type) {
        Object3DType.LIGHT -> TransformChannels.transformChannels + TransformChannels.LIGHT_INTENSITY
        Object3DType.CAMERA -> TransformChannels.transformChannels + TransformChannels.CAMERA_FOV
        Object3DType.TEXT -> TransformChannels.transformChannels
        Object3DType.GROUP, Object3DType.EMPTY -> TransformChannels.transformChannels
        else -> TransformChannels.transformChannels + TransformChannels.OPACITY
    }
}
