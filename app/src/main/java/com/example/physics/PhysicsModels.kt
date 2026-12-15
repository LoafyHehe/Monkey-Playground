package com.example.physics

import com.example.model.ItemShape
import com.example.model.MonkeyVariant

enum class BodyRole {
    PROP,
    HEAD,
    JAW,
    EAR,
    TORSO,
    CHEST,
    ABDOMEN,
    UPPER_ARM,
    LOWER_ARM,
    UPPER_LEG,
    LOWER_LEG,
    TAIL,
    WHEEL,
    ORGAN
}

enum class OrganType(val label: String) {
    BRAIN("BRAIN"),
    EYE_L("LEFT EYE"),
    EYE_R("RIGHT EYE"),
    HEART("HEART"),
    LUNGS("LUNGS"),
    STOMACH("STOMACH"),
    INTESTINES("INTESTINES"),
    LIVER("LIVER"),
    KIDNEYS("KIDNEYS")
}

enum class MonkeyExpression {
    NEUTRAL,
    HAPPY,
    SAD,
    ANGRY,
    SCARED,
    SURPRISED,
    PAIN,
    UNCONSCIOUS,
    DEAD
}

enum class JointKind {
    SKELETAL,
    ROPE,
    CHAIN,
    WELD
}

enum class SandboxTool(val label: String) {
    GRAB("GRAB"),
    SELECT("SELECT"),
    ACTIVATE("ACTIVATE"),
    IGNITE("IGNITE"),
    SHOCK("SHOCK"),
    KNIFE("KNIFE"),
    SYRINGE("SYRINGE"),
    HEAL("HEAL"),
    FREEZE("FREEZE"),
    ROPE("ROPE"),
    CHAIN("CHAIN"),
    WELD("WELD"),
    RESIZE("RESIZE"),
    ROTATE("ROTATE"),
    CLONE("CLONE"),
    INSPECT("INSPECT"),
    DELETE("DELETE")
}

enum class BloodIntensity(val label: String, val multiplier: Float) {
    LOW("LOW", 0.45f),
    NORMAL("NORMAL", 1.0f),
    HIGH("HIGH", 1.8f)
}

data class StumpMark(
    val localX: Float,
    val localY: Float
)

data class BodyStain(
    val localX: Float,
    val localY: Float,
    var radius: Float,
    val color: Long,
    var alpha: Float = 0.85f
)

data class InternalOrgan(
    val type: OrganType,
    val localX: Float,
    val localY: Float,
    val radius: Float,
    var health: Float = 100f,
    var exposed: Boolean = false,
    var removed: Boolean = false
)

data class TissueStrand(
    val id: Int,
    val bodyAId: Int,
    val bodyBId: Int,
    val localAx: Float,
    val localAy: Float,
    val localBx: Float,
    val localBy: Float,
    val restLength: Float,
    val maxLength: Float,
    val baseThickness: Float,
    val color: Long,
    var midX: Float,
    var midY: Float,
    var midVx: Float = 0f,
    var midVy: Float = 0f
)

data class BloodParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var life: Float,
    var maxLife: Float,
    var color: Long,
    var isSpray: Boolean = false
)

data class WorldStain(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val color: Long,
    var alpha: Float = 0.88f,
    val isWall: Boolean = false
)

data class SnapParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var life: Float,
    var maxLife: Float,
    var color: Long
)

data class Projectile(
    val id: Int,
    val sourceBodyId: Int,
    var x: Float,
    var y: Float,
    var prevX: Float,
    var prevY: Float,
    var vx: Float,
    var vy: Float,
    val damage: Float,
    val impulse: Float,
    var life: Float = 1.6f,
    val color: Long = 0xFFFFD166
)

data class ExplosionFlash(
    val x: Float,
    val y: Float,
    val maxRadius: Float,
    var life: Float,
    val maxLife: Float
)

data class LaserBeamSegment(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val color: Long
)

data class ElectricArc(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    var life: Float = 0.14f
)

