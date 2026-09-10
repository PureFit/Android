package com.purefit.app.ui.screens.catalog

object EquipmentImageMap {

    private val map = mapOf(
        "assisted"         to "https://cdn.exercisedb.dev/equipments/equipment-assisted.webp",
        "band"             to "https://cdn.exercisedb.dev/equipments/equipment-band.webp",
        "barbell"          to "https://cdn.exercisedb.dev/equipments/equipment-barbell.webp",
        "battling rope"    to "https://cdn.exercisedb.dev/equipments/equipment-Battling-Rope.webp",
        "body weight"      to "https://cdn.exercisedb.dev/equipments/equipment-Body-weight.webp",
        "bosu ball"        to "https://cdn.exercisedb.dev/equipments/equipment-Bosu-ball.webp",
        "cable"            to "https://cdn.exercisedb.dev/equipments/equipment-Cable-1.webp",
        "dumbbell"         to "https://cdn.exercisedb.dev/equipments/equipment-Dumbbell.webp",
        "ez barbell"       to "https://cdn.exercisedb.dev/equipments/equipment-EZ-Barbell.webp",
        "hammer"           to "https://cdn.exercisedb.dev/equipments/equipment-hammer.webp",
        "kettlebell"       to "https://cdn.exercisedb.dev/equipments/equipment-Kettlebell.webp",
        "leverage machine" to "https://cdn.exercisedb.dev/equipments/equipment-Leverage-machine.webp",
        "medicine ball"    to "https://cdn.exercisedb.dev/equipments/equipment-Medicine-Ball.webp",
        "olympic barbell"  to "https://cdn.exercisedb.dev/equipments/equipment-Olympic-barbell.webp",
        "power sled"       to "https://cdn.exercisedb.dev/equipments/equipment-Power-Sled.webp",
        "resistance band"  to "https://cdn.exercisedb.dev/equipments/equipment-Resistance-Band.webp",
        "roll"             to "https://cdn.exercisedb.dev/equipments/equipment-Massage-Roller.webp",
        "rollball"         to "https://cdn.exercisedb.dev/equipments/equipment-Roll-Ball.webp",
        "rope"             to "https://cdn.exercisedb.dev/equipments/equipment-Jump-Rope.webp",
        "sled machine"     to "https://cdn.exercisedb.dev/equipments/equipment-Sled-machine.webp",
        "smith machine"    to "https://cdn.exercisedb.dev/equipments/equipment-Smith-machine.webp",
        "stability ball"   to "https://cdn.exercisedb.dev/equipments/equipment-Stability-ball.webp",
        "stick"            to "https://cdn.exercisedb.dev/equipments/equipment-Stick.webp",
        "suspension"       to "https://cdn.exercisedb.dev/equipments/equipment-Suspension.webp",
        "trap bar"         to "https://cdn.exercisedb.dev/equipments/equipment-Trap-bar.webp",
        "vibrate plate"    to "https://cdn.exercisedb.dev/equipments/equipment-Vibrate-Plate.webp",
        "weighted"         to "https://cdn.exercisedb.dev/equipments/equipment-Weighted.webp",
        "wheel roller"     to "https://cdn.exercisedb.dev/equipments/equipment-Wheel-Roller.webp",
    )

    fun getImageUrl(equipmentName: String): String? = map[equipmentName.lowercase().trim()]
}
