package com.purefit.app.ui.screens.catalog

/**
 * Maps API muscle names (case-insensitive) to SVG element IDs.
 * Mirrors MuscleSvgMapping.cs on the backend.
 */
object MuscleSvgMap {

    private val map: Map<String, String> = mapOf(
        // Adductors
        "adductor longus"            to "adductors",
        "adductor brevis"            to "adductors",
        "adductor magnus"            to "adductors",
        "gracilis"                   to "adductors",
        "pectineus"                  to "adductors",
        // Abductors
        "tensor fasciae latae"       to "abductors",
        // Biceps
        "biceps brachii"             to "biceps",
        "brachialis"                 to "biceps",
        // Forearms
        "brachioradialis"            to "forearms",
        "wrist extensors"            to "forearms",
        "wrist flexors"              to "forearms",
        // Calves
        "gastrocnemius"              to "calves",
        "soleus"                     to "calves",
        // Chest
        "pectoralis major clavicular head" to "chest",
        "pectoralis major sternal head"    to "chest",
        // Delts
        "anterior deltoid"           to "frontDelts",
        "lateral deltoid"            to "sideDelts",
        "posterior deltoid"          to "rearDelts",
        // Glutes
        "gluteus maximus"            to "glutes",
        "gluteus medius"             to "glutes",
        "gluteus minimus"            to "glutes",
        "deep hip external rotators" to "glutes",
        // Hamstrings
        "hamstrings"                 to "hamstrings",
        "popliteus"                  to "hamstrings",
        // Lats
        "latissimus dorsi"           to "lats",
        "teres major"                to "lats",
        // Lower back
        "erector spinae"             to "lowerBack",
        // Neck
        "sternocleidomastoid"        to "neck",
        "levator scapulae"           to "neck",
        "splenius"                   to "neck",
        // Abs
        "rectus abdominis"           to "abs",
        "transversus abdominis"      to "abs",
        "iliopsoas"                  to "abs",
        // Obliques
        "obliques"                   to "obliques",
        "serratus anterior"          to "obliques",
        "serratus ante"              to "obliques",
        // Quads
        "quadriceps"                 to "quads",
        "sartorius"                  to "quads",
        // Rotator cuffs
        "infraspinatus"              to "rotatorCuffs",
        "subscapularis"              to "rotatorCuffs",
        "teres minor"                to "rotatorCuffs",
        // Shins
        "tibialis anterior"          to "shins",
        // Traps
        "trapezius upper fibers"     to "traps",
        "trapezius middle fibers"    to "traps",
        "trapezius lower fibers"     to "traps",
        // Triceps
        "triceps brachii"            to "triceps",
    )

    fun getSvgId(muscleName: String): String? = map[muscleName.lowercase().trim()]
}
