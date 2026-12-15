package com.example

import com.example.model.GameCatalog
import com.example.physics.BodyRole
import com.example.physics.JointKind
import com.example.physics.MonkeyExpression
import com.example.physics.PhysicsWorld
import com.example.physics.SoundEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun spawnMonkeyAndSimulateGravity() {
        val world = PhysicsWorld()
        val monkey = GameCatalog.items.first { it.id == "monkey_basic" }
        val ids = world.spawnItem(monkey, 1000f, 400f)
        assertEquals(15, ids.size)
        assertEquals(14, world.joints.size)

        val initialY = world.bodies.first().y
        repeat(20) {
            world.step(0.016f, 1f, 1000f, 400f)
        }
        assertTrue(world.bodies.first().y > initialY)
    }

    @Test
    fun pullingArmBreaksJointAndDetachesLimb() {
        val world = PhysicsWorld()
        val monkey = GameCatalog.items.first { it.id == "monkey_basic" }
        world.spawnItem(monkey, 1000f, 600f)

        val chest = world.bodies.first { it.role == BodyRole.CHEST }
        val head = world.bodies.first { it.role == BodyRole.HEAD }
        val lLowerArm = world.bodies.first { it.role == BodyRole.LOWER_ARM && it.isLeftSide }
        val originalGroup = chest.groupId

        // Pin chest in place and yank left hand sharply away
        world.toggleFreeze(setOf(chest.id))
        world.startGrab(lLowerArm.id, lLowerArm.x, lLowerArm.y)
        world.moveGrab(lLowerArm.x - 420f, lLowerArm.y - 260f)

        repeat(45) {
            world.step(0.016f, 1f, lLowerArm.x, lLowerArm.y)
        }

        assertTrue(lLowerArm.isDetached)
        assertNotEquals(originalGroup, lLowerArm.groupId)
        assertTrue(world.joints.size < 14)
        assertTrue(lLowerArm.stumpMarks.isNotEmpty() || chest.stumpMarks.isNotEmpty())
        assertTrue(head.expression == MonkeyExpression.PAIN || head.expression == MonkeyExpression.SCARED)
    }

    @Test
    fun objectManipulationAndUndoRedo() {
        val world = PhysicsWorld()
        val crate = GameCatalog.items.first { it.id == "prop_wood_box" }
        val ids = world.spawnItem(crate, 900f, 500f).toSet()
        assertEquals(1, world.bodies.size)

        world.toggleFreeze(ids)
        assertTrue(world.bodies.first().isFrozen)

        val cloned = world.duplicateBodies(ids)
        assertEquals(2, world.bodies.size)

        world.connectBodies(ids.first(), cloned.first(), JointKind.ROPE)
        assertEquals(1, world.joints.size)

        assertTrue(world.undo())
        assertEquals(0, world.joints.size)

        assertTrue(world.redo())
        assertEquals(1, world.joints.size)

        world.clearEverything()
        assertFalse(world.bodies.isNotEmpty())
    }

    @Test
    fun tissueStrandsSpawnOnDetachAndSnapIndividually() {
        val world = PhysicsWorld()
        val monkey = GameCatalog.items.first { it.id == "monkey_basic" }
        world.spawnItem(monkey, 1000f, 600f)

        val chest = world.bodies.first { it.role == BodyRole.CHEST }
        val upperArm = world.bodies.first { it.role == BodyRole.UPPER_ARM && it.isLeftSide }
        val lowerArm = world.bodies.first { it.role == BodyRole.LOWER_ARM && it.isLeftSide }
        val shoulderJoint = world.joints.first {
            (it.bodyAId == chest.id && it.bodyBId == upperArm.id) ||
                (it.bodyBId == chest.id && it.bodyAId == upperArm.id)
        }

        world.detachJoint(shoulderJoint)
        assertEquals(7, world.tissueStrands.size)

        // Pull arm past shorter strands (maxLen <= 102) while keeping longest strands (maxLen >= 134) intact
        world.toggleFreeze(setOf(chest.id, upperArm.id, lowerArm.id))
        upperArm.x = chest.x - 135f
        lowerArm.x = chest.x - 135f
        world.step(0.016f, 1f, chest.x, chest.y)
        val afterMidStretch = world.tissueStrands.size
        assertTrue("Expected 1..6 strands remaining, got $afterMidStretch", afterMidStretch in 1..6)

        // Pull far beyond longest strand maxLength -> all strands snap
        upperArm.x = chest.x - 600f
        lowerArm.x = chest.x - 600f
        world.step(0.016f, 1f, chest.x, chest.y)
        assertTrue(world.tissueStrands.isEmpty())
    }

    @Test
    fun slashDamageBloodStainsAndHealCycle() {
        val world = PhysicsWorld()
        val monkey = GameCatalog.items.first { it.id == "monkey_basic" }
        world.spawnItem(monkey, 1000f, 600f)

        val chest = world.bodies.first { it.role == BodyRole.CHEST }
        world.slashAt(chest.x, chest.y)
        world.slashAt(chest.x, chest.y)

        assertTrue(chest.superficialDamage > 0f)
        assertTrue(chest.internalDamage > 0f)
        assertTrue(chest.woundOpenness > 0.4f)
        assertTrue(chest.bleedRate > 0f)
        assertTrue(chest.organs.any { it.exposed })
        assertTrue(world.bloodParticles.isNotEmpty())

        // Step until blood hits floor/bodies and creates persistent stains
        repeat(45) {
            world.step(0.016f, 1f, chest.x, chest.y)
        }
        assertTrue(world.worldStains.isNotEmpty() || world.bodies.any { it.surfaceStains.isNotEmpty() })

        world.healAt(chest.x, chest.y)
        assertEquals(0f, chest.bleedRate, 0.01f)
        assertEquals(0f, chest.woundOpenness, 0.01f)

        world.cleanBlood()
        assertTrue(world.bloodParticles.isEmpty())
        assertTrue(world.worldStains.isEmpty())
        assertTrue(world.bodies.all { it.surfaceStains.isEmpty() })
    }

    @Test
    fun extractAndReattachExposedOrgan() {
        val world = PhysicsWorld()
        val monkey = GameCatalog.items.first { it.id == "monkey_basic" }
        world.spawnItem(monkey, 1000f, 600f)

        val chest = world.bodies.first { it.role == BodyRole.CHEST }
        // Expose chest organs via slashes
        world.slashAt(chest.x, chest.y)
        world.slashAt(chest.x, chest.y)
        val heart = chest.organs.first { it.exposed && !it.removed }

        val targetX = chest.x + heart.localX * chest.scale
        val targetY = chest.y + heart.localY * chest.scale
        val extracted = world.tryExtractOrgan(chest.id, targetX, targetY)
        assertTrue(extracted != null)
        assertEquals(BodyRole.ORGAN, extracted!!.role)
        assertTrue(heart.removed)

        // Move extracted organ next to chest and reattach
        extracted.x = chest.x
        extracted.y = chest.y
        assertTrue(world.tryReattachOrgan(extracted.id))
        assertFalse(heart.removed)
    }

    @Test
    fun firearmsShootAndDamageTargets() {
        val world = PhysicsWorld()
        val pistolItem = GameCatalog.items.first { it.id == "weapon_pistol" }
        val monkeyItem = GameCatalog.items.first { it.id == "monkey_basic" }

        val gunIds = world.spawnItem(pistolItem, 800f, 600f)
        world.spawnItem(monkeyItem, 960f, 600f)

        val gun = world.bodies.first { it.id == gunIds.first() }
        val chest = world.bodies.first { it.role == BodyRole.CHEST }
        val monkeyParts = world.bodies.filter { it.characterId == chest.characterId }
        world.toggleFreeze(setOf(gun.id) + monkeyParts.map { it.id })
        gun.y = chest.y + 2f

        world.fireWeapon(gun)
        assertEquals(1, world.projectiles.size)

        repeat(20) {
            world.step(0.016f, 1f, chest.x, chest.y)
        }
        assertTrue(monkeyParts.any { it.superficialDamage > 0f || it.health < 100f })
        assertTrue(world.bloodParticles.isNotEmpty())
    }

    @Test
    fun explosiveDetonationBlastsNearbyBodies() {
        val world = PhysicsWorld()
        val tntItem = GameCatalog.items.first { it.id == "exp_tnt" }
        val crateItem = GameCatalog.items.first { it.id == "prop_wood_box" }

        val tntId = world.spawnItem(tntItem, 1000f, 700f).first()
        val crateId = world.spawnItem(crateItem, 1120f, 700f).first()
        val crate = world.bodies.first { it.id == crateId }

        assertTrue(world.activateBodies(setOf(tntId)))
        assertFalse(world.bodies.any { it.id == tntId })
        assertTrue(world.explosionFlashes.isNotEmpty())
        assertTrue(crate.vx > 50f)
    }

    @Test
    fun thrusterBuggyLaserAndDestructibleDummy() {
        val world = PhysicsWorld()
        val thrusterItem = GameCatalog.items.first { it.id == "elec_thruster" }
        val buggyItem = GameCatalog.items.first { it.id == "veh_buggy" }
        val laserItem = GameCatalog.items.first { it.id == "elec_laser" }
        val dummyItem = GameCatalog.items.first { it.id == "dummy_robot" }

        val thrusterId = world.spawnItem(thrusterItem, 600f, 600f).first()
        val buggyIds = world.spawnItem(buggyItem, 600f, 900f)
        val laserId = world.spawnItem(laserItem, 1200f, 600f).first()
        val dummyIds = world.spawnItem(dummyItem, 1380f, 600f)

        val thruster = world.bodies.first { it.id == thrusterId }
        val buggyChassis = world.bodies.first { it.id == buggyIds.first() }
        val dummyTorso = world.bodies.first { it.id in dummyIds && it.role == BodyRole.CHEST }
        world.toggleFreeze(setOf(dummyTorso.id))

        world.activateBodies(setOf(thrusterId, buggyChassis.id, laserId))
        repeat(15) {
            world.step(0.016f, 1f, 1000f, 600f)
        }

        assertTrue(thruster.vx > 40f)
        assertTrue(buggyChassis.vx > 20f)
        assertTrue(world.laserBeams.isNotEmpty())
        assertTrue(dummyTorso.health < 100f)
        assertTrue(world.bloodParticles.isEmpty())
    }

    @Test
    fun waterBuoyancyExtinguishesFireAndElectrifies() {
        val world = PhysicsWorld()
        world.waterEnabled = true
        world.waterSurfaceY = PhysicsWorld.FLOOR_Y - 260f

        val crateItem = GameCatalog.items.first { it.id == "prop_wood_box" }
        val concreteItem = GameCatalog.items.first { it.id == "prop_concrete" }
        val batteryItem = GameCatalog.items.first { it.id == "elec_battery" }
        val monkeyItem = GameCatalog.items.first { it.id == "monkey_basic" }

        val crateId = world.spawnItem(crateItem, 700f, PhysicsWorld.FLOOR_Y - 120f).first()
        val concreteId = world.spawnItem(concreteItem, 920f, PhysicsWorld.FLOOR_Y - 220f).first()
        val batteryId = world.spawnItem(batteryItem, 1140f, PhysicsWorld.FLOOR_Y - 120f).first()
        val monkeyIds = world.spawnItem(monkeyItem, 1280f, PhysicsWorld.FLOOR_Y - 140f)

        val crate = world.bodies.first { it.id == crateId }
        val concrete = world.bodies.first { it.id == concreteId }
        val monkeyChest = world.bodies.first { it.id in monkeyIds && it.role == BodyRole.CHEST }

        crate.isBurning = true
        world.activateBodies(setOf(batteryId))

        repeat(80) {
            world.step(0.016f, 1f, 1000f, 600f)
        }

        // Water extinguishes burning wood crate and pushes wood up while concrete sinks
        assertFalse(crate.isBurning)
        assertTrue("Expected crate to float near surface (${world.waterSurfaceY}), got y=${crate.y}", crate.y < world.waterSurfaceY + crate.scaledHalfH)
        assertTrue(concrete.y > crate.y)
        assertTrue(world.electrifiedWaterTimer > 0f)
        assertTrue(monkeyChest.shockTimer > 0f)
    }

    @Test
    fun firePropagationAndTeslaCoilShock() {
        val world = PhysicsWorld()
        val torchItem = GameCatalog.items.first { it.id == "elec_torch" }
        val crateItem = GameCatalog.items.first { it.id == "prop_wood_box" }
        val tntItem = GameCatalog.items.first { it.id == "exp_tnt" }
        val teslaItem = GameCatalog.items.first { it.id == "elec_tesla" }
        val metalItem = GameCatalog.items.first { it.id == "prop_metal_box" }

        val torchId = world.spawnItem(torchItem, 800f, 900f).first()
        val crateId = world.spawnItem(crateItem, 855f, 900f).first()
        val tntId = world.spawnItem(tntItem, 910f, 900f).first()
        val teslaId = world.spawnItem(teslaItem, 1400f, 900f).first()
        val metalId = world.spawnItem(metalItem, 1520f, 900f).first()

        world.toggleFreeze(setOf(torchId, crateId, tntId, teslaId, metalId))
        world.activateBodies(setOf(torchId, teslaId))

        repeat(90) {
            world.step(0.016f, 1f, 1000f, 800f)
        }

        val crate = world.bodies.firstOrNull { it.id == crateId }
        val metal = world.bodies.first { it.id == metalId }
        assertTrue(crate == null || crate.isBurning || crate.charAmount > 0f)
        // TNT should have caught fire and detonated
        assertFalse(world.bodies.any { it.id == tntId })
        assertTrue(metal.shockTimer > 0f)
        assertTrue(world.electricArcs.isNotEmpty())
    }

    @Test
    fun persistenceRoundTripPreservesScene() {
        val world = PhysicsWorld()
        world.waterEnabled = true
        world.waterSurfaceY = PhysicsWorld.FLOOR_Y - 300f
        world.gravity = 490f

        val monkeyItem = GameCatalog.items.first { it.id == "monkey_basic" }
        val crateItem = GameCatalog.items.first { it.id == "prop_wood_box" }
        val monkeyIds = world.spawnItem(monkeyItem, 900f, 600f)
        val crateId = world.spawnItem(crateItem, 1100f, 650f).first()

        val chest = world.bodies.first { it.id in monkeyIds && it.role == BodyRole.CHEST }
        val crate = world.bodies.first { it.id == crateId }
        world.toggleFreeze(setOf(crateId))
        crate.charAmount = 0.55f
        crate.isBurning = true
        world.connectBodies(chest.id, crateId, JointKind.ROPE)

        val expectedBodies = world.bodies.size
        val expectedJoints = world.joints.size
        val serialized = com.example.physics.SandboxPersistence.serializeScene("industrial_lab", world)

        val restoredWorld = PhysicsWorld()
        val loadedWorldId = com.example.physics.SandboxPersistence.deserializeScene(serialized, restoredWorld)
        assertEquals("industrial_lab", loadedWorldId)
        assertTrue(restoredWorld.waterEnabled)
        assertEquals(world.waterSurfaceY, restoredWorld.waterSurfaceY, 0.01f)
        assertEquals(490f, restoredWorld.gravity, 0.01f)
        assertEquals(expectedBodies, restoredWorld.bodies.size)
        assertEquals(expectedJoints, restoredWorld.joints.size)

        val restoredCrate = restoredWorld.bodies.first { it.id == crateId }
        assertTrue(restoredCrate.isFrozen)
        assertTrue(restoredCrate.isBurning)
        assertEquals(0.55f, restoredCrate.charAmount, 0.01f)
    }

    @Test
    fun soundEventsEmitDrainAndCapSpam() {
        val world = PhysicsWorld()
        val pistol = GameCatalog.items.first { it.id == "weapon_pistol" }
        val tnt = GameCatalog.items.first { it.id == "exp_tnt" }

        val gunId = world.spawnItem(pistol, 600f, 600f).first()
        val spawnEvents = world.drainSoundEvents()
        assertTrue(SoundEvent.SPAWN in spawnEvents)
        assertTrue(world.drainSoundEvents().isEmpty())

        val gun = world.bodies.first { it.id == gunId }
        repeat(6) { world.fireWeapon(gun) }
        val gunEvents = world.drainSoundEvents()
        assertTrue(SoundEvent.GUNSHOT in gunEvents)
        assertTrue(gunEvents.count { it == SoundEvent.GUNSHOT } <= 2)

        val tntId = world.spawnItem(tnt, 900f, 600f).first()
        world.drainSoundEvents()
        world.activateBodies(setOf(tntId))
        assertTrue(SoundEvent.EXPLOSION in world.drainSoundEvents())
    }

    @Test
    fun rotatedBodyBroadphaseCollisionRemainsAccurate() {
        val world = PhysicsWorld()
        val crateItem = GameCatalog.items.first { it.id == "prop_wood_box" }
        val baseId = world.spawnItem(crateItem, 1000f, PhysicsWorld.FLOOR_Y - 140f).first()
        val topId = world.spawnItem(crateItem, 1000f, PhysicsWorld.FLOOR_Y - 260f).first()

        world.toggleFreeze(setOf(baseId))
        val base = world.bodies.first { it.id == baseId }
        val top = world.bodies.first { it.id == topId }
        base.angle = 0.78f
        top.angle = 0.78f

        repeat(45) {
            world.step(0.016f, 1f, 1000f, 800f)
        }

        // Top rotated crate must settle above the frozen rotated base rather than tunneling through
        assertTrue("Expected top crate (y=${top.y}) to rest above base (y=${base.y})", top.y < base.y - 20f)
    }
}