enum class SoundEvent {
    GUNSHOT,
    SHOTGUN_BLAST,
    EXPLOSION,
    SLASH,
    IMPACT,
    ELECTRIC_ZAP,
    SPLASH,
    SPAWN,
    SNAP
}

data class PhysicsBody(
    val id: Int,
    var groupId: Int,
    val characterId: Int = groupId,
    val itemId: String,
    val label: String,
    val shape: ItemShape,
    val role: BodyRole,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var angle: Float = 0f,
    var angularVel: Float = 0f,
    var halfW: Float,
    var halfH: Float,
    val isCircle: Boolean = false,
    var mass: Float,
    var restitution: Float,
    var friction: Float,
    var isFrozen: Boolean = false,
    var scale: Float = 1f,
    val primaryColor: Long,
    val accentColor: Long,
    val isLiving: Boolean = false,
    val monkeyVariant: MonkeyVariant = MonkeyVariant.STANDARD,
    val isLeftSide: Boolean = false,
    var expression: MonkeyExpression = MonkeyExpression.NEUTRAL,
    var expressionTimer: Float = 0f,
    var lookTargetX: Float = 0f,
    var lookTargetY: Float = 0f,
    var health: Float = 100f,
    var superficialDamage: Float = 0f,
    var internalDamage: Float = 0f,
    var isFractured: Boolean = false,
    var woundOpenness: Float = 0f,
    var bleedRate: Float = 0f,
    var bleedAccumulator: Float = 0f,
    var isDetached: Boolean = false,
    var isActivated: Boolean = false,
    var fuseTimer: Float = -1f,
    var fireCooldown: Float = 0f,
    var muzzleFlashTimer: Float = 0f,
    var isBroken: Boolean = false,
    var isBurning: Boolean = false,
    var burnTimer: Float = 0f,
    var charAmount: Float = 0f,
    var shockTimer: Float = 0f,
    val organType: OrganType? = null,
    val organs: MutableList<InternalOrgan> = mutableListOf(),
    val surfaceStains: MutableList<BodyStain> = mutableListOf(),
    val stumpMarks: MutableList<StumpMark> = mutableListOf()
) {
    val invMass: Float
        get() = if (isFrozen || mass <= 0f) 0f else 1f / mass

    val inertia: Float
        get() = if (isCircle) {
            0.5f * mass * (halfW * scale) * (halfW * scale)
        } else {
            val w = halfW * 2f * scale
            val h = halfH * 2f * scale
            (1f / 12f) * mass * (w * w + h * h)
        }

    val invInertia: Float
        get() = if (isFrozen || inertia <= 0f) 0f else 1f / inertia

    val scaledHalfW: Float get() = halfW * scale
    val scaledHalfH: Float get() = halfH * scale
}

data class PhysicsJoint(
    val id: Int,
    val bodyAId: Int,
    val bodyBId: Int,
    val localAx: Float,
    val localAy: Float,
    val localBx: Float,
    val localBy: Float,
    val restLength: Float,
    val stiffness: Float,
    val kind: JointKind,
    val minAngleDiff: Float? = null,
    val maxAngleDiff: Float? = null,
    val isMaxOnly: Boolean = false,
    val breakStretchThreshold: Float = Float.POSITIVE_INFINITY,
    val breakImpactThreshold: Float = Float.POSITIVE_INFINITY,
    var stressRatio: Float = 0f
)

data class SandboxSnapshot(
    val bodies: List<PhysicsBody>,
    val joints: List<PhysicsJoint>,
    val tissueStrands: List<TissueStrand>,
    val nextBodyId: Int,
    val nextJointId: Int,
    val nextGroupId: Int,
    val nextStrandId: Int
)

data class BodyInspectionInfo(
    val label: String,
    val mass: Float,
    val speed: Float,
    val angleDeg: Float,
    val isFrozen: Boolean,
    val scale: Float,
    val health: Float,
    val posX: Float,
    val posY: Float,
    val expression: String = "",
    val isDetached: Boolean = false,
    val superficialDamage: Float = 0f,
    val internalDamage: Float = 0f,
    val isFractured: Boolean = false,
    val bleedRate: Float = 0f,
    val intactOrgans: String = ""
)
