package com.example.physics

import com.example.model.ItemShape
import com.example.model.MonkeyVariant
import java.io.File

object SandboxPersistence {
    private const val FILE_EXT = ".scene"

    private fun esc(value: String): String = value
        .replace("%", "%25")
        .replace("\n", "%0A")
        .replace("|", "%7C")
        .replace(";", "%3B")
        .replace(",", "%2C")

    private fun unesc(value: String): String = value
        .replace("%2C", ",")
        .replace("%3B", ";")
        .replace("%7C", "|")
        .replace("%0A", "\n")
        .replace("%25", "%")

    private fun fmtFloat(v: Float): String = when {
        v.isInfinite() && v > 0f -> "INF"
        v.isInfinite() && v < 0f -> "-INF"
        v.isNaN() -> "0"
        else -> v.toString()
    }

    private fun parseFloatSafe(s: String, fallback: Float = 0f): Float = when (s) {
        "INF" -> Float.POSITIVE_INFINITY
        "-INF" -> Float.NEGATIVE_INFINITY
        else -> s.toFloatOrNull() ?: fallback
    }

    fun serializeScene(worldId: String, world: PhysicsWorld): String {
        val sb = StringBuilder()
        sb.append("META|")
            .append(esc(worldId)).append('|')
            .append(fmtFloat(world.gravity)).append('|')
            .append(world.waterEnabled).append('|')
            .append(fmtFloat(world.waterSurfaceY)).append('|')
            .append(world.nextBodyId).append('|')
            .append(world.nextJointId).append('|')
            .append(world.nextGroupId).append('|')
            .append(world.nextStrandId).append('\n')

        for (b in world.bodies) {
            val organsStr = b.organs.joinToString(";") { o ->
                "${o.type.name},${fmtFloat(o.localX)},${fmtFloat(o.localY)},${fmtFloat(o.radius)},${fmtFloat(o.health)},${o.exposed},${o.removed}"
            }
            val stainsStr = b.surfaceStains.joinToString(";") { st ->
                "${fmtFloat(st.localX)},${fmtFloat(st.localY)},${fmtFloat(st.radius)},${st.color},${fmtFloat(st.alpha)}"
            }
            val stumpsStr = b.stumpMarks.joinToString(";") { sm ->
                "${fmtFloat(sm.localX)},${fmtFloat(sm.localY)}"
            }
            sb.append("BODY|")
                .append(b.id).append('|')
                .append(b.groupId).append('|')
                .append(b.characterId).append('|')
                .append(esc(b.itemId)).append('|')
                .append(esc(b.label)).append('|')
                .append(b.shape.name).append('|')
                .append(b.role.name).append('|')
                .append(fmtFloat(b.x)).append('|')
                .append(fmtFloat(b.y)).append('|')
                .append(fmtFloat(b.vx)).append('|')
                .append(fmtFloat(b.vy)).append('|')
                .append(fmtFloat(b.angle)).append('|')
                .append(fmtFloat(b.angularVel)).append('|')
                .append(fmtFloat(b.halfW)).append('|')
                .append(fmtFloat(b.halfH)).append('|')
                .append(b.isCircle).append('|')
                .append(fmtFloat(b.mass)).append('|')
                .append(fmtFloat(b.restitution)).append('|')
                .append(fmtFloat(b.friction)).append('|')
                .append(b.isFrozen).append('|')
                .append(fmtFloat(b.scale)).append('|')
                .append(b.primaryColor).append('|')
                .append(b.accentColor).append('|')
                .append(b.isLiving).append('|')
                .append(b.monkeyVariant.name).append('|')
                .append(b.isLeftSide).append('|')
                .append(b.expression.name).append('|')
                .append(fmtFloat(b.expressionTimer)).append('|')
                .append(fmtFloat(b.health)).append('|')
                .append(fmtFloat(b.superficialDamage)).append('|')
                .append(fmtFloat(b.internalDamage)).append('|')
                .append(b.isFractured).append('|')
                .append(fmtFloat(b.woundOpenness)).append('|')
                .append(fmtFloat(b.bleedRate)).append('|')
                .append(b.isDetached).append('|')
                .append(b.isActivated).append('|')
                .append(fmtFloat(b.fuseTimer)).append('|')
                .append(b.isBroken).append('|')
                .append(b.isBurning).append('|')
                .append(fmtFloat(b.burnTimer)).append('|')
                .append(fmtFloat(b.charAmount)).append('|')
                .append(fmtFloat(b.shockTimer)).append('|')
                .append(b.organType?.name ?: "NONE").append('|')
                .append(organsStr).append('|')
                .append(stainsStr).append('|')
                .append(stumpsStr).append('\n')
        }

        for (j in world.joints) {
            sb.append("JOINT|")
                .append(j.id).append('|')
                .append(j.bodyAId).append('|')
                .append(j.bodyBId).append('|')
                .append(fmtFloat(j.localAx)).append('|')
                .append(fmtFloat(j.localAy)).append('|')
                .append(fmtFloat(j.localBx)).append('|')
                .append(fmtFloat(j.localBy)).append('|')
                .append(fmtFloat(j.restLength)).append('|')
                .append(fmtFloat(j.stiffness)).append('|')
                .append(j.kind.name).append('|')
                .append(j.minAngleDiff?.let { fmtFloat(it) } ?: "NULL").append('|')
                .append(j.maxAngleDiff?.let { fmtFloat(it) } ?: "NULL").append('|')
                .append(j.isMaxOnly).append('|')
                .append(fmtFloat(j.breakStretchThreshold)).append('|')
                .append(fmtFloat(j.breakImpactThreshold)).append('\n')
        }

        for (st in world.tissueStrands) {
            sb.append("STRAND|")
                .append(st.id).append('|')
                .append(st.bodyAId).append('|')
                .append(st.bodyBId).append('|')
                .append(fmtFloat(st.localAx)).append('|')
                .append(fmtFloat(st.localAy)).append('|')
                .append(fmtFloat(st.localBx)).append('|')
                .append(fmtFloat(st.localBy)).append('|')
                .append(fmtFloat(st.restLength)).append('|')
                .append(fmtFloat(st.maxLength)).append('|')
                .append(fmtFloat(st.baseThickness)).append('|')
                .append(st.color).append('|')
                .append(fmtFloat(st.midX)).append('|')
                .append(fmtFloat(st.midY)).append('|')
                .append(fmtFloat(st.midVx)).append('|')
                .append(fmtFloat(st.midVy)).append('\n')
        }

        return sb.toString()
    }

