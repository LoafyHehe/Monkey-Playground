package com.example.physics

import com.example.model.CatalogItem
import com.example.model.ItemShape
import com.example.model.MonkeyVariant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class PhysicsWorld {
    companion object {
        const val WORLD_WIDTH = 2800f
        const val WORLD_HEIGHT = 1400f
        const val FLOOR_Y = 1120f
        const val CEILING_Y = 40f
        const val LEFT_WALL_X = 40f
        const val RIGHT_WALL_X = 2760f
        const val MAX_BODIES = 190
        const val MAX_PARTICLES = 120
        const val MAX_BLOOD_PARTICLES = 260
        const val MAX_WORLD_STAINS = 320
        const val MAX_STRANDS = 140
    }

    val bodies = mutableListOf<PhysicsBody>()
    val joints = mutableListOf<PhysicsJoint>()
    val tissueStrands = mutableListOf<TissueStrand>()
    val bloodParticles = mutableListOf<BloodParticle>()
    val worldStains = mutableListOf<WorldStain>()
    val snapParticles = mutableListOf<SnapParticle>()
    val projectiles = mutableListOf<Projectile>()
    val explosionFlashes = mutableListOf<ExplosionFlash>()
    val laserBeams = mutableListOf<LaserBeamSegment>()
    val electricArcs = mutableListOf<ElectricArc>()
    val pendingSoundEvents = mutableListOf<SoundEvent>()

    private val undoStack = ArrayDeque<SandboxSnapshot>()
    private val redoStack = ArrayDeque<SandboxSnapshot>()

    var nextBodyId = 1
        private set
    var nextJointId = 1
        private set
    var nextGroupId = 1
        private set
    var nextStrandId = 1
        private set
    private var nextProjectileId = 1

    var gravity = 980f
    var bloodIntensity = BloodIntensity.NORMAL
    var waterEnabled = false
    var waterSurfaceY = FLOOR_Y - 220f
    var electrifiedWaterTimer = 0f
    var grabbedBodyId: Int? = null
        private set
    private var grabLocalX = 0f
    private var grabLocalY = 0f
    var grabTargetX = 0f
        private set
    var grabTargetY = 0f
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun saveUndoSnapshot() {
        undoStack.addLast(captureSnapshot())
        if (undoStack.size > 30) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    private fun captureSnapshot(): SandboxSnapshot {
        return SandboxSnapshot(
            bodies = bodies.map {
                it.copy(
                    organs = it.organs.map { o -> o.copy() }.toMutableList(),
                    surfaceStains = it.surfaceStains.map { s -> s.copy() }.toMutableList(),
                    stumpMarks = it.stumpMarks.toMutableList()
                )
            },
            joints = joints.map { it.copy() },
            tissueStrands = tissueStrands.map { it.copy() },
            nextBodyId = nextBodyId,
            nextJointId = nextJointId,
            nextGroupId = nextGroupId,
            nextStrandId = nextStrandId
        )
    }

    private fun restoreSnapshot(snap: SandboxSnapshot) {
        bodies.clear()
        bodies.addAll(
            snap.bodies.map {
                it.copy(
                    organs = it.organs.map { o -> o.copy() }.toMutableList(),
                    surfaceStains = it.surfaceStains.map { s -> s.copy() }.toMutableList(),
                    stumpMarks = it.stumpMarks.toMutableList()
                )
            }
        )
        joints.clear()
        joints.addAll(snap.joints.map { it.copy() })
        tissueStrands.clear()
        tissueStrands.addAll(snap.tissueStrands.map { it.copy() })
        snapParticles.clear()
        bloodParticles.clear()
        electricArcs.clear()
        electrifiedWaterTimer = 0f
        nextBodyId = snap.nextBodyId
        nextJointId = snap.nextJointId
        nextGroupId = snap.nextGroupId
        nextStrandId = snap.nextStrandId
        grabbedBodyId = null
    }

    fun undo(): Boolean {
        val snap = undoStack.removeLastOrNull() ?: return false
        redoStack.addLast(captureSnapshot())
        restoreSnapshot(snap)
        return true
    }

    fun redo(): Boolean {
        val snap = redoStack.removeLastOrNull() ?: return false
        undoStack.addLast(captureSnapshot())
        restoreSnapshot(snap)
        return true
    }

    private fun emitSound(ev: SoundEvent) {
        if (pendingSoundEvents.size >= 10) return
        if (pendingSoundEvents.count { it == ev } < 2) {
            pendingSoundEvents.add(ev)
        }
    }

    fun drainSoundEvents(): List<SoundEvent> {
        if (pendingSoundEvents.isEmpty()) return emptyList()
        val copy = pendingSoundEvents.toList()
        pendingSoundEvents.clear()
        return copy
    }

    fun spawnItem(item: CatalogItem, worldX: Float, worldY: Float): List<Int> {
        if (bodies.size >= MAX_BODIES) return emptyList()
        saveUndoSnapshot()
        emitSound(SoundEvent.SPAWN)

        val clampedX = worldX.coerceIn(LEFT_WALL_X + 90f, RIGHT_WALL_X - 90f)
        val clampedY = worldY.coerceIn(CEILING_Y + 90f, FLOOR_Y - 135f)

        return when (item.shape) {
            ItemShape.MONKEY_RAGDOLL -> spawnMonkeyRagdoll(item, clampedX, clampedY)
            ItemShape.DUMMY_RAGDOLL -> spawnDummyRagdoll(item, clampedX, clampedY)
            ItemShape.UTILITY_CART -> spawnUtilityCart(item, clampedX, clampedY)
            ItemShape.MOTOR_BUGGY -> spawnMotorBuggy(item, clampedX, clampedY)
            else -> {
                val isCircle = item.shape == ItemShape.TIRE || item.shape == ItemShape.GRENADE
                val gid = nextGroupId++
                val body = PhysicsBody(
                    id = nextBodyId++,
                    groupId = gid,
                    characterId = gid,
                    itemId = item.id,
                    label = item.name,
                    shape = item.shape,
                    role = BodyRole.PROP,
                    x = clampedX,
                    y = clampedY,
                    halfW = item.width * 0.5f,
                    halfH = item.height * 0.5f,
                    isCircle = isCircle,
                    mass = item.mass,
                    restitution = item.restitution,
                    friction = item.friction,
                    primaryColor = item.primaryColor,
                    accentColor = item.accentColor,
                    isLiving = item.isLiving,
                    isActivated = item.shape == ItemShape.LANDMINE
                )
                bodies.add(body)
                listOf(body.id)
            }
        }
    }

    private fun spawnMonkeyRagdoll(item: CatalogItem, cx: Float, cy: Float): List<Int> {
        val s = item.characterScale
        val gid = nextGroupId++
        val variant = item.monkeyVariant
        val massMult = if (variant == MonkeyVariant.ROBOT) 1.6f else if (variant == MonkeyVariant.SKELETON) 0.72f else 1f
        val baseExpr = when {
            variant == MonkeyVariant.SLEEPING -> MonkeyExpression.UNCONSCIOUS
            item.id == "monkey_happy" -> MonkeyExpression.HAPPY
            item.id == "monkey_angry" -> MonkeyExpression.ANGRY
            else -> MonkeyExpression.NEUTRAL
        }

        fun mkBody(
            role: BodyRole,
            labelSuffix: String,
            ox: Float,
            oy: Float,
            hw: Float,
            hh: Float,
            mass: Float,
            isCircle: Boolean = false,
            isLeft: Boolean = false,
            friction: Float = 0.55f,
            organs: MutableList<InternalOrgan> = mutableListOf()
        ) = PhysicsBody(
            id = nextBodyId++,
            groupId = gid,
            characterId = gid,
            itemId = item.id,
            label = "${item.name} $labelSuffix",
            shape = item.shape,
            role = role,
            x = cx + ox * s,
            y = cy + oy * s,
            halfW = hw,
            halfH = hh,
            isCircle = isCircle,
            mass = mass * s * massMult,
            restitution = if (variant == MonkeyVariant.ROBOT) 0.08f else 0.14f,
            friction = friction,
            scale = s,
            primaryColor = item.primaryColor,
            accentColor = item.accentColor,
            isLiving = true,
            monkeyVariant = variant,
            isLeftSide = isLeft,
            expression = baseExpr,
            organs = organs
        )

        val hasSoftOrgans = variant != MonkeyVariant.SKELETON && variant != MonkeyVariant.ROBOT

        val headOrgans = if (hasSoftOrgans) {
            mutableListOf(
                InternalOrgan(OrganType.BRAIN, 0f, -6f, 8.5f),
                InternalOrgan(OrganType.EYE_L, -6.5f, -3.5f, 4f),
                InternalOrgan(OrganType.EYE_R, 6.5f, -3.5f, 4f)
            )
        } else mutableListOf()

        val chestOrgans = if (hasSoftOrgans) {
            mutableListOf(
                InternalOrgan(OrganType.LUNGS, 0f, -2f, 9f),
                InternalOrgan(OrganType.HEART, 2.5f, 1f, 5.5f)
            )
        } else mutableListOf()

        val abdomenOrgans = if (hasSoftOrgans) {
            mutableListOf(
                InternalOrgan(OrganType.LIVER, -4f, -4f, 5.5f),
                InternalOrgan(OrganType.STOMACH, 4f, -3f, 5.5f),
                InternalOrgan(OrganType.KIDNEYS, 0f, 1f, 4.5f),
                InternalOrgan(OrganType.INTESTINES, 0f, 5.5f, 7.5f)
            )
        } else mutableListOf()

        val chest = mkBody(BodyRole.CHEST, "CHEST", 0f, -12f, 16f, 16f, 3.4f, organs = chestOrgans)
        val abdomen = mkBody(BodyRole.ABDOMEN, "ABDOMEN", 0f, 15f, 14f, 13f, 2.8f, organs = abdomenOrgans)
        val head = mkBody(BodyRole.HEAD, "HEAD", 0f, -49f, 19f, 19f, 3.0f, isCircle = true, organs = headOrgans)
        val jaw = mkBody(BodyRole.JAW, "JAW", 0f, -34f, 10f, 5.5f, 0.55f)
        val lEar = mkBody(BodyRole.EAR, "LEFT EAR", -21f, -50f, 7f, 7f, 0.35f, isCircle = true, isLeft = true)
        val rEar = mkBody(BodyRole.EAR, "RIGHT EAR", 21f, -50f, 7f, 7f, 0.35f, isCircle = true, isLeft = false)

        val lUpperArm = mkBody(BodyRole.UPPER_ARM, "L ARM", -22f, -14f, 6.5f, 15f, 1.2f, isLeft = true)
        val lLowerArm = mkBody(BodyRole.LOWER_ARM, "L HAND", -22f, 14f, 6f, 16f, 1.0f, isLeft = true)
        val rUpperArm = mkBody(BodyRole.UPPER_ARM, "R ARM", 22f, -14f, 6.5f, 15f, 1.2f, isLeft = false)
        val rLowerArm = mkBody(BodyRole.LOWER_ARM, "R HAND", 22f, 14f, 6f, 16f, 1.0f, isLeft = false)

        val lUpperLeg = mkBody(BodyRole.UPPER_LEG, "L LEG", -9f, 40f, 7.5f, 16f, 1.6f, isLeft = true, friction = 0.65f)
        val lLowerLeg = mkBody(BodyRole.LOWER_LEG, "L FOOT", -9f, 70f, 7f, 16f, 1.3f, isLeft = true, friction = 0.78f)
        val rUpperLeg = mkBody(BodyRole.UPPER_LEG, "R LEG", 9f, 40f, 7.5f, 16f, 1.6f, isLeft = false, friction = 0.65f)
        val rLowerLeg = mkBody(BodyRole.LOWER_LEG, "R FOOT", 9f, 70f, 7f, 16f, 1.3f, isLeft = false, friction = 0.78f)
        val tail = mkBody(BodyRole.TAIL, "TAIL", -24f, 22f, 16f, 4.5f, 0.65f)

        val spawned = listOf(
            tail, lUpperLeg, lLowerLeg, rUpperLeg, rLowerLeg,
            lUpperArm, lLowerArm, abdomen, chest, lEar, rEar, head, jaw, rUpperArm, rLowerArm
        )
        bodies.addAll(spawned)

        val tough = if (variant == MonkeyVariant.ROBOT) 1.45f else 1.0f

        fun link(
            a: PhysicsBody,
            b: PhysicsBody,
            ax: Float,
            ay: Float,
            bx: Float,
            by: Float,
            rest: Float,
            stiff: Float,
            minA: Float?,
            maxA: Float?,
            breakDist: Float
        ) {
            joints.add(
                PhysicsJoint(
                    id = nextJointId++,
                    bodyAId = a.id,
                    bodyBId = b.id,
                    localAx = ax * s,
                    localAy = ay * s,
                    localBx = bx * s,
                    localBy = by * s,
                    restLength = rest * s,
                    stiffness = stiff,
                    kind = JointKind.SKELETAL,
                    minAngleDiff = minA,
                    maxAngleDiff = maxA,
                    breakStretchThreshold = breakDist * s * tough,
                    breakImpactThreshold = 1050f * tough
                )
            )
        }

        link(chest, abdomen, 0f, 15f, 0f, -12f, 1.5f, 0.92f, -0.45f, 0.45f, 52f)
        link(chest, head, 0f, -16f, 0f, 18f, 2f, 0.9f, -0.7f, 0.7f, 44f)
        link(head, jaw, 0f, 12f, 0f, -3f, 1f, 0.88f, -0.35f, 0.35f, 26f)
        link(head, lEar, -17f, -1f, 4f, 0f, 1f, 0.9f, -0.35f, 0.35f, 24f)
        link(head, rEar, 17f, -1f, -4f, 0f, 1f, 0.9f, -0.35f, 0.35f, 24f)
        link(chest, lUpperArm, -15f, -11f, 0f, -13f, 1f, 0.88f, -2.5f, 2.5f, 44f)
        link(lUpperArm, lLowerArm, 0f, 14f, 0f, -13f, 1f, 0.88f, -2.1f, 0.4f, 36f)
        link(chest, rUpperArm, 15f, -11f, 0f, -13f, 1f, 0.88f, -2.5f, 2.5f, 44f)
        link(rUpperArm, rLowerArm, 0f, 14f, 0f, -13f, 1f, 0.88f, -0.4f, 2.1f, 36f)
        link(abdomen, lUpperLeg, -9f, 12f, 0f, -13f, 1f, 0.9f, -1.6f, 1.3f, 48f)
        link(lUpperLeg, lLowerLeg, 0f, 15f, 0f, -13f, 1f, 0.9f, -0.2f, 2.1f, 38f)
        link(abdomen, rUpperLeg, 9f, 12f, 0f, -13f, 1f, 0.9f, -1.3f, 1.6f, 48f)
        link(rUpperLeg, rLowerLeg, 0f, 15f, 0f, -13f, 1f, 0.9f, -2.1f, 0.2f, 38f)
        link(abdomen, tail, -12f, 8f, 14f, 0f, 1f, 0.82f, -1.5f, 1.5f, 32f)

        return spawned.map { it.id }
    }

    private fun spawnDummyRagdoll(item: CatalogItem, cx: Float, cy: Float): List<Int> {
        val gid = nextGroupId++
        val torso = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "${item.name} TORSO",
            shape = item.shape, role = BodyRole.CHEST,
            x = cx, y = cy, halfW = 15f, halfH = 26f,
            mass = 6f, restitution = 0.08f, friction = 0.65f,
            primaryColor = item.primaryColor, accentColor = item.accentColor, isLiving = true
        )
        val head = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "${item.name} HEAD",
            shape = item.shape, role = BodyRole.HEAD,
            x = cx, y = cy - 45f, halfW = 16f, halfH = 18f,
            mass = 3.2f, restitution = 0.1f, friction = 0.6f,
            primaryColor = item.primaryColor, accentColor = item.accentColor, isLiving = true
        )
        val lArm = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "${item.name} L ARM",
            shape = item.shape, role = BodyRole.UPPER_ARM,
            x = cx - 22f, y = cy + 2f, halfW = 6.5f, halfH = 24f,
            mass = 2f, restitution = 0.1f, friction = 0.55f,
            primaryColor = item.primaryColor, accentColor = item.accentColor, isLiving = true, isLeftSide = true
        )
        val rArm = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "${item.name} R ARM",
            shape = item.shape, role = BodyRole.UPPER_ARM,
            x = cx + 22f, y = cy + 2f, halfW = 6.5f, halfH = 24f,
            mass = 2f, restitution = 0.1f, friction = 0.55f,
            primaryColor = item.primaryColor, accentColor = item.accentColor, isLiving = true, isLeftSide = false
        )
        val lLeg = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "${item.name} L LEG",
            shape = item.shape, role = BodyRole.UPPER_LEG,
            x = cx - 9f, y = cy + 52f, halfW = 7f, halfH = 26f,
            mass = 2.6f, restitution = 0.08f, friction = 0.7f,
            primaryColor = item.primaryColor, accentColor = item.accentColor, isLiving = true, isLeftSide = true
        )
        val rLeg = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "${item.name} R LEG",
            shape = item.shape, role = BodyRole.UPPER_LEG,
            x = cx + 9f, y = cy + 52f, halfW = 7f, halfH = 26f,
            mass = 2.6f, restitution = 0.08f, friction = 0.7f,
            primaryColor = item.primaryColor, accentColor = item.accentColor, isLiving = true, isLeftSide = false
        )

        val spawned = listOf(lLeg, rLeg, lArm, torso, head, rArm)
        bodies.addAll(spawned)
        joints.add(PhysicsJoint(nextJointId++, torso.id, head.id, 0f, -26f, 0f, 18f, 1.5f, 0.9f, JointKind.SKELETAL, -0.6f, 0.6f, breakStretchThreshold = 46f, breakImpactThreshold = 740f))
        joints.add(PhysicsJoint(nextJointId++, torso.id, lArm.id, -15f, -20f, 0f, -20f, 1f, 0.88f, JointKind.SKELETAL, -2.6f, 2.6f, breakStretchThreshold = 44f, breakImpactThreshold = 720f))
        joints.add(PhysicsJoint(nextJointId++, torso.id, rArm.id, 15f, -20f, 0f, -20f, 1f, 0.88f, JointKind.SKELETAL, -2.6f, 2.6f, breakStretchThreshold = 44f, breakImpactThreshold = 720f))
        joints.add(PhysicsJoint(nextJointId++, torso.id, lLeg.id, -9f, 25f, 0f, -23f, 1f, 0.9f, JointKind.SKELETAL, -1.5f, 1.5f, breakStretchThreshold = 48f, breakImpactThreshold = 760f))
        joints.add(PhysicsJoint(nextJointId++, torso.id, rLeg.id, 9f, 25f, 0f, -23f, 1f, 0.9f, JointKind.SKELETAL, -1.5f, 1.5f, breakStretchThreshold = 48f, breakImpactThreshold = 760f))
        return spawned.map { it.id }
    }

    private fun spawnUtilityCart(item: CatalogItem, cx: Float, cy: Float): List<Int> {
        val gid = nextGroupId++
        val chassis = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = item.name,
            shape = ItemShape.UTILITY_CART, role = BodyRole.PROP,
            x = cx, y = cy, halfW = 72f, halfH = 18f,
            mass = 24f, restitution = 0.08f, friction = 0.4f,
            primaryColor = item.primaryColor, accentColor = item.accentColor
        )
        val wheelL = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "CART WHEEL",
            shape = ItemShape.TIRE, role = BodyRole.WHEEL,
            x = cx - 44f, y = cy + 20f, halfW = 19f, halfH = 19f, isCircle = true,
            mass = 5f, restitution = 0.25f, friction = 0.9f,
            primaryColor = item.accentColor, accentColor = 0xFF7B828A
        )
        val wheelR = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "CART WHEEL",
            shape = ItemShape.TIRE, role = BodyRole.WHEEL,
            x = cx + 44f, y = cy + 20f, halfW = 19f, halfH = 19f, isCircle = true,
            mass = 5f, restitution = 0.25f, friction = 0.9f,
            primaryColor = item.accentColor, accentColor = 0xFF7B828A
        )
        bodies.addAll(listOf(chassis, wheelL, wheelR))
        joints.add(PhysicsJoint(nextJointId++, chassis.id, wheelL.id, -44f, 18f, 0f, 0f, 2f, 0.96f, JointKind.SKELETAL))
        joints.add(PhysicsJoint(nextJointId++, chassis.id, wheelR.id, 44f, 18f, 0f, 0f, 2f, 0.96f, JointKind.SKELETAL))
        return listOf(chassis.id, wheelL.id, wheelR.id)
    }

    private fun spawnMotorBuggy(item: CatalogItem, cx: Float, cy: Float): List<Int> {
        val gid = nextGroupId++
        val chassis = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = item.name,
            shape = ItemShape.MOTOR_BUGGY, role = BodyRole.PROP,
            x = cx, y = cy, halfW = 82f, halfH = 22f,
            mass = 30f, restitution = 0.08f, friction = 0.35f,
            primaryColor = item.primaryColor, accentColor = item.accentColor
        )
        val wheelL = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "BUGGY WHEEL",
            shape = ItemShape.TIRE, role = BodyRole.WHEEL,
            x = cx - 50f, y = cy + 24f, halfW = 22f, halfH = 22f, isCircle = true,
            mass = 6f, restitution = 0.22f, friction = 0.95f,
            primaryColor = item.accentColor, accentColor = 0xFFE5B822
        )
        val wheelR = PhysicsBody(
            id = nextBodyId++, groupId = gid, characterId = gid, itemId = item.id, label = "BUGGY WHEEL",
            shape = ItemShape.TIRE, role = BodyRole.WHEEL,
            x = cx + 50f, y = cy + 24f, halfW = 22f, halfH = 22f, isCircle = true,
            mass = 6f, restitution = 0.22f, friction = 0.95f,
            primaryColor = item.accentColor, accentColor = 0xFFE5B822
        )
        bodies.addAll(listOf(chassis, wheelL, wheelR))
        joints.add(PhysicsJoint(nextJointId++, chassis.id, wheelL.id, -50f, 22f, 0f, 0f, 2f, 0.96f, JointKind.SKELETAL))
        joints.add(PhysicsJoint(nextJointId++, chassis.id, wheelR.id, 50f, 22f, 0f, 0f, 2f, 0.96f, JointKind.SKELETAL))
        return listOf(chassis.id, wheelL.id, wheelR.id)
    }

    fun step(dt: Float, timeScale: Float, focusWorldX: Float, focusWorldY: Float) {
        val scaledDt = (dt * timeScale).coerceAtMost(0.033f)
        if (scaledDt <= 0.0001f) return

        val bodyMap = HashMap<Int, PhysicsBody>(bodies.size * 2)
        for (b in bodies) bodyMap[b.id] = b

        updateParticles(scaledDt)
        updateBleedingAndStrands(scaledDt, bodyMap)
        updateWeaponsAndElectronics(scaledDt, bodyMap)
        updateEnvironmentSystems(scaledDt, bodyMap)
        updateProjectiles(scaledDt)

        val subSteps = 4
        val subDt = scaledDt / subSteps

        for (b in bodies) {
            if (b.role == BodyRole.HEAD) {
                b.lookTargetX = focusWorldX
                b.lookTargetY = focusWorldY
                if (b.health <= 0f) {
                    b.expression = MonkeyExpression.DEAD
                } else if (b.expressionTimer > 0f) {
                    b.expressionTimer = (b.expressionTimer - scaledDt).coerceAtLeast(0f)
                    if (b.expressionTimer == 0f) {
                        b.expression = defaultExpressionFor(b)
                    }
                }
            }
        }

        val brokenJoints = mutableListOf<PhysicsJoint>()

        for (s in 0 until subSteps) {
            for (b in bodies) {
                if (b.isFrozen) {
                    b.vx = 0f
                    b.vy = 0f
                    b.angularVel = 0f
                    continue
                }
                b.vy += gravity * subDt
                if (waterEnabled) {
                    val sub = submergedRatio(b)
                    if (sub > 0f) {
                        b.vy -= gravity * sub * buoyancyFactor(b) * subDt
                        val linDamp = (1f - 2.6f * sub * subDt).coerceIn(0.75f, 1f)
                        val vertDamp = (1f - 3.6f * sub * subDt).coerceIn(0.7f, 1f)
                        b.vx *= linDamp
                        b.vy *= vertDamp
                        b.angularVel *= linDamp
                    }
                }
                if (grabbedBodyId == b.id) {
                    val cosA = cos(b.angle)
                    val sinA = sin(b.angle)
                    val worldAnchorX = b.x + grabLocalX * cosA - grabLocalY * sinA
                    val worldAnchorY = b.y + grabLocalX * sinA + grabLocalY * cosA
                    val dx = grabTargetX - worldAnchorX
                    val dy = grabTargetY - worldAnchorY
                    b.x += dx * 0.14f
                    b.y += dy * 0.14f
                    val stiffness = 36f
                    val fx = dx * stiffness - b.vx * 0.2f
                    val fy = dy * stiffness - b.vy * 0.2f
                    b.vx = (b.vx + fx * subDt * 64f).coerceIn(-2200f, 2200f)
                    b.vy = (b.vy + fy * subDt * 64f).coerceIn(-2200f, 2200f)
                    val rx = worldAnchorX - b.x
                    val ry = worldAnchorY - b.y
                    val torque = rx * fy - ry * fx
                    b.angularVel = (b.angularVel + torque * b.invInertia * subDt * 25f).coerceIn(-16f, 16f)
                }

                b.vx *= 0.9985f
                b.vy *= 0.9985f
                b.angularVel *= 0.988f

                b.x += b.vx * subDt
                b.y += b.vy * subDt
                b.angle += b.angularVel * subDt
            }

            for (iter in 0 until 4) {
                for (j in joints) {
                    if (j in brokenJoints) continue
                    val a = bodyMap[j.bodyAId] ?: continue
                    val b = bodyMap[j.bodyBId] ?: continue
                    if (solveJoint(a, b, j, iter == 0)) {
                        brokenJoints.add(j)
                    }
                }
            }

            val count = bodies.size
            val extXArr = FloatArray(count)
            val extYArr = FloatArray(count)
            for (i in 0 until count) {
                val b = bodies[i]
                if (b.isCircle) {
                    extXArr[i] = b.scaledHalfW
                    extYArr[i] = b.scaledHalfW
                } else {
                    val c = abs(cos(b.angle))
                    val sinA = abs(sin(b.angle))
                    val hw = b.scaledHalfW
                    val hh = b.scaledHalfH
                    extXArr[i] = hw * c + hh * sinA
                    extYArr[i] = hw * sinA + hh * c
                }
                if (!b.isFrozen) {
                    solveWorldBounds(b, extXArr[i], extYArr[i])
                }
            }

            for (i in 0 until count) {
                val a = bodies[i]
                val ax = a.x
                val ay = a.y
                val aExtX = extXArr[i]
                val aExtY = extYArr[i]
                for (k in i + 1 until count) {
                    val b = bodies[k]
                    if (a.groupId == b.groupId) continue
                    if (a.isFrozen && b.isFrozen) continue
                    val bExtX = extXArr[k]
                    if (abs(b.x - ax) >= aExtX + bExtX) continue
                    val bExtY = extYArr[k]
                    if (abs(b.y - ay) >= aExtY + bExtY) continue
                    solveBodyCollision(a, b, aExtX, aExtY, bExtX, bExtY, brokenJoints)
                }
            }
        }

        if (brokenJoints.isNotEmpty()) {
            for (bj in brokenJoints) {
                detachJoint(bj, bodyMap)
            }
        }
    }

    private fun updateParticles(dt: Float) {
            if (snapParticles.size > 0) {
                val it = snapParticles.iterator()
                while (it.hasNext()) {
                    val p = it.next()
                    p.life -= dt
                    if (p.life <= 0f) {
                        it.remove()
                    } else {
                        p.vy += gravity * 0.45f * dt
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                        if (p.y > FLOOR_Y) {
                            p.y = FLOOR_Y
                            p.vy = 0f
                            p.vx *= 0.7f
                        }
                    }
                }
            }
        if (explosionFlashes.isNotEmpty()) {
            val fit = explosionFlashes.iterator()
            while (fit.hasNext()) {
                val f = fit.next()
                f.life -= dt
                if (f.life <= 0f) fit.remove()
            }
        }

        if (bloodParticles.isNotEmpty()) {
            val it = bloodParticles.iterator()
            while (it.hasNext()) {
                val p = it.next()
                p.life -= dt
                if (p.life <= 0f) {
                    it.remove()
                    continue
                }
                p.vy += gravity * 0.72f * dt
                p.vx *= 0.992f
                p.x += p.vx * dt
                p.y += p.vy * dt

                if (p.y >= FLOOR_Y) {
                    addWorldStain(p.x, FLOOR_Y + 2f, p.radius * (if (p.isSpray) 4.4f else 2.8f), p.radius * 1.4f, p.color, false)
                    it.remove()
                    continue
                }
                if (p.x <= LEFT_WALL_X) {
                    addWorldStain(LEFT_WALL_X + 2f, p.y, p.radius * 1.6f, p.radius * 3.8f, p.color, true)
                    it.remove()
                    continue
                }
                if (p.x >= RIGHT_WALL_X) {
                    addWorldStain(RIGHT_WALL_X - 2f, p.y, p.radius * 1.6f, p.radius * 3.8f, p.color, true)
                    it.remove()
                    continue
                }

                // Stain nearby props, weapons, or detached parts
                if (p.isSpray && Random.nextFloat() < 0.25f) {
                    val hit = hitTest(p.x, p.y, pad = 2f)
                    if (hit != null && hit.surfaceStains.size < 14) {
                        val dx = p.x - hit.x
                        val dy = p.y - hit.y
                        val c = cos(-hit.angle)
                        val s = sin(-hit.angle)
                        hit.surfaceStains.add(
                            BodyStain(
                                localX = (dx * c - dy * s).coerceIn(-hit.scaledHalfW * 0.8f, hit.scaledHalfW * 0.8f),
                                localY = (dx * s + dy * c).coerceIn(-hit.scaledHalfH * 0.8f, hit.scaledHalfH * 0.8f),
                                radius = p.radius * 1.9f,
                                color = p.color
                            )
                        )
                        it.remove()
                    }
                }
            }
        }

        // Gradual drying / fading of persistent stains
        for (stain in worldStains) {
            if (stain.alpha > 0.36f) {
                stain.alpha = (stain.alpha - 0.0045f * dt).coerceAtLeast(0.36f)
            }
        }
        for (b in bodies) {
            for (st in b.surfaceStains) {
                if (st.alpha > 0.36f) {
                    st.alpha = (st.alpha - 0.0045f * dt).coerceAtLeast(0.36f)
                }
            }
        }
    }

    private fun updateBleedingAndStrands(dt: Float, bodyMap: Map<Int, PhysicsBody>) {
        // Active region bleeding
        for (b in bodies) {
            if (b.bleedRate > 0.05f && b.monkeyVariant != MonkeyVariant.SKELETON) {
                b.bleedAccumulator += b.bleedRate * bloodIntensity.multiplier * dt
                val isSevere = b.role == BodyRole.CHEST || b.role == BodyRole.ABDOMEN || b.role == BodyRole.HEAD || b.bleedRate > 6f
                while (b.bleedAccumulator >= 1f) {
                    b.bleedAccumulator -= 1f
                    val bloodCol = bloodColorFor(b.monkeyVariant)
                    if (isSevere) {
                        val ang = Random.nextFloat() * 2f * PI.toFloat()
                        val spd = 80f + Random.nextFloat() * 190f
                        emitBloodParticle(b.x, b.y, cos(ang) * spd + b.vx * 0.3f, sin(ang) * spd - 40f, 3.2f + Random.nextFloat() * 2.4f, bloodCol, isSpray = true)
                    } else {
                        emitBloodParticle(
                            b.x + (Random.nextFloat() - 0.5f) * b.scaledHalfW,
                            b.y + (Random.nextFloat() - 0.5f) * b.scaledHalfH,
                            b.vx * 0.25f + (Random.nextFloat() - 0.5f) * 35f,
                            b.vy * 0.2f + 20f,
                            2.1f + Random.nextFloat() * 1.4f,
                            bloodCol,
                            isSpray = false
                        )
                    }
                    b.bleedRate = (b.bleedRate - 0.08f).coerceAtLeast(0f)
                }
            }
        }

        // Stretchy cheese-pull connective tissue strands
        if (tissueStrands.isNotEmpty()) {
            val it = tissueStrands.iterator()
            while (it.hasNext()) {
                val st = it.next()
                val a = bodyMap[st.bodyAId]
                val b = bodyMap[st.bodyBId]
                if (a == null || b == null) {
                    it.remove()
                    continue
                }
                val cosA = cos(a.angle)
                val sinA = sin(a.angle)
                val cosB = cos(b.angle)
                val sinB = sin(b.angle)
                val ax = a.x + st.localAx * cosA - st.localAy * sinA
                val ay = a.y + st.localAx * sinA + st.localAy * cosA
                val bx = b.x + st.localBx * cosB - st.localBy * sinB
                val by = b.y + st.localBx * sinB + st.localBy * cosB

                val dx = bx - ax
                val dy = by - ay
                val dist = sqrt(dx * dx + dy * dy)

                if (dist > st.maxLength) {
                    // Individual strand snap!
                    val snapX = (ax + bx) * 0.5f
                    val snapY = (ay + by) * 0.5f
                    repeat(2) {
                        emitBloodParticle(
                            snapX,
                            snapY,
                            (Random.nextFloat() - 0.5f) * 120f,
                            -40f + Random.nextFloat() * 80f,
                            2.5f,
                            st.color,
                            isSpray = false
                        )
                    }
                    it.remove()
                    continue
                }

                // Spring-Verlet midpoint physics (sags under gravity, wobbles organically)
                val targetMidX = (ax + bx) * 0.5f
                val targetMidY = (ay + by) * 0.5f + ((st.maxLength - dist).coerceAtLeast(0f) * 0.12f)
                val pullX = (targetMidX - st.midX) * 48f
                val pullY = (targetMidY - st.midY) * 48f + gravity * 0.08f
                st.midVx = (st.midVx + pullX * dt) * 0.86f
                st.midVy = (st.midVy + pullY * dt) * 0.86f
                st.midX += st.midVx * dt
                st.midY += st.midVy * dt

                // Gentle elastic pull between detached ends while strands remain intact
                if (dist > st.restLength && dist > 0.01f) {
                    val pull = ((dist - st.restLength) / st.maxLength) * 16f * dt * 60f
                    val nx = dx / dist
                    val ny = dy / dist
                    if (!a.isFrozen) {
                        a.vx += nx * pull * a.invMass
                        a.vy += ny * pull * a.invMass
                    }
                    if (!b.isFrozen) {
                        b.vx -= nx * pull * b.invMass
                        b.vy -= ny * pull * b.invMass
                    }
                }
            }
        }
    }

    private fun bloodColorFor(variant: MonkeyVariant): Long = when (variant) {
        MonkeyVariant.ZOMBIE -> 0xFF4D6B2BL
        MonkeyVariant.ROBOT -> 0xFF282A2EL
        else -> 0xFFB81D24L
    }

    private fun emitBloodParticle(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        radius: Float,
        color: Long,
        isSpray: Boolean
    ) {
        if (bloodParticles.size >= MAX_BLOOD_PARTICLES) {
            bloodParticles.removeAt(0)
        }
        bloodParticles.add(
            BloodParticle(
                x = x,
                y = y,
                vx = vx,
                vy = vy,
                radius = radius,
                life = 1.6f + Random.nextFloat() * 0.9f,
                maxLife = 2.5f,
                color = color,
                isSpray = isSpray
            )
        )
    }

    private fun addWorldStain(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        color: Long,
        isWall: Boolean
    ) {
        if (worldStains.size >= MAX_WORLD_STAINS) {
            worldStains.removeAt(0)
        }
        worldStains.add(WorldStain(x, y, w.coerceIn(8f, 46f), h.coerceIn(5f, 34f), color, 0.88f, isWall))
    }

    fun cleanBlood() {
        bloodParticles.clear()
        worldStains.clear()
        for (b in bodies) {
            b.surfaceStains.clear()
        }
    }

    private fun defaultExpressionFor(head: PhysicsBody): MonkeyExpression {
        return when {
            head.health <= 0f -> MonkeyExpression.DEAD
            head.monkeyVariant == MonkeyVariant.SLEEPING -> MonkeyExpression.UNCONSCIOUS
            head.itemId == "monkey_happy" -> MonkeyExpression.HAPPY
            head.itemId == "monkey_angry" -> MonkeyExpression.ANGRY
            head.health < 40f -> MonkeyExpression.SAD
            else -> MonkeyExpression.NEUTRAL
        }
    }

    private fun solveJoint(a: PhysicsBody, b: PhysicsBody, j: PhysicsJoint, checkBreak: Boolean): Boolean {
        val cosA = cos(a.angle)
        val sinA = sin(a.angle)
        val cosB = cos(b.angle)
        val sinB = sin(b.angle)

        val ax = a.x + j.localAx * cosA - j.localAy * sinA
        val ay = a.y + j.localAx * sinA + j.localAy * cosA
        val bx = b.x + j.localBx * cosB - j.localBy * sinB
        val by = b.y + j.localBx * sinB + j.localBy * cosB

        val dx = bx - ax
        val dy = by - ay
        val dist = sqrt(dx * dx + dy * dy)
        if (dist < 0.0001f) {
            j.stressRatio = 0f
            return false
        }
        if (j.isMaxOnly && dist <= j.restLength) {
            j.stressRatio = 0f
            return false
        }

        val stretch = (dist - j.restLength).coerceAtLeast(0f)
        if (checkBreak && j.kind == JointKind.SKELETAL && j.breakStretchThreshold.isFinite()) {
            val ratio = (stretch / j.breakStretchThreshold).coerceIn(0f, 1.5f)
            j.stressRatio = ratio
            if (stretch >= j.breakStretchThreshold) {
                return true
            }
        } else {
            j.stressRatio = 0f
        }

        val diff = (dist - j.restLength) / dist
        val totalInvMass = a.invMass + b.invMass
        if (totalInvMass <= 0f) return false

        val effectiveStiff = when {
            grabbedBodyId == a.id || grabbedBodyId == b.id -> j.stiffness * 0.14f
            grabbedBodyId != null && stretch > 8f -> j.stiffness * 0.26f
            else -> j.stiffness
        }

        val corrX = dx * diff * effectiveStiff
        val corrY = dy * diff * effectiveStiff

        val wA = a.invMass / totalInvMass
        val wB = b.invMass / totalInvMass

        if (!a.isFrozen) {
            a.x += corrX * wA
            a.y += corrY * wA
            a.vx += corrX * wA * 18f
            a.vy += corrY * wA * 18f
        }
        if (!b.isFrozen) {
            b.x -= corrX * wB
            b.y -= corrY * wB
            b.vx -= corrX * wB * 18f
            b.vy -= corrY * wB * 18f
        }

        if (j.kind == JointKind.WELD) {
            val angleDiff = normalizeAngle(b.angle - a.angle)
            if (!a.isFrozen && !b.isFrozen) {
                a.angle += angleDiff * 0.4f
                b.angle -= angleDiff * 0.4f
            } else if (!b.isFrozen) {
                b.angle -= angleDiff * 0.8f
            } else if (!a.isFrozen) {
                a.angle += angleDiff * 0.8f
            }
        } else if (j.minAngleDiff != null && j.maxAngleDiff != null) {
            val relAngle = normalizeAngle(b.angle - a.angle)
            if (relAngle < j.minAngleDiff) {
                val fix = (j.minAngleDiff - relAngle) * 0.35f
                if (!b.isFrozen) b.angle += fix
                if (!a.isFrozen) a.angle -= fix * 0.3f
            } else if (relAngle > j.maxAngleDiff) {
                val fix = (relAngle - j.maxAngleDiff) * 0.35f
                if (!b.isFrozen) b.angle -= fix
                if (!a.isFrozen) a.angle += fix * 0.3f
            }
        }
        return false
    }

    fun detachJoint(joint: PhysicsJoint, bodyMap: Map<Int, PhysicsBody> = bodies.associateBy { it.id }) {
        if (!joints.remove(joint)) return
        emitSound(SoundEvent.SNAP)
        val a = bodyMap[joint.bodyAId]
        val b = bodyMap[joint.bodyBId]
        if (a != null) {
            a.stumpMarks.add(StumpMark(joint.localAx, joint.localAy))
            val cosA = cos(a.angle)
            val sinA = sin(a.angle)
            val wx = a.x + joint.localAx * cosA - joint.localAy * sinA
            val wy = a.y + joint.localAx * sinA + joint.localAy * cosA
            spawnSnapParticles(wx, wy, a.monkeyVariant)

            if (a.monkeyVariant != MonkeyVariant.SKELETON && a.shape != ItemShape.DUMMY_RAGDOLL) {
                val isMajor = a.role == BodyRole.CHEST || a.role == BodyRole.ABDOMEN || a.role == BodyRole.HEAD
                a.bleedRate = (a.bleedRate + if (isMajor) 14f else 5.5f).coerceAtMost(24f)
                a.woundOpenness = (a.woundOpenness + 0.45f).coerceAtMost(1f)
            }
        }
        if (b != null) {
            b.stumpMarks.add(StumpMark(joint.localBx, joint.localBy))
            if (b.monkeyVariant != MonkeyVariant.SKELETON && b.shape != ItemShape.DUMMY_RAGDOLL) {
                b.bleedRate = (b.bleedRate + 5f).coerceAtMost(20f)
                b.woundOpenness = (b.woundOpenness + 0.35f).coerceAtMost(1f)
            }
        }

        if (a != null && b != null) {
            if (a.shape != ItemShape.DUMMY_RAGDOLL) {
                spawnTissueStrandsForJoint(a, b, joint)
            }

            val compA = collectConnectedComponent(a.id)
            if (b.id !in compA) {
                val compB = collectConnectedComponent(b.id)
                val compAHasChest = compA.any { bodyMap[it]?.role == BodyRole.CHEST }
                val detachedIds = if (compAHasChest) compB else compA
                val freshGroupId = nextGroupId++
                for (id in detachedIds) {
                    bodyMap[id]?.let { part ->
                        part.groupId = freshGroupId
                        part.isDetached = true
                    }
                }
            }

            val charId = a.characterId
            val isVitalSever = (a.role == BodyRole.HEAD && b.role == BodyRole.CHEST) ||
                (b.role == BodyRole.HEAD && a.role == BodyRole.CHEST) ||
                (a.role == BodyRole.CHEST && b.role == BodyRole.ABDOMEN) ||
                (b.role == BodyRole.CHEST && a.role == BodyRole.ABDOMEN)

            bodies.filter { it.characterId == charId && it.role == BodyRole.HEAD }.forEach { head ->
                if (isVitalSever) {
                    head.health = 0f
                    head.expression = MonkeyExpression.DEAD
                } else {
                    head.health = (head.health - 22f).coerceAtLeast(10f)
                    head.expression = if (head.health < 35f) MonkeyExpression.SCARED else MonkeyExpression.PAIN
                    head.expressionTimer = 2.6f
                }
            }
        }
    }

    private fun spawnTissueStrandsForJoint(a: PhysicsBody, b: PhysicsBody, joint: PhysicsJoint) {
        if (a.monkeyVariant == MonkeyVariant.SKELETON) return
        val s = (a.scale + b.scale) * 0.5f
        val cosA = cos(a.angle)
        val sinA = sin(a.angle)
        val cosB = cos(b.angle)
        val sinB = sin(b.angle)
        val ax = a.x + joint.localAx * cosA - joint.localAy * sinA
        val ay = a.y + joint.localAx * sinA + joint.localAy * cosA
        val bx = b.x + joint.localBx * cosB - joint.localBy * sinB
        val by = b.y + joint.localBx * sinB + joint.localBy * cosB

        val palette = when (a.monkeyVariant) {
            MonkeyVariant.ROBOT -> longArrayOf(0xFFE5B822L, 0xFF4CC9F0L, 0xFFD96514L)
            MonkeyVariant.ZOMBIE -> longArrayOf(0xFF9EB58EL, 0xFF6B8548L, 0xFFC5D4A9L)
            else -> longArrayOf(0xFFF0D4B4L, 0xFFE5A498L, 0xFFD96B6BL, 0xFFF7E5CBL)
        }

        val strandCount = 7
        for (i in 0 until strandCount) {
            if (tissueStrands.size >= MAX_STRANDS) {
                tissueStrands.removeAt(0)
            }
            val spread = (i - strandCount / 2f) * 3.2f * s
            val perpX = -sinA * spread
            val perpY = cosA * spread
            val maxLen = (68f + i * 11f + Random.nextFloat() * 34f) * s
            tissueStrands.add(
                TissueStrand(
                    id = nextStrandId++,
                    bodyAId = a.id,
                    bodyBId = b.id,
                    localAx = joint.localAx + perpX * 0.45f,
                    localAy = joint.localAy + perpY * 0.45f,
                    localBx = joint.localBx - perpX * 0.45f,
                    localBy = joint.localBy - perpY * 0.45f,
                    restLength = (14f + i * 2f) * s,
                    maxLength = maxLen,
                    baseThickness = (3.4f + Random.nextFloat() * 2.1f) * s,
                    color = palette[i % palette.size],
                    midX = (ax + bx) * 0.5f,
                    midY = (ay + by) * 0.5f
                )
            )
        }
    }

    fun applyRegionDamage(
        b: PhysicsBody,
        severity: Float,
        isSharp: Boolean,
        impactWorldX: Float = b.x,
        impactWorldY: Float = b.y
    ) {
        if (!b.isLiving || b.role == BodyRole.ORGAN) return
        if (b.shape == ItemShape.DUMMY_RAGDOLL) {
            damageStructBody(b, severity.coerceIn(2f, 80f), impactWorldX, impactWorldY)
            return
        }
        val dmg = severity.coerceIn(2f, 80f)
        b.superficialDamage = (b.superficialDamage + dmg * if (isSharp) 1.1f else 0.7f).coerceAtMost(100f)
        b.health = (b.health - dmg * 0.8f).coerceAtLeast(0f)

        val isTorsoOrHead = b.role == BodyRole.CHEST || b.role == BodyRole.ABDOMEN || b.role == BodyRole.HEAD
        if (!isSharp && severity > 44f && !b.isFractured && b.role != BodyRole.EAR && b.role != BodyRole.TAIL) {
            b.isFractured = true
        }

        if (b.monkeyVariant != MonkeyVariant.SKELETON) {
            val woundGain = if (isSharp) dmg * 0.015f else dmg * 0.008f
            b.woundOpenness = (b.woundOpenness + woundGain).coerceAtMost(1f)
            val bleedGain = if (isTorsoOrHead) dmg * 0.22f else dmg * 0.1f
            b.bleedRate = (b.bleedRate + bleedGain).coerceAtMost(24f)

            val bloodCol = bloodColorFor(b.monkeyVariant)
            val burstCount = ((dmg / 12f).toInt().coerceIn(2, 10) * bloodIntensity.multiplier).toInt().coerceAtLeast(1)
            repeat(burstCount) {
                val ang = Random.nextFloat() * 2f * PI.toFloat()
                val spd = if (isTorsoOrHead) 110f + Random.nextFloat() * 210f else 40f + Random.nextFloat() * 90f
                emitBloodParticle(impactWorldX, impactWorldY, cos(ang) * spd, sin(ang) * spd - 45f, if (isTorsoOrHead) 3.4f else 2.2f, bloodCol, isSpray = isTorsoOrHead)
            }
        }

        // Internal & organ damage for Head, Chest, Abdomen
        if (isTorsoOrHead) {
            val internalHit = dmg * if (isSharp) 0.9f else 1.15f
            b.internalDamage = (b.internalDamage + internalHit).coerceAtMost(100f)
            for (org in b.organs) {
                if (!org.removed) {
                    if (b.woundOpenness > 0.42f) org.exposed = true
                    org.health = (org.health - internalHit * 0.55f).coerceAtLeast(0f)
                }
            }
        }

        evaluateCharacterConsciousness(b.characterId)
    }

    private fun evaluateCharacterConsciousness(characterId: Int) {
        val parts = bodies.filter { it.characterId == characterId }
        val head = parts.firstOrNull { it.role == BodyRole.HEAD } ?: return
        val chest = parts.firstOrNull { it.role == BodyRole.CHEST }

        val brain = head.organs.firstOrNull { it.type == OrganType.BRAIN }
        val heart = chest?.organs?.firstOrNull { it.type == OrganType.HEART }
        val lungs = chest?.organs?.firstOrNull { it.type == OrganType.LUNGS }

        val dead = head.health <= 0f ||
            (brain != null && (brain.removed || brain.health <= 0f)) ||
            (heart != null && (heart.removed || heart.health <= 0f)) ||
            (lungs != null && (lungs.removed || lungs.health <= 0f))

        if (dead) {
            head.health = 0f
            head.expression = MonkeyExpression.DEAD
            return
        }

        val unconscious = (brain != null && brain.health < 45f) ||
            (chest != null && chest.internalDamage > 70f) ||
            head.health < 25f

        if (unconscious) {
            head.expression = MonkeyExpression.UNCONSCIOUS
            head.expressionTimer = 3.5f
        } else {
            head.expression = MonkeyExpression.PAIN
            head.expressionTimer = 1.8f
        }
    }

    fun tryExtractOrgan(hostBodyId: Int, worldX: Float, worldY: Float): PhysicsBody? {
        val host = bodies.firstOrNull { it.id == hostBodyId } ?: return null
        val exposed = host.organs.filter { it.exposed && !it.removed }
        if (exposed.isEmpty()) return null

        val cosA = cos(-host.angle)
        val sinA = sin(-host.angle)
        val lx = (worldX - host.x) * cosA - (worldY - host.y) * sinA
        val ly = (worldX - host.x) * sinA + (worldY - host.y) * cosA

        val target = exposed.minByOrNull { org ->
            val dx = lx - org.localX * host.scale
            val dy = ly - org.localY * host.scale
            dx * dx + dy * dy
        } ?: return null

        val dx = lx - target.localX * host.scale
        val dy = ly - target.localY * host.scale
        if (dx * dx + dy * dy > (target.radius * host.scale + 16f) * (target.radius * host.scale + 16f)) {
            return null
        }

        saveUndoSnapshot()
        target.removed = true
        val c = cos(host.angle)
        val s = sin(host.angle)
        val ox = host.x + target.localX * host.scale * c - target.localY * host.scale * s
        val oy = host.y + target.localX * host.scale * s + target.localY * host.scale * c

        val organBody = PhysicsBody(
            id = nextBodyId++,
            groupId = nextGroupId++,
            characterId = host.characterId,
            itemId = "organ_${target.type.name.lowercase()}",
            label = target.type.label,
            shape = ItemShape.WOOD_CRATE,
            role = BodyRole.ORGAN,
            x = ox,
            y = oy,
            halfW = target.radius,
            halfH = target.radius,
            isCircle = true,
            mass = 1.1f * host.scale,
            restitution = 0.25f,
            friction = 0.7f,
            scale = host.scale,
            primaryColor = 0xFFC44D58L,
            accentColor = 0xFF7D1F28L,
            isLiving = true,
            monkeyVariant = host.monkeyVariant,
            health = target.health,
            isDetached = true,
            organType = target.type
        )
        bodies.add(organBody)
        host.bleedRate = (host.bleedRate + 10f).coerceAtMost(24f)
        evaluateCharacterConsciousness(host.characterId)
        return organBody
    }

    fun tryReattachOrgan(organBodyId: Int): Boolean {
        val organBody = bodies.firstOrNull { it.id == organBodyId && it.role == BodyRole.ORGAN } ?: return false
        val type = organBody.organType ?: return false

        val host = bodies.firstOrNull { b ->
            b.id != organBodyId &&
                b.organs.any { it.type == type && it.removed && it.exposed } &&
                hypotDist(b.x - organBody.x, b.y - organBody.y) < (b.scaledHalfW + 36f)
        } ?: return false

        val slot = host.organs.firstOrNull { it.type == type && it.removed } ?: return false
        saveUndoSnapshot()
        slot.removed = false
        slot.health = organBody.health.coerceAtLeast(35f)
        bodies.remove(organBody)
        if (grabbedBodyId == organBodyId) grabbedBodyId = null
        evaluateCharacterConsciousness(host.characterId)
        return true
    }

    fun slashAt(worldX: Float, worldY: Float) {
        val hit = hitTest(worldX, worldY, pad = 10f) ?: return
        saveUndoSnapshot()
        emitSound(SoundEvent.SLASH)
        applyRegionDamage(hit, severity = 34f, isSharp = true, impactWorldX = worldX, impactWorldY = worldY)
        if (hit.role == BodyRole.HEAD || hit.role == BodyRole.CHEST || hit.role == BodyRole.ABDOMEN) {
            hit.woundOpenness = (hit.woundOpenness + 0.35f).coerceAtMost(1f)
            if (hit.woundOpenness > 0.38f) {
                hit.organs.forEach { if (!it.removed) it.exposed = true }
            }
        }
    }

    fun injectSyringeAt(worldX: Float, worldY: Float) {
        val hit = hitTest(worldX, worldY, pad = 12f) ?: return
        if (!hit.isLiving) return
        saveUndoSnapshot()
        // Adrenaline + Blood-thinner shock serum
        bodies.filter { it.characterId == hit.characterId }.forEach { part ->
            part.bleedRate = (part.bleedRate + 6f).coerceAtMost(24f)
            part.vx += (Random.nextFloat() - 0.5f) * 260f
            part.vy -= 140f
            if (part.role == BodyRole.HEAD && part.health > 0f) {
                part.expression = MonkeyExpression.SCARED
                part.expressionTimer = 2.4f
            }
        }
    }

    fun healAt(worldX: Float, worldY: Float) {
        val hit = hitTest(worldX, worldY, pad = 14f) ?: return
        if (!hit.isLiving) return
        saveUndoSnapshot()
        bodies.filter { it.characterId == hit.characterId }.forEach { part ->
            part.health = 100f
            part.superficialDamage = 0f
            part.internalDamage = 0f
            part.isFractured = false
            part.woundOpenness = 0f
            part.bleedRate = 0f
            part.surfaceStains.clear()
            part.organs.forEach { org ->
                if (!org.removed) {
                    org.health = 100f
                    org.exposed = false
                }
            }
            if (part.role == BodyRole.HEAD) {
                part.expression = MonkeyExpression.HAPPY
                part.expressionTimer = 1.6f
            }
        }
    }

    fun isTriggerable(shape: ItemShape): Boolean = when (shape) {
        ItemShape.PISTOL,
        ItemShape.RIFLE,
        ItemShape.SHOTGUN,
        ItemShape.SNIPER,
        ItemShape.EXPLOSIVE_BARREL,
        ItemShape.TNT_BOX,
        ItemShape.GRENADE,
        ItemShape.C4,
        ItemShape.LANDMINE,
        ItemShape.THRUSTER,
        ItemShape.LASER,
        ItemShape.TORCH,
        ItemShape.TESLA_COIL,
        ItemShape.BATTERY,
        ItemShape.MONITOR,
        ItemShape.MOTOR_BUGGY -> true
        else -> false
    }

    fun activateAt(worldX: Float, worldY: Float): Boolean {
        val hit = hitTest(worldX, worldY, pad = 16f) ?: return false
        return activateBodies(setOf(hit.id))
    }

    fun activateBodies(ids: Set<Int>): Boolean {
        if (ids.isEmpty()) return false
        var triggeredAny = false
        val snapshot = bodies.filter { it.id in ids }
        for (b in snapshot) {
            if (b.isBroken) continue
            when (b.shape) {
                ItemShape.PISTOL, ItemShape.SHOTGUN, ItemShape.SNIPER -> {
                    fireWeapon(b)
                    triggeredAny = true
                }
                ItemShape.RIFLE -> {
                    b.isActivated = !b.isActivated
                    if (b.isActivated) fireWeapon(b)
                    triggeredAny = true
                }
                ItemShape.EXPLOSIVE_BARREL, ItemShape.TNT_BOX, ItemShape.C4, ItemShape.LANDMINE -> {
                    detonateBody(b)
                    triggeredAny = true
                }
                ItemShape.GRENADE -> {
                    if (b.fuseTimer < 0f) {
                        b.fuseTimer = 2.0f
                        b.isActivated = true
                    } else {
                        detonateBody(b)
                    }
                    triggeredAny = true
                }
                ItemShape.TORCH -> {
                    b.isActivated = !b.isActivated
                    b.isBurning = b.isActivated
                    triggeredAny = true
                }
                ItemShape.THRUSTER, ItemShape.LASER, ItemShape.TESLA_COIL, ItemShape.BATTERY, ItemShape.MONITOR, ItemShape.MOTOR_BUGGY -> {
                    b.isActivated = !b.isActivated
                    triggeredAny = true
                }
                else -> Unit
            }
        }
        return triggeredAny
    }

    fun fireWeapon(gun: PhysicsBody) {
        if (gun.fireCooldown > 0f || gun.isBroken) return
        val c = cos(gun.angle)
        val s = sin(gun.angle)
        val muzzleX = gun.x + c * (gun.scaledHalfW + 8f)
        val muzzleY = gun.y + s * (gun.scaledHalfW + 8f) - 2f

        when (gun.shape) {
            ItemShape.PISTOL -> {
                spawnProjectile(gun.id, muzzleX, muzzleY, c, s, speed = 1650f, damage = 38f, impulse = 320f)
                gun.fireCooldown = 0.22f
                applyRecoil(gun, c, s, 95f)
                emitSound(SoundEvent.GUNSHOT)
            }
            ItemShape.RIFLE -> {
                val jitter = (Random.nextFloat() - 0.5f) * 0.06f
                spawnProjectile(gun.id, muzzleX, muzzleY, cos(gun.angle + jitter), sin(gun.angle + jitter), speed = 1850f, damage = 28f, impulse = 240f)
                gun.fireCooldown = 0.11f
                applyRecoil(gun, c, s, 60f)
                emitSound(SoundEvent.GUNSHOT)
            }
            ItemShape.SHOTGUN -> {
                for (p in -2..2) {
                    val spread = gun.angle + p * 0.065f + (Random.nextFloat() - 0.5f) * 0.02f
                    spawnProjectile(gun.id, muzzleX, muzzleY, cos(spread), sin(spread), speed = 1480f, damage = 22f, impulse = 210f)
                }
                gun.fireCooldown = 0.55f
                applyRecoil(gun, c, s, 210f)
                emitSound(SoundEvent.SHOTGUN_BLAST)
            }
            ItemShape.SNIPER -> {
                spawnProjectile(gun.id, muzzleX, muzzleY, c, s, speed = 2450f, damage = 86f, impulse = 560f, color = 0xFFFF8833)
                gun.fireCooldown = 0.75f
                applyRecoil(gun, c, s, 240f)
                emitSound(SoundEvent.SHOTGUN_BLAST)
            }
            else -> return
        }
        gun.muzzleFlashTimer = 0.09f
        repeat(4) {
            if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
            val ang = gun.angle + (Random.nextFloat() - 0.5f) * 0.7f
            val spd = 160f + Random.nextFloat() * 220f
            snapParticles.add(SnapParticle(muzzleX, muzzleY, cos(ang) * spd, sin(ang) * spd, 2.8f, 0.14f, 0.14f, 0xFFFFD166))
        }
    }

    private fun applyRecoil(gun: PhysicsBody, dirX: Float, dirY: Float, recoil: Float) {
        if (!gun.isFrozen) {
            gun.vx -= dirX * recoil
            gun.vy -= dirY * recoil * 0.5f - 25f
            gun.angularVel -= 1.8f
        }
    }

    private fun spawnProjectile(
        sourceId: Int,
        x: Float,
        y: Float,
        dirX: Float,
        dirY: Float,
        speed: Float,
        damage: Float,
        impulse: Float,
        color: Long = 0xFFFFD166
    ) {
        if (projectiles.size >= 80) projectiles.removeAt(0)
        projectiles.add(
            Projectile(
                id = nextProjectileId++,
                sourceBodyId = sourceId,
                x = x,
                y = y,
                prevX = x,
                prevY = y,
                vx = dirX * speed,
                vy = dirY * speed,
                damage = damage,
                impulse = impulse,
                color = color
            )
        )
    }

    fun detonateBody(exp: PhysicsBody) {
        if (exp.isBroken) return
        exp.isBroken = true
        emitSound(SoundEvent.EXPLOSION)
        val ex = exp.x
        val ey = exp.y
        val blastRadius = when (exp.shape) {
            ItemShape.TNT_BOX -> 300f
            ItemShape.C4 -> 280f
            ItemShape.EXPLOSIVE_BARREL -> 260f
            else -> 210f
        }

        bodies.remove(exp)
        joints.removeAll { it.bodyAId == exp.id || it.bodyBId == exp.id }
        tissueStrands.removeAll { it.bodyAId == exp.id || it.bodyBId == exp.id }
        if (grabbedBodyId == exp.id) grabbedBodyId = null

        explosionFlashes.add(ExplosionFlash(ex, ey, blastRadius, life = 0.42f, maxLife = 0.42f))

        val blastPalette = longArrayOf(0xFFFF6B35L, 0xFFFFD166L, 0xFF34383DL, 0xFFE63946L)
        repeat(24) { i ->
            if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 160f + Random.nextFloat() * 520f
            snapParticles.add(
                SnapParticle(
                    x = ex,
                    y = ey,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - 90f,
                    radius = 3.5f + Random.nextFloat() * 5.5f,
                    life = 0.35f + Random.nextFloat() * 0.55f,
                    maxLife = 0.9f,
                    color = blastPalette[i % blastPalette.size]
                )
            )
        }

        val brokenJoints = mutableListOf<PhysicsJoint>()
        val bodySnapshot = bodies.toList()
        for (b in bodySnapshot) {
            val dx = b.x - ex
            val dy = b.y - ey
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(12f)
            if (dist > blastRadius) continue
            val falloff = (1f - dist / blastRadius).coerceIn(0.15f, 1f)
            val nx = dx / dist
            val ny = dy / dist

            if (!b.isFrozen) {
                val push = 1050f * falloff * b.invMass
                b.vx += nx * push
                b.vy += ny * push - 220f * falloff
                b.angularVel += (Random.nextFloat() - 0.5f) * 14f * falloff
            }

            if (b.isLiving) {
                applyRegionDamage(b, 68f * falloff, isSharp = false, b.x, b.y)
            } else if (b.shape == ItemShape.MONITOR) {
                damageStructBody(b, 85f * falloff, b.x, b.y)
            }

            if (falloff > 0.42f) {
                for (j in joints) {
                    if (j.kind == JointKind.SKELETAL && j !in brokenJoints && (j.bodyAId == b.id || j.bodyBId == b.id)) {
                        brokenJoints.add(j)
                    }
                }
            }

            if (falloff > 0.32f && !b.isBroken && (b.shape == ItemShape.EXPLOSIVE_BARREL || b.shape == ItemShape.TNT_BOX || b.shape == ItemShape.GRENADE || b.shape == ItemShape.C4 || b.shape == ItemShape.LANDMINE)) {
                if (b.fuseTimer < 0f) {
                    b.fuseTimer = 0.08f
                }
            } else if (falloff > 0.35f && isFlammable(b)) {
                igniteBody(b)
            }
        }

        val bodyMap = bodies.associateBy { it.id }
        for (bj in brokenJoints) {
            detachJoint(bj, bodyMap)
        }
    }

    private fun damageStructBody(b: PhysicsBody, dmg: Float, hitX: Float, hitY: Float) {
        if (b.isBroken && b.shape == ItemShape.MONITOR) return
        b.health = (b.health - dmg).coerceAtLeast(0f)
        if (b.health <= 25f && !b.isBroken) {
            b.isBroken = true
            b.isActivated = false
            val sparkCol = if (b.itemId == "dummy_robot" || b.shape == ItemShape.MONITOR) 0xFF4CC9F0L else 0xFFFFD166L
            repeat(8) {
                if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                val ang = Random.nextFloat() * 2f * PI.toFloat()
                val spd = 80f + Random.nextFloat() * 180f
                snapParticles.add(SnapParticle(hitX, hitY, cos(ang) * spd, sin(ang) * spd - 40f, 2.5f, 0.45f, 0.45f, sparkCol))
            }
        }
    }

    private fun updateWeaponsAndElectronics(dt: Float, bodyMap: Map<Int, PhysicsBody>) {
        laserBeams.clear()

        // Propagate power from active batteries across physical links
        val batteryPoweredIds = HashSet<Int>()
        for (b in bodies) {
            if (b.shape == ItemShape.BATTERY && b.isActivated) {
                for (j in joints) {
                    if (j.kind != JointKind.SKELETAL) {
                        if (j.bodyAId == b.id) batteryPoweredIds.add(j.bodyBId)
                        if (j.bodyBId == b.id) batteryPoweredIds.add(j.bodyAId)
                    }
                }
            }
        }

        val toDetonate = mutableListOf<PhysicsBody>()

        for (b in bodies) {
            if (b.fireCooldown > 0f) b.fireCooldown = (b.fireCooldown - dt).coerceAtLeast(0f)
            if (b.muzzleFlashTimer > 0f) b.muzzleFlashTimer = (b.muzzleFlashTimer - dt).coerceAtLeast(0f)

            if (b.fuseTimer >= 0f) {
                b.fuseTimer -= dt
                if (b.fuseTimer <= 0f) {
                    toDetonate.add(b)
                    continue
                }
            }

            if (b.shape == ItemShape.RIFLE && b.isActivated && b.fireCooldown <= 0f) {
                fireWeapon(b)
            }

            val powered = b.isActivated || (b.id in batteryPoweredIds)

            if (b.shape == ItemShape.THRUSTER && powered) {
                val c = cos(b.angle)
                val s = sin(b.angle)
                if (!b.isFrozen) {
                    b.vx += c * 1250f * dt
                    b.vy += s * 1250f * dt
                }
                if (Random.nextFloat() < 0.65f) {
                    if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                    val exX = b.x - c * b.scaledHalfW
                    val exY = b.y - s * b.scaledHalfW
                    val col = if (Random.nextFloat() < 0.5f) 0xFFFF6B35L else 0xFFFFD166L
                    snapParticles.add(SnapParticle(exX, exY, -c * 240f + (Random.nextFloat() - 0.5f) * 60f, -s * 240f + (Random.nextFloat() - 0.5f) * 60f, 3.2f, 0.22f, 0.22f, col))
                }
            }

            if (b.shape == ItemShape.MOTOR_BUGGY && powered && !b.isFrozen) {
                val c = cos(b.angle)
                val s = sin(b.angle)
                b.vx = (b.vx + c * 520f * dt).coerceIn(-680f, 680f)
                b.vy += s * 120f * dt
                for (j in joints) {
                    if (j.bodyAId == b.id) {
                        bodyMap[j.bodyBId]?.let { w -> w.angularVel = (b.vx / 22f) }
                    }
                }
            }

            if (b.shape == ItemShape.LASER && powered) {
                val c = cos(b.angle)
                val s = sin(b.angle)
                val startX = b.x + c * (b.scaledHalfW + 4f)
                val startY = b.y + s * (b.scaledHalfW + 4f)
                var endX = startX
                var endY = startY
                var hitBody: PhysicsBody? = null
                var stepD = 16f
                while (stepD <= 1350f) {
                    val tx = startX + c * stepD
                    val ty = startY + s * stepD
                    if (tx <= LEFT_WALL_X || tx >= RIGHT_WALL_X || ty <= CEILING_Y || ty >= FLOOR_Y) {
                        endX = tx.coerceIn(LEFT_WALL_X, RIGHT_WALL_X)
                        endY = ty.coerceIn(CEILING_Y, FLOOR_Y)
                        break
                    }
                    val target = hitTest(tx, ty, pad = 2f)
                    if (target != null && target.id != b.id) {
                        endX = tx
                        endY = ty
                        hitBody = target
                        break
                    }
                    endX = tx
                    endY = ty
                    stepD += 16f
                }
                laserBeams.add(LaserBeamSegment(startX, startY, endX, endY, b.accentColor))
                if (hitBody != null) {
                    if (hitBody.shape == ItemShape.EXPLOSIVE_BARREL || hitBody.shape == ItemShape.TNT_BOX || hitBody.shape == ItemShape.C4 || hitBody.shape == ItemShape.GRENADE || hitBody.shape == ItemShape.LANDMINE) {
                        toDetonate.add(hitBody)
                    } else if (hitBody.isLiving) {
                        applyRegionDamage(hitBody, 28f * dt, isSharp = true, endX, endY)
                        if (isFlammable(hitBody)) igniteBody(hitBody)
                    } else {
                        damageStructBody(hitBody, 28f * dt, endX, endY)
                        if (isFlammable(hitBody)) igniteBody(hitBody)
                    }
                    if (Random.nextFloat() < 0.35f) {
                        if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                        snapParticles.add(SnapParticle(endX, endY, -c * 90f + (Random.nextFloat() - 0.5f) * 80f, -s * 90f - 40f, 2.2f, 0.18f, 0.18f, b.accentColor))
                    }
                }
            }
        }

        for (exp in toDetonate) {
            detonateBody(exp)
        }
    }

    fun igniteAt(worldX: Float, worldY: Float): Boolean {
        val hit = hitTest(worldX, worldY, pad = 16f) ?: return false
        saveUndoSnapshot()
        return igniteBody(hit)
    }

    fun igniteBody(b: PhysicsBody): Boolean {
        if (b.shape == ItemShape.TORCH) {
            b.isActivated = true
            b.isBurning = true
            return true
        }
        if (!isFlammable(b)) return false
        if (waterEnabled && submergedRatio(b) > 0.25f) return false
        b.isBurning = true
        return true
    }

    fun shockAt(worldX: Float, worldY: Float): Boolean {
        val hit = hitTest(worldX, worldY, pad = 18f) ?: return false
        saveUndoSnapshot()
        emitSound(SoundEvent.ELECTRIC_ZAP)
        if (electricArcs.size < 40) {
            electricArcs.add(ElectricArc(hit.x, (hit.y - 75f).coerceAtLeast(CEILING_Y), hit.x, hit.y, 0.18f))
        }
        return shockBody(hit)
    }

    fun shockBody(b: PhysicsBody): Boolean {
        if (!isConductive(b) && !b.isLiving) return false
        b.shockTimer = max(b.shockTimer, 0.45f)
        if (b.shape == ItemShape.EXPLOSIVE_BARREL || b.shape == ItemShape.TNT_BOX || b.shape == ItemShape.C4) {
            if (b.fuseTimer < 0f) b.fuseTimer = 0.25f
        }
        if (b.shape == ItemShape.MONITOR || b.itemId == "dummy_robot") {
            damageStructBody(b, 14f, b.x, b.y)
        }
        return true
    }

    private fun isFlammable(b: PhysicsBody): Boolean {
        if (b.monkeyVariant == MonkeyVariant.ROBOT || b.itemId == "dummy_robot") return false
        if (b.isLiving) return true
        return when (b.shape) {
            ItemShape.WOOD_CRATE,
            ItemShape.CHAIR,
            ItemShape.TABLE,
            ItemShape.OIL_BARREL,
            ItemShape.EXPLOSIVE_BARREL,
            ItemShape.TNT_BOX,
            ItemShape.C4,
            ItemShape.GRENADE,
            ItemShape.LANDMINE,
            ItemShape.TIRE,
            ItemShape.TORCH,
            ItemShape.BAT,
            ItemShape.SPEAR,
            ItemShape.RIFLE,
            ItemShape.SHOTGUN -> true
            else -> false
        }
    }

    private fun isConductive(b: PhysicsBody): Boolean {
        if (b.isLiving) return true
        return when (b.shape) {
            ItemShape.METAL_CRATE,
            ItemShape.OIL_BARREL,
            ItemShape.EXPLOSIVE_BARREL,
            ItemShape.BATTERY,
            ItemShape.MONITOR,
            ItemShape.THRUSTER,
            ItemShape.LASER,
            ItemShape.TESLA_COIL,
            ItemShape.SPRING_BLOCK,
            ItemShape.UTILITY_CART,
            ItemShape.MOTOR_BUGGY,
            ItemShape.PISTOL,
            ItemShape.RIFLE,
            ItemShape.SHOTGUN,
            ItemShape.SNIPER,
            ItemShape.SWORD,
            ItemShape.AXE,
            ItemShape.HAMMER,
            ItemShape.SPEAR -> true
            else -> false
        }
    }

    fun submergedRatio(b: PhysicsBody): Float {
        if (!waterEnabled) return 0f
        val topY = b.y - b.scaledHalfH
        val bottomY = b.y + b.scaledHalfH
        val height = (bottomY - topY).coerceAtLeast(4f)
        return ((bottomY - waterSurfaceY) / height).coerceIn(0f, 1f)
    }

    private fun buoyancyFactor(b: PhysicsBody): Float {
        if (b.monkeyVariant == MonkeyVariant.ROBOT || b.itemId == "dummy_robot") return 0.55f
        if (b.monkeyVariant == MonkeyVariant.SKELETON) return 0.85f
        if (b.isLiving) return 1.38f
        return when (b.shape) {
            ItemShape.WOOD_CRATE, ItemShape.CHAIR, ItemShape.TABLE, ItemShape.TIRE, ItemShape.TORCH, ItemShape.BAT -> 1.65f
            ItemShape.OIL_BARREL -> 1.25f
            ItemShape.CONCRETE_BLOCK, ItemShape.METAL_CRATE -> 0.42f
            ItemShape.BATTERY, ItemShape.MONITOR, ItemShape.TESLA_COIL, ItemShape.THRUSTER, ItemShape.LASER -> 0.62f
            else -> 0.72f
        }
    }

    private fun updateEnvironmentSystems(dt: Float, bodyMap: Map<Int, PhysicsBody>) {
        if (electricArcs.isNotEmpty()) {
            val ait = electricArcs.iterator()
            while (ait.hasNext()) {
                val arc = ait.next()
                arc.life -= dt
                if (arc.life <= 0f) ait.remove()
            }
        }
        if (electrifiedWaterTimer > 0f) {
            electrifiedWaterTimer = (electrifiedWaterTimer - dt).coerceAtLeast(0f)
        }

        val toDetonate = mutableListOf<PhysicsBody>()
        val ignitions = mutableListOf<PhysicsBody>()
        val shocks = mutableListOf<PhysicsBody>()

        // Active Tesla coils & water electrification detection
        for (b in bodies) {
            if (b.shape == ItemShape.TESLA_COIL && b.isActivated && !b.isBroken) {
                var arcCount = 0
                for (other in bodies) {
                    if (other.id == b.id) continue
                    if (!isConductive(other)) continue
                    val dist = hypotDist(other.x - b.x, other.y - b.y)
                    if (dist <= 280f) {
                        shocks.add(other)
                        if (arcCount < 2 && electricArcs.size < 45 && Random.nextFloat() < 0.6f) {
                            electricArcs.add(ElectricArc(b.x, b.y - b.scaledHalfH * 0.7f, other.x, other.y, 0.12f))
                            emitSound(SoundEvent.ELECTRIC_ZAP)
                            arcCount++
                        }
                    }
                }
            }

            if (waterEnabled && submergedRatio(b) > 0.12f) {
                if ((b.shape == ItemShape.BATTERY || b.shape == ItemShape.TESLA_COIL) && b.isActivated && !b.isBroken) {
                    electrifiedWaterTimer = 0.25f
                } else if (b.shockTimer > 0.05f && isConductive(b)) {
                    electrifiedWaterTimer = 0.2f
                }
            }
        }

        if (waterEnabled && electrifiedWaterTimer > 0f) {
            for (b in bodies) {
                if (submergedRatio(b) > 0.1f && isConductive(b)) {
                    b.shockTimer = max(b.shockTimer, 0.22f)
                }
            }
        }

        for (s in shocks) {
            shockBody(s)
        }

        for (b in bodies) {
            // Water extinguishing, splash & underwater bubbles
            val sub = submergedRatio(b)
            if (waterEnabled && sub > 0.02f) {
                if (b.vy > 280f && sub < 0.45f) {
                    emitSound(SoundEvent.SPLASH)
                    repeat(3) {
                        if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                        snapParticles.add(SnapParticle(b.x + (Random.nextFloat() - 0.5f) * b.scaledHalfW, waterSurfaceY, (Random.nextFloat() - 0.5f) * 140f, -110f - Random.nextFloat() * 90f, 3.0f, 0.35f, 0.35f, 0xFF7AE7FFL))
                    }
                }
                if (sub > 0.45f && Random.nextFloat() < 0.08f) {
                    if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                    snapParticles.add(SnapParticle(b.x + (Random.nextFloat() - 0.5f) * b.scaledHalfW, b.y, (Random.nextFloat() - 0.5f) * 20f, -85f, 2.6f, 0.45f, 0.45f, 0xFFBDEEFFL))
                }
            }
            if (sub > 0.18f && b.isBurning) {
                b.isBurning = false
                b.burnTimer = 0f
                if (b.shape == ItemShape.TORCH) b.isActivated = false
                emitSound(SoundEvent.SPLASH)
                repeat(2) {
                    if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                    snapParticles.add(SnapParticle(b.x, b.y - 6f, (Random.nextFloat() - 0.5f) * 50f, -70f - Random.nextFloat() * 50f, 3.2f, 0.35f, 0.35f, 0xFFDDEEFFL))
                }
            }

            // Fire simulation & propagation
            if (b.isBurning) {
                b.burnTimer += dt
                if (b.shape != ItemShape.TORCH) {
                    b.charAmount = (b.charAmount + dt * 0.16f).coerceAtMost(0.88f)
                    if (b.isLiving) {
                        if (b.shape == ItemShape.DUMMY_RAGDOLL) {
                            damageStructBody(b, 8.5f * dt, b.x, b.y)
                        } else {
                            b.health = (b.health - 9f * dt).coerceAtLeast(0f)
                            b.superficialDamage = (b.superficialDamage + 7f * dt).coerceAtMost(100f)
                            evaluateCharacterConsciousness(b.characterId)
                        }
                    }
                    if ((b.shape == ItemShape.EXPLOSIVE_BARREL || b.shape == ItemShape.TNT_BOX || b.shape == ItemShape.C4 || b.shape == ItemShape.GRENADE || b.shape == ItemShape.LANDMINE) && b.burnTimer > 1.15f) {
                        toDetonate.add(b)
                    } else if (b.shape == ItemShape.OIL_BARREL && b.burnTimer > 2.1f) {
                        toDetonate.add(b)
                    }
                }

                if (Random.nextFloat() < 0.72f) {
                    if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                    val flameColor = if (Random.nextFloat() < 0.65f) 0xFFFF6B35L else 0xFFFFD166L
                    val fx = if (b.shape == ItemShape.TORCH) b.x + cos(b.angle) * b.scaledHalfW * 0.85f else b.x + (Random.nextFloat() - 0.5f) * b.scaledHalfW
                    val fy = if (b.shape == ItemShape.TORCH) b.y + sin(b.angle) * b.scaledHalfW * 0.85f else b.y - b.scaledHalfH * 0.3f
                    snapParticles.add(SnapParticle(fx, fy, (Random.nextFloat() - 0.5f) * 45f, -90f - Random.nextFloat() * 90f, 3.6f, 0.28f, 0.28f, flameColor))
                }

                if (b.burnTimer > 0.12f) {
                    for (other in bodies) {
                        if (other.id == b.id || other.isBurning || !isFlammable(other)) continue
                        if (hypotDist(other.x - b.x, other.y - b.y) <= 88f) {
                            ignitions.add(other)
                        }
                    }
                }
            }

            // Electric shock convulsions, damage & conduction
            if (b.shockTimer > 0f) {
                b.shockTimer = (b.shockTimer - dt).coerceAtLeast(0f)
                if (!b.isFrozen) {
                    b.vx += (Random.nextFloat() - 0.5f) * 2800f * dt
                    b.vy -= 420f * dt
                    b.angularVel += (Random.nextFloat() - 0.5f) * 24f * dt
                }
                if (Random.nextFloat() < 0.45f) {
                    if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                    snapParticles.add(SnapParticle(b.x, b.y, (Random.nextFloat() - 0.5f) * 140f, (Random.nextFloat() - 0.5f) * 140f, 2.2f, 0.16f, 0.16f, 0xFF7AE7FFL))
                }
                if (b.isLiving) {
                    if (b.shape == ItemShape.DUMMY_RAGDOLL) {
                        if (b.itemId == "dummy_robot") damageStructBody(b, 20f * dt, b.x, b.y)
                    } else {
                        val shockDmg = if (b.monkeyVariant == MonkeyVariant.ROBOT) 22f else 11f
                        b.health = (b.health - shockDmg * dt).coerceAtLeast(0f)
                        if (b.role == BodyRole.HEAD && b.health > 0f) {
                            b.expression = MonkeyExpression.PAIN
                            b.expressionTimer = 0.6f
                        }
                        evaluateCharacterConsciousness(b.characterId)
                    }
                }
                for (j in joints) {
                    if (j.kind == JointKind.CHAIN || j.kind == JointKind.WELD || j.kind == JointKind.SKELETAL) {
                        val otherId = when (b.id) {
                            j.bodyAId -> j.bodyBId
                            j.bodyBId -> j.bodyAId
                            else -> null
                        }
                        val other = otherId?.let { bodyMap[it] }
                        if (other != null && other.shockTimer < 0.08f && isConductive(other)) {
                            other.shockTimer = 0.25f
                        }
                    }
                }
            }
        }

        for (ign in ignitions) {
            igniteBody(ign)
        }
        for (exp in toDetonate) {
            detonateBody(exp)
        }
    }

    private fun updateProjectiles(dt: Float) {
        if (projectiles.isEmpty()) return
        val it = projectiles.iterator()
        val toDetonate = mutableListOf<PhysicsBody>()
        val brokenJoints = mutableListOf<PhysicsJoint>()

        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) {
                it.remove()
                continue
            }
            p.prevX = p.x
            p.prevY = p.y
            p.vy += gravity * 0.12f * dt
            val steps = 3
            var hit = false
            for (st in 1..steps) {
                val frac = st.toFloat() / steps
                val sx = p.prevX + (p.vx * dt) * frac
                val sy = p.prevY + (p.vy * dt) * frac
                if (sx <= LEFT_WALL_X || sx >= RIGHT_WALL_X || sy <= CEILING_Y || sy >= FLOOR_Y) {
                    p.x = sx.coerceIn(LEFT_WALL_X, RIGHT_WALL_X)
                    p.y = sy.coerceIn(CEILING_Y, FLOOR_Y)
                    repeat(3) {
                        if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                        snapParticles.add(SnapParticle(p.x, p.y, (Random.nextFloat() - 0.5f) * 140f, -60f - Random.nextFloat() * 80f, 2f, 0.2f, 0.2f, 0xFFFFD166))
                    }
                    hit = true
                    break
                }
                val target = hitTest(sx, sy, pad = 2f)
                if (target != null && target.id != p.sourceBodyId) {
                    p.x = sx
                    p.y = sy
                    val spd = sqrt(p.vx * p.vx + p.vy * p.vy).coerceAtLeast(1f)
                    val nx = p.vx / spd
                    val ny = p.vy / spd
                    if (!target.isFrozen) {
                        target.vx += nx * p.impulse * target.invMass
                        target.vy += ny * p.impulse * target.invMass
                    }
                    if (target.shape == ItemShape.EXPLOSIVE_BARREL || target.shape == ItemShape.TNT_BOX || target.shape == ItemShape.C4 || target.shape == ItemShape.GRENADE || target.shape == ItemShape.LANDMINE) {
                        toDetonate.add(target)
                    } else if (target.isLiving) {
                        applyRegionDamage(target, p.damage, isSharp = true, sx, sy)
                        if (p.damage >= 70f) target.isFractured = true
                        if (p.damage >= 50f) {
                            for (j in joints) {
                                if (j.kind == JointKind.SKELETAL && j !in brokenJoints && (j.bodyAId == target.id || j.bodyBId == target.id)) {
                                    brokenJoints.add(j)
                                    break
                                }
                            }
                        }
                    } else {
                        damageStructBody(target, p.damage, sx, sy)
                    }
                    repeat(4) {
                        if (snapParticles.size >= MAX_PARTICLES) snapParticles.removeAt(0)
                        snapParticles.add(SnapParticle(sx, sy, -nx * 90f + (Random.nextFloat() - 0.5f) * 120f, -ny * 90f - 40f, 2.2f, 0.22f, 0.22f, 0xFFFFD166))
                    }
                    hit = true
                    break
                }
            }
            if (hit) {
                it.remove()
            } else {
                p.x = p.prevX + p.vx * dt
                p.y = p.prevY + p.vy * dt
            }
        }

        if (brokenJoints.isNotEmpty()) {
            val bodyMap = bodies.associateBy { it.id }
            for (bj in brokenJoints) detachJoint(bj, bodyMap)
        }
        for (exp in toDetonate) {
            detonateBody(exp)
        }
    }

    private fun hypotDist(dx: Float, dy: Float): Float = sqrt(dx * dx + dy * dy)

    private fun collectConnectedComponent(startId: Int): Set<Int> {
        val visited = HashSet<Int>()
        val queue = ArrayDeque<Int>()
        visited.add(startId)
        queue.addLast(startId)
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            for (j in joints) {
                if (j.kind != JointKind.SKELETAL) continue
                val next = when (curr) {
                    j.bodyAId -> j.bodyBId
                    j.bodyBId -> j.bodyAId
                    else -> null
                }
                if (next != null && visited.add(next)) {
                    queue.addLast(next)
                }
            }
        }
        return visited
    }

    private fun spawnSnapParticles(wx: Float, wy: Float, variant: MonkeyVariant) {
        val color = when (variant) {
            MonkeyVariant.ROBOT -> 0xFF4CC9F0L
            MonkeyVariant.SKELETON -> 0xFFE3DED1L
            MonkeyVariant.ZOMBIE -> 0xFF5C7032L
            else -> 0xFFB82929L
        }
        repeat(8) {
            if (snapParticles.size >= MAX_PARTICLES) {
                snapParticles.removeAt(0)
            }
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 70f + Random.nextFloat() * 190f
            snapParticles.add(
                SnapParticle(
                    x = wx,
                    y = wy,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - 60f,
                    radius = 2.5f + Random.nextFloat() * 3.5f,
                    life = 0.45f + Random.nextFloat() * 0.45f,
                    maxLife = 0.9f,
                    color = color
                )
            )
        }
    }

    private fun getEffectiveExtents(b: PhysicsBody): Pair<Float, Float> {
        return if (b.isCircle) {
            b.scaledHalfW to b.scaledHalfW
        } else {
            val c = abs(cos(b.angle))
            val s = abs(sin(b.angle))
            val hw = b.scaledHalfW
            val hh = b.scaledHalfH
            (hw * c + hh * s) to (hw * s + hh * c)
        }
    }

    private fun solveWorldBounds(b: PhysicsBody, extX: Float, extY: Float) {

        if (b.y + extY > FLOOR_Y) {
            val impact = b.vy
            b.y = FLOOR_Y - extY
            if (impact > 420f) {
                emitSound(SoundEvent.IMPACT)
                if (b.isLiving) {
                    if (impact > 640f) {
                        applyRegionDamage(b, (impact - 520f) * 0.08f, isSharp = false, b.x, FLOOR_Y)
                    } else if (b.role == BodyRole.HEAD && b.health > 0f) {
                        b.expression = MonkeyExpression.SURPRISED
                        b.expressionTimer = 1.2f
                    }
                }
            }
            if (b.vy > 0f) {
                b.vy = -b.vy * b.restitution
                if (abs(b.vy) < 18f) b.vy = 0f
            }
            b.vx *= (1f - b.friction * 0.16f).coerceIn(0.6f, 0.99f)
            if (b.isCircle) {
                b.angularVel = b.vx / max(10f, b.scaledHalfW)
            } else {
                val nearestRightAngle = round(b.angle / (PI.toFloat() / 2f)) * (PI.toFloat() / 2f)
                val tilt = normalizeAngle(nearestRightAngle - b.angle)
                b.angularVel += tilt * 0.45f
                b.angularVel *= 0.85f
            }
        }

        if (b.y - extY < CEILING_Y) {
            b.y = CEILING_Y + extY
            if (b.vy < 0f) b.vy = -b.vy * b.restitution
        }

        if (b.x - extX < LEFT_WALL_X) {
            b.x = LEFT_WALL_X + extX
            if (b.vx < 0f) b.vx = -b.vx * b.restitution
        }

        if (b.x + extX > RIGHT_WALL_X) {
            b.x = RIGHT_WALL_X - extX
            if (b.vx > 0f) b.vx = -b.vx * b.restitution
        }
    }

    private fun solveBodyCollision(
        a: PhysicsBody,
        b: PhysicsBody,
        aExtX: Float,
        aExtY: Float,
        bExtX: Float,
        bExtY: Float,
        brokenJoints: MutableList<PhysicsJoint>
    ) {
        val dx = b.x - a.x
        val dy = b.y - a.y

        if (a.isCircle && b.isCircle) {
            val rSum = a.scaledHalfW + b.scaledHalfW
            val distSq = dx * dx + dy * dy
            if (distSq >= rSum * rSum || distSq < 0.0001f) return
            val dist = sqrt(distSq)
            resolveCollision(a, b, dx / dist, dy / dist, rSum - dist, brokenJoints)
            return
        }

        val overlapX = aExtX + bExtX - abs(dx)
        if (overlapX <= 0f) return
        val overlapY = aExtY + bExtY - abs(dy)
        if (overlapY <= 0f) return

        val (nx, ny, penetration) = if (overlapX < overlapY) {
            Triple(if (dx >= 0f) 1f else -1f, 0f, overlapX)
        } else {
            Triple(0f, if (dy >= 0f) 1f else -1f, overlapY)
        }

        resolveCollision(a, b, nx, ny, penetration, brokenJoints)
    }

    private fun resolveCollision(
        a: PhysicsBody,
        b: PhysicsBody,
        nx: Float,
        ny: Float,
        penetration: Float,
        brokenJoints: MutableList<PhysicsJoint>
    ) {
        val totalInvMass = a.invMass + b.invMass
        if (totalInvMass <= 0f) return

        val corrMag = max(0f, penetration - 0.25f) * 0.72f / totalInvMass
        if (!a.isFrozen) {
            a.x -= nx * corrMag * a.invMass
            a.y -= ny * corrMag * a.invMass
        }
        if (!b.isFrozen) {
            b.x += nx * corrMag * b.invMass
            b.y += ny * corrMag * b.invMass
        }

        val rvx = b.vx - a.vx
        val rvy = b.vy - a.vy
        val velAlongNormal = rvx * nx + rvy * ny
        if (velAlongNormal > 0f) return

        val impactSpeed = -velAlongNormal
        val contactX = (a.x + b.x) * 0.5f
        val contactY = (a.y + b.y) * 0.5f

        val aIsBlade = a.shape == ItemShape.SWORD || a.shape == ItemShape.AXE || a.shape == ItemShape.SPEAR
        val bIsBlade = b.shape == ItemShape.SWORD || b.shape == ItemShape.AXE || b.shape == ItemShape.SPEAR
        val aIsBlunt = a.shape == ItemShape.BAT || a.shape == ItemShape.HAMMER
        val bIsBlunt = b.shape == ItemShape.BAT || b.shape == ItemShape.HAMMER

        // Explosive impacts & landmine triggers
        if ((a.shape == ItemShape.EXPLOSIVE_BARREL || a.shape == ItemShape.TNT_BOX) && impactSpeed > 520f && !a.isBroken) {
            detonateBody(a)
            return
        }
        if ((b.shape == ItemShape.EXPLOSIVE_BARREL || b.shape == ItemShape.TNT_BOX) && impactSpeed > 520f && !b.isBroken) {
            detonateBody(b)
            return
        }
        if (a.shape == ItemShape.LANDMINE && a.isActivated && impactSpeed > 40f && !a.isBroken) {
            detonateBody(a)
            return
        }
        if (b.shape == ItemShape.LANDMINE && b.isActivated && impactSpeed > 40f && !b.isBroken) {
            detonateBody(b)
            return
        }

        // Destructible electronics & dummies
        if (impactSpeed > 440f) {
            emitSound(SoundEvent.IMPACT)
            if (a.shape == ItemShape.MONITOR || a.shape == ItemShape.DUMMY_RAGDOLL) {
                damageStructBody(a, (impactSpeed - 380f) * 0.08f, contactX, contactY)
            }
            if (b.shape == ItemShape.MONITOR || b.shape == ItemShape.DUMMY_RAGDOLL) {
                damageStructBody(b, (impactSpeed - 380f) * 0.08f, contactX, contactY)
            }
            if (a.isLiving && impactSpeed > 520f) {
                applyRegionDamage(a, (impactSpeed - 420f) * 0.08f, isSharp = bIsBlade, contactX, contactY)
            }
            if (b.isLiving && impactSpeed > 520f) {
                applyRegionDamage(b, (impactSpeed - 420f) * 0.08f, isSharp = aIsBlade, contactX, contactY)
            }
        } else if ((aIsBlade || bIsBlade) && impactSpeed > 210f) {
            val bladeDmg = if (a.shape == ItemShape.AXE || b.shape == ItemShape.AXE) 28f else 20f
            if (a.isLiving && bIsBlade) applyRegionDamage(a, bladeDmg, isSharp = true, contactX, contactY)
            if (b.isLiving && aIsBlade) applyRegionDamage(b, bladeDmg, isSharp = true, contactX, contactY)
        } else if ((aIsBlunt || bIsBlunt) && impactSpeed > 280f) {
            val bluntDmg = if (a.shape == ItemShape.HAMMER || b.shape == ItemShape.HAMMER) 52f else 32f
            if (a.isLiving && bIsBlunt) applyRegionDamage(a, bluntDmg, isSharp = false, contactX, contactY)
            if (b.isLiving && aIsBlunt) applyRegionDamage(b, bluntDmg, isSharp = false, contactX, contactY)
        }

        val breakSpeed = if (aIsBlade || bIsBlade || a.shape == ItemShape.HAMMER || b.shape == ItemShape.HAMMER) 620f else 1050f
        if (impactSpeed > breakSpeed) {
            for (j in joints) {
                if (j.kind == JointKind.SKELETAL && j !in brokenJoints &&
                    (j.bodyAId == a.id || j.bodyBId == a.id || j.bodyAId == b.id || j.bodyBId == b.id) &&
                    (impactSpeed > j.breakImpactThreshold || (breakSpeed < 700f && impactSpeed > 620f))
                ) {
                    brokenJoints.add(j)
                }
            }
        }

        // Coil spring launcher boost
        if (a.shape == ItemShape.SPRING_BLOCK && !b.isFrozen) {
            b.vy = min(b.vy, -540f)
        }
        if (b.shape == ItemShape.SPRING_BLOCK && !a.isFrozen) {
            a.vy = min(a.vy, -540f)
        }

        val e = min(a.restitution, b.restitution)
        val j = -(1f + e) * velAlongNormal / totalInvMass
        val impulseX = j * nx
        val impulseY = j * ny

        if (!a.isFrozen) {
            a.vx -= impulseX * a.invMass
            a.vy -= impulseY * a.invMass
        }
        if (!b.isFrozen) {
            b.vx += impulseX * b.invMass
            b.vy += impulseY * b.invMass
        }

        val tx = -ny
        val ty = nx
        val velTangent = rvx * tx + rvy * ty
        val mu = sqrt(a.friction * b.friction)
        val jt = (-velTangent / totalInvMass).coerceIn(-j * mu, j * mu)
        if (!a.isFrozen) {
            a.vx -= jt * tx * a.invMass
            a.vy -= jt * ty * a.invMass
            a.angularVel -= jt * 0.012f * a.invMass
        }
        if (!b.isFrozen) {
            b.vx += jt * tx * b.invMass
            b.vy += jt * ty * b.invMass
            b.angularVel += jt * 0.012f * b.invMass
        }
    }

    fun hitTest(worldX: Float, worldY: Float, pad: Float = 16f): PhysicsBody? {
        for (i in bodies.indices.reversed()) {
            val b = bodies[i]
            val dx = worldX - b.x
            val dy = worldY - b.y
            if (b.isCircle) {
                val r = b.scaledHalfW + pad
                if (dx * dx + dy * dy <= r * r) return b
            } else {
                val c = cos(-b.angle)
                val s = sin(-b.angle)
                val lx = dx * c - dy * s
                val ly = dx * s + dy * c
                if (abs(lx) <= b.scaledHalfW + pad && abs(ly) <= b.scaledHalfH + pad) return b
            }
        }
        return null
    }

    fun startGrab(bodyId: Int, worldX: Float, worldY: Float) {
        val b = bodies.firstOrNull { it.id == bodyId } ?: return
        grabbedBodyId = bodyId
        val dx = worldX - b.x
        val dy = worldY - b.y
        val c = cos(-b.angle)
        val s = sin(-b.angle)
        grabLocalX = dx * c - dy * s
        grabLocalY = dx * s + dy * c
        grabTargetX = worldX
        grabTargetY = worldY
        bodies.filter { it.characterId == b.characterId && it.role == BodyRole.HEAD && it.health > 0f }.forEach {
            it.expression = MonkeyExpression.SURPRISED
            it.expressionTimer = 0.8f
        }
    }

    fun moveGrab(worldX: Float, worldY: Float) {
        grabTargetX = worldX.coerceIn(LEFT_WALL_X, RIGHT_WALL_X)
        grabTargetY = worldY.coerceIn(CEILING_Y, FLOOR_Y)
    }

    fun endGrab() {
        val releasedId = grabbedBodyId
        grabbedBodyId = null
        for (j in joints) j.stressRatio = 0f
        if (releasedId != null) {
            tryReattachOrgan(releasedId)
        }
    }

    fun moveFrozenBodies(ids: Set<Int>, dx: Float, dy: Float) {
        for (b in bodies) {
            if (b.id in ids) {
                b.x = (b.x + dx).coerceIn(LEFT_WALL_X + b.scaledHalfW, RIGHT_WALL_X - b.scaledHalfW)
                b.y = (b.y + dy).coerceIn(CEILING_Y + b.scaledHalfH, FLOOR_Y - b.scaledHalfH)
            }
        }
    }

    fun toggleFreeze(ids: Set<Int>) {
        if (ids.isEmpty()) return
        saveUndoSnapshot()
        val targets = bodies.filter { it.id in ids }
        val shouldFreeze = targets.any { !it.isFrozen }
        targets.forEach {
            it.isFrozen = shouldFreeze
            if (shouldFreeze) {
                it.vx = 0f
                it.vy = 0f
                it.angularVel = 0f
            }
        }
    }

    fun rotateBodies(ids: Set<Int>, deltaRad: Float) {
        if (ids.isEmpty()) return
        for (b in bodies) {
            if (b.id in ids) {
                b.angle = normalizeAngle(b.angle + deltaRad)
                b.angularVel = 0f
            }
        }
    }

    fun resizeBodies(ids: Set<Int>, factor: Float) {
        if (ids.isEmpty()) return
        for (b in bodies) {
            if (b.id in ids) {
                b.scale = (b.scale * factor).coerceIn(0.45f, 2.8f)
            }
        }
    }

    fun connectBodies(bodyAId: Int, bodyBId: Int, kind: JointKind) {
        if (bodyAId == bodyBId) return
        val a = bodies.firstOrNull { it.id == bodyAId } ?: return
        val b = bodies.firstOrNull { it.id == bodyBId } ?: return
        saveUndoSnapshot()
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(10f)
        val stiffness = when (kind) {
            JointKind.ROPE -> 0.85f
            JointKind.CHAIN -> 0.94f
            JointKind.WELD -> 0.98f
            JointKind.SKELETAL -> 0.9f
        }
        joints.add(
            PhysicsJoint(
                id = nextJointId++,
                bodyAId = a.id,
                bodyBId = b.id,
                localAx = 0f,
                localAy = 0f,
                localBx = 0f,
                localBy = 0f,
                restLength = dist,
                stiffness = stiffness,
                kind = kind,
                isMaxOnly = (kind == JointKind.ROPE)
            )
        )
    }

    fun duplicateBodies(ids: Set<Int>): Set<Int> {
        if (ids.isEmpty() || bodies.size >= MAX_BODIES) return emptySet()
        saveUndoSnapshot()
        val sourceBodies = bodies.filter { it.id in ids }
        val idMap = mutableMapOf<Int, Int>()
        val groupMap = mutableMapOf<Int, Int>()
        val created = mutableSetOf<Int>()

        for (src in sourceBodies) {
            if (bodies.size >= MAX_BODIES) break
            val newId = nextBodyId++
            val newGroup = groupMap.getOrPut(src.groupId) { nextGroupId++ }
            idMap[src.id] = newId
            val copy = src.copy(
                id = newId,
                groupId = newGroup,
                characterId = newGroup,
                x = (src.x + 70f).coerceAtMost(RIGHT_WALL_X - 60f),
                y = (src.y - 40f).coerceAtLeast(CEILING_Y + 60f),
                vx = 0f,
                vy = 0f,
                angularVel = 0f,
                organs = src.organs.map { it.copy() }.toMutableList(),
                surfaceStains = src.surfaceStains.map { it.copy() }.toMutableList(),
                stumpMarks = src.stumpMarks.toMutableList()
            )
            bodies.add(copy)
            created.add(newId)
        }

        val newJoints = mutableListOf<PhysicsJoint>()
        for (j in joints) {
            val na = idMap[j.bodyAId]
            val nb = idMap[j.bodyBId]
            if (na != null && nb != null) {
                newJoints.add(j.copy(id = nextJointId++, bodyAId = na, bodyBId = nb))
            }
        }
        joints.addAll(newJoints)
        return created
    }

    fun deleteBodies(ids: Set<Int>) {
        if (ids.isEmpty()) return
        saveUndoSnapshot()
        bodies.removeAll { it.id in ids }
        joints.removeAll { it.bodyAId in ids || it.bodyBId in ids }
        tissueStrands.removeAll { it.bodyAId in ids || it.bodyBId in ids }
        if (grabbedBodyId in ids) grabbedBodyId = null
    }

    fun clearEverything() {
        if (bodies.isEmpty() && joints.isEmpty() && worldStains.isEmpty() && projectiles.isEmpty() && electricArcs.isEmpty()) return
        saveUndoSnapshot()
        bodies.clear()
        joints.clear()
        tissueStrands.clear()
        bloodParticles.clear()
        worldStains.clear()
        snapParticles.clear()
        projectiles.clear()
        explosionFlashes.clear()
        laserBeams.clear()
        electricArcs.clear()
        electrifiedWaterTimer = 0f
        grabbedBodyId = null
    }

    fun clearLiving() {
        val livingIds = bodies.filter { it.isLiving }.map { it.id }.toSet()
        if (livingIds.isEmpty()) return
        deleteBodies(livingIds)
    }

    fun restoreFromPersistence(
        loadedBodies: List<PhysicsBody>,
        loadedJoints: List<PhysicsJoint>,
        loadedStrands: List<TissueStrand>,
        loadedWaterEnabled: Boolean,
        loadedWaterSurfaceY: Float,
        loadedGravity: Float,
        nextIds: IntArray
    ) {
        saveUndoSnapshot()
        bodies.clear()
        bodies.addAll(loadedBodies)
        joints.clear()
        joints.addAll(loadedJoints)
        tissueStrands.clear()
        tissueStrands.addAll(loadedStrands)
        bloodParticles.clear()
        worldStains.clear()
        snapParticles.clear()
        projectiles.clear()
        explosionFlashes.clear()
        laserBeams.clear()
        electricArcs.clear()
        waterEnabled = loadedWaterEnabled
        waterSurfaceY = loadedWaterSurfaceY.coerceIn(CEILING_Y + 120f, FLOOR_Y - 40f)
        gravity = loadedGravity
        electrifiedWaterTimer = 0f
        grabbedBodyId = null
        nextBodyId = nextIds[0]
        nextJointId = nextIds[1]
        nextGroupId = nextIds[2]
        nextStrandId = nextIds[3]
    }

    fun getBodiesInGroup(groupId: Int): Set<Int> {
        return bodies.filter { it.groupId == groupId }.map { it.id }.toSet()
    }

    fun getBodyInspection(bodyId: Int): BodyInspectionInfo? {
        val b = bodies.firstOrNull { it.id == bodyId } ?: return null
        val intact = b.organs.filter { !it.removed }.joinToString(",") { it.type.label.take(3) }
        return BodyInspectionInfo(
            label = b.label,
            mass = b.mass,
            speed = sqrt(b.vx * b.vx + b.vy * b.vy),
            angleDeg = (b.angle * 180f / PI.toFloat()),
            isFrozen = b.isFrozen,
            scale = b.scale,
            health = b.health,
            posX = b.x,
            posY = b.y,
            expression = if (b.role == BodyRole.HEAD) b.expression.name else "",
            isDetached = b.isDetached,
            superficialDamage = b.superficialDamage,
            internalDamage = b.internalDamage,
            isFractured = b.isFractured,
            bleedRate = b.bleedRate,
            intactOrgans = intact
        )
    }

    private fun normalizeAngle(a: Float): Float {
        var r = a % (2f * PI.toFloat())
        if (r > PI.toFloat()) r -= 2f * PI.toFloat()
        if (r < -PI.toFloat()) r += 2f * PI.toFloat()
        return r
    }
}
