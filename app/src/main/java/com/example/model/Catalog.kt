package com.example.model

enum class InventoryCategory(val title: String) {
    MONKEYS("MONKEYS"),
    DUMMIES("DUMMIES"),
    WEAPONS("WEAPONS"),
    PROPS("PROPS"),
    VEHICLES("VEHICLES"),
    ELECTRONICS("ELECTRONICS"),
    EXPLOSIVES("EXPLOSIVES"),
    MISC("MISC")
}

enum class ItemShape {
    MONKEY_RAGDOLL,
    DUMMY_RAGDOLL,
    WOOD_CRATE,
    METAL_CRATE,
    OIL_BARREL,
    EXPLOSIVE_BARREL,
    CONCRETE_BLOCK,
    TIRE,
    CHAIR,
    TABLE,
    PISTOL,
    RIFLE,
    SHOTGUN,
    SNIPER,
    BAT,
    HAMMER,
    SWORD,
    AXE,
    SPEAR,
    TNT_BOX,
    GRENADE,
    C4,
    LANDMINE,
    BATTERY,
    MONITOR,
    THRUSTER,
    LASER,
    TORCH,
    TESLA_COIL,
    UTILITY_CART,
    MOTOR_BUGGY,
    SPRING_BLOCK
}

enum class MonkeyVariant {
    STANDARD,
    SLEEPING,
    ROBOT,
    ZOMBIE,
    SKELETON
}

data class CatalogItem(
    val id: String,
    val name: String,
    val category: InventoryCategory,
    val subGroup: String,
    val shape: ItemShape,
    val width: Float,
    val height: Float,
    val mass: Float,
    val restitution: Float,
    val friction: Float,
    val primaryColor: Long,
    val accentColor: Long,
    val isLiving: Boolean = false,
    val characterScale: Float = 1f,
    val monkeyVariant: MonkeyVariant = MonkeyVariant.STANDARD
)