    fun deserializeScene(raw: String, world: PhysicsWorld): String? {
        val lines = raw.lineSequence().filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return null

        var worldId: String? = null
        var gravity = 980f
        var waterEnabled = false
        var waterSurfaceY = PhysicsWorld.FLOOR_Y - 220f
        val nextIds = intArrayOf(1, 1, 1, 1)

        val loadedBodies = mutableListOf<PhysicsBody>()
        val loadedJoints = mutableListOf<PhysicsJoint>()
        val loadedStrands = mutableListOf<TissueStrand>()

        for (line in lines) {
            val parts = line.split('|')
            when (parts.firstOrNull()) {
                "META" -> {
                    if (parts.size < 9) return null
                    worldId = unesc(parts[1])
                    gravity = parseFloatSafe(parts[2], 980f)
                    waterEnabled = parts[3].toBooleanStrictOrNull() ?: false
                    waterSurfaceY = parseFloatSafe(parts[4], PhysicsWorld.FLOOR_Y - 220f)
                    nextIds[0] = parts[5].toIntOrNull() ?: 1
                    nextIds[1] = parts[6].toIntOrNull() ?: 1
                    nextIds[2] = parts[7].toIntOrNull() ?: 1
                    nextIds[3] = parts[8].toIntOrNull() ?: 1
                }
                "BODY" -> {
                    if (parts.size < 47) continue
                    val shape = runCatching { ItemShape.valueOf(parts[6]) }.getOrNull() ?: continue
                    val role = runCatching { BodyRole.valueOf(parts[7]) }.getOrNull() ?: BodyRole.PROP
                    val variant = runCatching { MonkeyVariant.valueOf(parts[25]) }.getOrDefault(MonkeyVariant.STANDARD)
                    val expr = runCatching { MonkeyExpression.valueOf(parts[27]) }.getOrDefault(MonkeyExpression.NEUTRAL)
                    val orgType = if (parts[43] == "NONE") null else runCatching { OrganType.valueOf(parts[43]) }.getOrNull()

                    val organs = mutableListOf<InternalOrgan>()
                    if (parts[44].isNotBlank()) {
                        for (tok in parts[44].split(';')) {
                            val o = tok.split(',')
                            if (o.size < 7) continue
                            val ot = runCatching { OrganType.valueOf(o[0]) }.getOrNull() ?: continue
                            organs.add(
                                InternalOrgan(
                                    type = ot,
                                    localX = parseFloatSafe(o[1]),
                                    localY = parseFloatSafe(o[2]),
                                    radius = parseFloatSafe(o[3], 5f),
                                    health = parseFloatSafe(o[4], 100f),
                                    exposed = o[5].toBooleanStrictOrNull() ?: false,
                                    removed = o[6].toBooleanStrictOrNull() ?: false
                                )
                            )
                        }
                    }

                    val stains = mutableListOf<BodyStain>()
                    if (parts[45].isNotBlank()) {
                        for (tok in parts[45].split(';')) {
                            val s = tok.split(',')
                            if (s.size < 5) continue
                            stains.add(
                                BodyStain(
                                    localX = parseFloatSafe(s[0]),
                                    localY = parseFloatSafe(s[1]),
                                    radius = parseFloatSafe(s[2], 3f),
                                    color = s[3].toLongOrNull() ?: 0xFFB81D24L,
                                    alpha = parseFloatSafe(s[4], 0.85f)
                                )
                            )
                        }
                    }

                    val stumps = mutableListOf<StumpMark>()
                    if (parts[46].isNotBlank()) {
                        for (tok in parts[46].split(';')) {
                            val m = tok.split(',')
                            if (m.size < 2) continue
                            stumps.add(StumpMark(parseFloatSafe(m[0]), parseFloatSafe(m[1])))
                        }
                    }

                    loadedBodies.add(
                        PhysicsBody(
                            id = parts[1].toIntOrNull() ?: continue,
                            groupId = parts[2].toIntOrNull() ?: 1,
                            characterId = parts[3].toIntOrNull() ?: 1,
                            itemId = unesc(parts[4]),
                            label = unesc(parts[5]),
                            shape = shape,
                            role = role,
                            x = parseFloatSafe(parts[8]),
                            y = parseFloatSafe(parts[9]),
                            vx = parseFloatSafe(parts[10]),
                            vy = parseFloatSafe(parts[11]),
                            angle = parseFloatSafe(parts[12]),
                            angularVel = parseFloatSafe(parts[13]),
                            halfW = parseFloatSafe(parts[14], 20f),
                            halfH = parseFloatSafe(parts[15], 20f),
                            isCircle = parts[16].toBooleanStrictOrNull() ?: false,
                            mass = parseFloatSafe(parts[17], 5f),
                            restitution = parseFloatSafe(parts[18], 0.15f),
                            friction = parseFloatSafe(parts[19], 0.5f),
                            isFrozen = parts[20].toBooleanStrictOrNull() ?: false,
                            scale = parseFloatSafe(parts[21], 1f),
                            primaryColor = parts[22].toLongOrNull() ?: 0xFF8E562EL,
                            accentColor = parts[23].toLongOrNull() ?: 0xFFE6C5A3L,
                            isLiving = parts[24].toBooleanStrictOrNull() ?: false,
                            monkeyVariant = variant,
                            isLeftSide = parts[26].toBooleanStrictOrNull() ?: false,
                            expression = expr,
                            expressionTimer = parseFloatSafe(parts[28]),
                            health = parseFloatSafe(parts[29], 100f),
                            superficialDamage = parseFloatSafe(parts[30]),
                            internalDamage = parseFloatSafe(parts[31]),
                            isFractured = parts[32].toBooleanStrictOrNull() ?: false,
                            woundOpenness = parseFloatSafe(parts[33]),
                            bleedRate = parseFloatSafe(parts[34]),
                            isDetached = parts[35].toBooleanStrictOrNull() ?: false,
                            isActivated = parts[36].toBooleanStrictOrNull() ?: false,
                            fuseTimer = parseFloatSafe(parts[37], -1f),
                            isBroken = parts[38].toBooleanStrictOrNull() ?: false,
                            isBurning = parts[39].toBooleanStrictOrNull() ?: false,
                            burnTimer = parseFloatSafe(parts[40]),
                            charAmount = parseFloatSafe(parts[41]),
                            shockTimer = parseFloatSafe(parts[42]),
                            organType = orgType,
                            organs = organs,
                            surfaceStains = stains,
                            stumpMarks = stumps
                        )
                    )
                }
                "JOINT" -> {
                    if (parts.size < 16) continue
                    val kind = runCatching { JointKind.valueOf(parts[10]) }.getOrNull() ?: continue
                    loadedJoints.add(
                        PhysicsJoint(
                            id = parts[1].toIntOrNull() ?: continue,
                            bodyAId = parts[2].toIntOrNull() ?: continue,
                            bodyBId = parts[3].toIntOrNull() ?: continue,
                            localAx = parseFloatSafe(parts[4]),
                            localAy = parseFloatSafe(parts[5]),
                            localBx = parseFloatSafe(parts[6]),
                            localBy = parseFloatSafe(parts[7]),
                            restLength = parseFloatSafe(parts[8]),
                            stiffness = parseFloatSafe(parts[9], 0.9f),
                            kind = kind,
                            minAngleDiff = if (parts[11] == "NULL") null else parseFloatSafe(parts[11]),
                            maxAngleDiff = if (parts[12] == "NULL") null else parseFloatSafe(parts[12]),
                            isMaxOnly = parts[13].toBooleanStrictOrNull() ?: false,
                            breakStretchThreshold = parseFloatSafe(parts[14], Float.POSITIVE_INFINITY),
                            breakImpactThreshold = parseFloatSafe(parts[15], Float.POSITIVE_INFINITY)
                        )
                    )
                }
                "STRAND" -> {
                    if (parts.size < 16) continue
                    loadedStrands.add(
                        TissueStrand(
                            id = parts[1].toIntOrNull() ?: continue,
                            bodyAId = parts[2].toIntOrNull() ?: continue,
                            bodyBId = parts[3].toIntOrNull() ?: continue,
                            localAx = parseFloatSafe(parts[4]),
                            localAy = parseFloatSafe(parts[5]),
                            localBx = parseFloatSafe(parts[6]),
                            localBy = parseFloatSafe(parts[7]),
                            restLength = parseFloatSafe(parts[8], 12f),
                            maxLength = parseFloatSafe(parts[9], 80f),
                            baseThickness = parseFloatSafe(parts[10], 3f),
                            color = parts[11].toLongOrNull() ?: 0xFFF0D4B4L,
                            midX = parseFloatSafe(parts[12]),
                            midY = parseFloatSafe(parts[13]),
                            midVx = parseFloatSafe(parts[14]),
                            midVy = parseFloatSafe(parts[15])
                        )
                    )
                }
            }
        }

        if (worldId == null) return null
        val maxBodyId = loadedBodies.maxOfOrNull { it.id } ?: 0
        val maxJointId = loadedJoints.maxOfOrNull { it.id } ?: 0
        val maxGroupId = loadedBodies.maxOfOrNull { it.groupId } ?: 0
        val maxStrandId = loadedStrands.maxOfOrNull { it.id } ?: 0
        nextIds[0] = maxOf(nextIds[0], maxBodyId + 1)
        nextIds[1] = maxOf(nextIds[1], maxJointId + 1)
        nextIds[2] = maxOf(nextIds[2], maxGroupId + 1)
        nextIds[3] = maxOf(nextIds[3], maxStrandId + 1)

        world.restoreFromPersistence(
            loadedBodies = loadedBodies,
            loadedJoints = loadedJoints,
            loadedStrands = loadedStrands,
            loadedWaterEnabled = waterEnabled,
            loadedWaterSurfaceY = waterSurfaceY,
            loadedGravity = gravity,
            nextIds = nextIds
        )
        return worldId
    }

    private fun savesDir(baseDir: File): File = File(baseDir, "saves").apply { mkdirs() }

    fun sanitizeSlotName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim()
        return (if (cleaned.isEmpty()) "SCENE_1" else cleaned).take(28).uppercase()
    }

    fun listSlots(baseDir: File): List<String> {
        val dir = savesDir(baseDir)
        return dir.listFiles { file -> file.isFile && file.name.endsWith(FILE_EXT) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { it.name.removeSuffix(FILE_EXT) }
            ?: emptyList()
    }

    fun saveToFile(baseDir: File, slotName: String, content: String): String {
        val safeName = sanitizeSlotName(slotName)
        File(savesDir(baseDir), "$safeName$FILE_EXT").writeText(content)
        return safeName
    }

    fun loadFromFile(baseDir: File, slotName: String): String? {
        val safeName = sanitizeSlotName(slotName)
        val target = File(savesDir(baseDir), "$safeName$FILE_EXT")
        return if (target.exists() && target.isFile) target.readText() else null
    }

    fun deleteSlot(baseDir: File, slotName: String): Boolean {
        val safeName = sanitizeSlotName(slotName)
        val target = File(savesDir(baseDir), "$safeName$FILE_EXT")
        return target.exists() && target.delete()
    }
}