object GameCatalog {
    val items: List<CatalogItem> = listOf(
        // MONKEYS
        CatalogItem("monkey_basic", "BASIC MONKEY", InventoryCategory.MONKEYS, "STANDARD", ItemShape.MONKEY_RAGDOLL, 56f, 150f, 14f, 0.15f, 0.6f, 0xFF8E562E, 0xFFE6C5A3, isLiving = true),
        CatalogItem("monkey_happy", "HAPPY MONKEY", InventoryCategory.MONKEYS, "MOODS", ItemShape.MONKEY_RAGDOLL, 56f, 150f, 14f, 0.2f, 0.6f, 0xFFC27238, 0xFFF2D6B5, isLiving = true),
        CatalogItem("monkey_angry", "ANGRY MONKEY", InventoryCategory.MONKEYS, "MOODS", ItemShape.MONKEY_RAGDOLL, 56f, 150f, 15f, 0.12f, 0.65f, 0xFFB83D2B, 0xFFEAD2BE, isLiving = true),
        CatalogItem("monkey_sleeping", "SLEEPING MONKEY", InventoryCategory.MONKEYS, "MOODS", ItemShape.MONKEY_RAGDOLL, 56f, 150f, 14f, 0.12f, 0.65f, 0xFF6A5878, 0xFFD9CEE2, isLiving = true, monkeyVariant = MonkeyVariant.SLEEPING),
        CatalogItem("monkey_green", "MELON MONKEY", InventoryCategory.MONKEYS, "SPECIAL", ItemShape.MONKEY_RAGDOLL, 56f, 150f, 14f, 0.18f, 0.6f, 0xFF69B824, 0xFFC8E69A, isLiving = true),
        CatalogItem("monkey_robot", "ROBOT MONKEY", InventoryCategory.MONKEYS, "SPECIAL", ItemShape.MONKEY_RAGDOLL, 58f, 154f, 26f, 0.08f, 0.5f, 0xFF677480, 0xFF4CC9F0, isLiving = true, monkeyVariant = MonkeyVariant.ROBOT),
        CatalogItem("monkey_zombie", "ZOMBIE MONKEY", InventoryCategory.MONKEYS, "SPECIAL", ItemShape.MONKEY_RAGDOLL, 56f, 150f, 14f, 0.12f, 0.65f, 0xFF537846, 0xFF9EB58E, isLiving = true, monkeyVariant = MonkeyVariant.ZOMBIE),
        CatalogItem("monkey_skeleton", "SKELETON MONKEY", InventoryCategory.MONKEYS, "SPECIAL", ItemShape.MONKEY_RAGDOLL, 52f, 148f, 10f, 0.15f, 0.5f, 0xFFE3DED1, 0xFF2B2D30, isLiving = true, monkeyVariant = MonkeyVariant.SKELETON),
        CatalogItem("monkey_giant", "GIANT MONKEY", InventoryCategory.MONKEYS, "SIZES", ItemShape.MONKEY_RAGDOLL, 84f, 225f, 34f, 0.1f, 0.7f, 0xFF5D3A24, 0xFFD9B594, isLiving = true, characterScale = 1.45f),
        CatalogItem("monkey_tiny", "TINY MONKEY", InventoryCategory.MONKEYS, "SIZES", ItemShape.MONKEY_RAGDOLL, 36f, 96f, 7f, 0.25f, 0.5f, 0xFFA76A3E, 0xFFF5D8BA, isLiving = true, characterScale = 0.66f),

        // DUMMIES
        CatalogItem("dummy_basic", "BASIC DUMMY", InventoryCategory.DUMMIES, "TEST UNITS", ItemShape.DUMMY_RAGDOLL, 52f, 148f, 16f, 0.12f, 0.65f, 0xFFD8D5CE, 0xFF474A4E, isLiving = true),
        CatalogItem("dummy_worker", "WORKER DUMMY", InventoryCategory.DUMMIES, "TEST UNITS", ItemShape.DUMMY_RAGDOLL, 52f, 148f, 17f, 0.12f, 0.65f, 0xFFD96514, 0xFFE5B822, isLiving = true),
        CatalogItem("dummy_robot", "ROBOT DUMMY", InventoryCategory.DUMMIES, "MECHANICAL", ItemShape.DUMMY_RAGDOLL, 54f, 152f, 26f, 0.08f, 0.5f, 0xFF6D7A86, 0xFF7ED321, isLiving = true),

        // WEAPONS
        CatalogItem("weapon_pistol", "PISTOL", InventoryCategory.WEAPONS, "GUNS", ItemShape.PISTOL, 46f, 28f, 3.2f, 0.2f, 0.45f, 0xFF3A3F44, 0xFF202326),
        CatalogItem("weapon_rifle", "ASSAULT RIFLE", InventoryCategory.WEAPONS, "GUNS", ItemShape.RIFLE, 98f, 32f, 6.5f, 0.15f, 0.5f, 0xFF2E3236, 0xFF7A5638),
        CatalogItem("weapon_shotgun", "SHOTGUN", InventoryCategory.WEAPONS, "GUNS", ItemShape.SHOTGUN, 94f, 28f, 6.0f, 0.15f, 0.5f, 0xFF34383C, 0xFF8E562E),
        CatalogItem("weapon_sniper", "SNIPER RIFLE", InventoryCategory.WEAPONS, "GUNS", ItemShape.SNIPER, 118f, 30f, 8.2f, 0.12f, 0.5f, 0xFF424A3E, 0xFF1F2421),
        CatalogItem("weapon_bat", "BASEBALL BAT", InventoryCategory.WEAPONS, "BLUNT", ItemShape.BAT, 88f, 16f, 3.8f, 0.3f, 0.5f, 0xFFC49252, 0xFF5D3A24),
        CatalogItem("weapon_hammer", "SLEDGEHAMMER", InventoryCategory.WEAPONS, "BLUNT", ItemShape.HAMMER, 96f, 34f, 11.5f, 0.12f, 0.6f, 0xFF5A626A, 0xFF7A502E),
        CatalogItem("weapon_sword", "STEEL SWORD", InventoryCategory.WEAPONS, "BLADES", ItemShape.SWORD, 96f, 18f, 4.5f, 0.15f, 0.35f, 0xFFB8C2CC, 0xFFD96514),
        CatalogItem("weapon_axe", "COMBAT AXE", InventoryCategory.WEAPONS, "BLADES", ItemShape.AXE, 88f, 34f, 6.8f, 0.14f, 0.45f, 0xFF9AA4AE, 0xFF6B4226),
        CatalogItem("weapon_spear", "THRUST SPEAR", InventoryCategory.WEAPONS, "BLADES", ItemShape.SPEAR, 116f, 16f, 4.2f, 0.12f, 0.35f, 0xFF704C2E, 0xFFC8D0D8),

        // PROPS
        CatalogItem("prop_wood_box", "WOODEN BOX", InventoryCategory.PROPS, "CONTAINERS", ItemShape.WOOD_CRATE, 76f, 76f, 12f, 0.15f, 0.65f, 0xFF9E6E3E, 0xFF6B4724),
        CatalogItem("prop_metal_box", "METAL BOX", InventoryCategory.PROPS, "CONTAINERS", ItemShape.METAL_CRATE, 78f, 78f, 28f, 0.08f, 0.5f, 0xFF66707A, 0xFF3E454C),
        CatalogItem("prop_oil_barrel", "OIL BARREL", InventoryCategory.PROPS, "BARRELS", ItemShape.OIL_BARREL, 56f, 84f, 20f, 0.12f, 0.55f, 0xFF2F6999, 0xFF1F4768),
        CatalogItem("prop_concrete", "CONCRETE BLOCK", InventoryCategory.PROPS, "BLOCKS", ItemShape.CONCRETE_BLOCK, 110f, 52f, 45f, 0.05f, 0.85f, 0xFF8A8E93, 0xFF5B5E62),
        CatalogItem("prop_tire", "RUBBER TIRE", InventoryCategory.PROPS, "SHAPES", ItemShape.TIRE, 64f, 64f, 10f, 0.65f, 0.85f, 0xFF26282A, 0xFF70757A),
        CatalogItem("prop_chair", "OFFICE CHAIR", InventoryCategory.PROPS, "FURNITURE", ItemShape.CHAIR, 54f, 86f, 9f, 0.15f, 0.6f, 0xFF353A40, 0xFF889098),
        CatalogItem("prop_table", "WORK TABLE", InventoryCategory.PROPS, "FURNITURE", ItemShape.TABLE, 130f, 64f, 22f, 0.1f, 0.65f, 0xFF7F5834, 0xFF3A3E42),

        // VEHICLES
        CatalogItem("veh_cart", "UTILITY CART", InventoryCategory.VEHICLES, "CARTS", ItemShape.UTILITY_CART, 150f, 68f, 32f, 0.15f, 0.35f, 0xFFD96514, 0xFF2A2D30),
        CatalogItem("veh_buggy", "MOTOR BUGGY", InventoryCategory.VEHICLES, "MOTORIZED", ItemShape.MOTOR_BUGGY, 168f, 76f, 40f, 0.12f, 0.3f, 0xFF69B824, 0xFF2B3036),

        // ELECTRONICS
        CatalogItem("elec_battery", "BATTERY PACK", InventoryCategory.ELECTRONICS, "POWER", ItemShape.BATTERY, 50f, 62f, 11f, 0.1f, 0.6f, 0xFF2D3338, 0xFFE5B822),
        CatalogItem("elec_monitor", "MONITOR", InventoryCategory.ELECTRONICS, "COMPUTERS", ItemShape.MONITOR, 74f, 62f, 10f, 0.12f, 0.55f, 0xFF34383D, 0xFF47B86E),
        CatalogItem("elec_thruster", "JET THRUSTER", InventoryCategory.ELECTRONICS, "PROPULSION", ItemShape.THRUSTER, 62f, 36f, 9f, 0.15f, 0.5f, 0xFF4F565E, 0xFFD96514),
        CatalogItem("elec_laser", "LASER EMITTER", InventoryCategory.ELECTRONICS, "BEAMS", ItemShape.LASER, 64f, 34f, 8.5f, 0.12f, 0.5f, 0xFF3A4048, 0xFFE63946),
        CatalogItem("elec_tesla", "TESLA COIL", InventoryCategory.ELECTRONICS, "POWER", ItemShape.TESLA_COIL, 48f, 76f, 15f, 0.1f, 0.6f, 0xFF474E56, 0xFF4CC9F0),
        CatalogItem("elec_torch", "FLAME TORCH", InventoryCategory.WEAPONS, "FIRE", ItemShape.TORCH, 74f, 22f, 3.6f, 0.15f, 0.5f, 0xFF5A3D28, 0xFFFF6B35),

        // EXPLOSIVES
        CatalogItem("exp_barrel", "EXPLOSIVE BARREL", InventoryCategory.EXPLOSIVES, "BARRELS", ItemShape.EXPLOSIVE_BARREL, 56f, 84f, 22f, 0.14f, 0.55f, 0xFFB8322A, 0xFFE5B822),
        CatalogItem("exp_tnt", "TNT CRATE", InventoryCategory.EXPLOSIVES, "CHARGES", ItemShape.TNT_BOX, 66f, 66f, 14f, 0.15f, 0.6f, 0xFFC2382D, 0xFFECE6D8),
        CatalogItem("exp_grenade", "GRENADE", InventoryCategory.EXPLOSIVES, "THROWABLES", ItemShape.GRENADE, 32f, 38f, 3.5f, 0.35f, 0.5f, 0xFF4F6638, 0xFFE5B822),
        CatalogItem("exp_c4", "C4 CHARGE", InventoryCategory.EXPLOSIVES, "CHARGES", ItemShape.C4, 48f, 30f, 4.0f, 0.1f, 0.75f, 0xFF4B5248, 0xFFE63946),
        CatalogItem("exp_landmine", "LANDMINE", InventoryCategory.EXPLOSIVES, "TRAPS", ItemShape.LANDMINE, 52f, 20f, 6.5f, 0.08f, 0.85f, 0xFF3E443B, 0xFFE63946),

        // MISC
        CatalogItem("misc_spring", "COIL SPRING", InventoryCategory.MISC, "MECHANICS", ItemShape.SPRING_BLOCK, 56f, 56f, 8f, 0.92f, 0.4f, 0xFF9AA3AD, 0xFFE5B822)
    )
}
