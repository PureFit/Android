package com.purefit.app.ui.screens.catalog

import android.util.Log

data class MuscleInfo(
    val displayName: String,
    val group: String,
    val svgId: String
)

/**
 * Single source of truth on Android: muscle name -> English display name, group, SVG region ID.
 *
 * 17 display groups (English):
 * Chest, Shoulders, Triceps, Biceps, Forearms, Traps, Back, Lower back,
 * Abs, Obliques, Hip flexors, Glutes, Quads, Hamstrings, Inner thigh, Calves, Neck
 */
object MuscleSvgMap {

    private val entries: Map<String, MuscleInfo> = mapOf(
        // -- Chest
        "pectoralis major clavicular head" to MuscleInfo("Clavicular head", "Chest", "chest"),
        "pectoralis major sternal head"    to MuscleInfo("Sternal head", "Chest", "chest"),
        // -- Shoulders
        "anterior deltoid"            to MuscleInfo("Front delt", "Shoulders", "frontDelts"),
        "lateral deltoid"             to MuscleInfo("Side delt", "Shoulders", "sideDelts"),
        "posterior deltoid"           to MuscleInfo("Rear delt", "Shoulders", "rearDelts"),
        // -- Triceps
        "triceps brachii"             to MuscleInfo("Triceps", "Triceps", "triceps"),
        // -- Biceps
        "biceps brachii"              to MuscleInfo("Biceps", "Biceps", "biceps"),
        "brachialis"                  to MuscleInfo("Brachialis", "Biceps", "biceps"),
        // -- Forearms
        "brachioradialis"             to MuscleInfo("Brachioradialis", "Forearms", "forearms"),
        "wrist extensors"             to MuscleInfo("Wrist extensors", "Forearms", "forearms"),
        "wrist flexors"               to MuscleInfo("Wrist flexors", "Forearms", "forearms"),
        // -- Traps
        "trapezius upper fibers"      to MuscleInfo("Upper traps", "Traps", "traps"),
        "trapezius middle fibers"     to MuscleInfo("Middle traps", "Traps", "traps"),
        "trapezius lower fibers"      to MuscleInfo("Lower traps", "Traps", "traps"),
        // -- Back (lats + rotator cuffs)
        "latissimus dorsi"            to MuscleInfo("Lats", "Back", "lats"),
        "teres major"                 to MuscleInfo("Teres major", "Back", "lats"),
        "infraspinatus"               to MuscleInfo("Infraspinatus", "Back", "rotatorCuffs"),
        "subscapularis"               to MuscleInfo("Subscapularis", "Back", "rotatorCuffs"),
        "teres minor"                 to MuscleInfo("Teres minor", "Back", "rotatorCuffs"),
        // -- Lower back
        "erector spinae"              to MuscleInfo("Erector spinae", "Lower back", "lowerBack"),
        // -- Neck
        "sternocleidomastoid"         to MuscleInfo("Sternocleidomastoid", "Neck", "neck"),
        "levator scapulae"            to MuscleInfo("Levator scapulae", "Neck", "neck"),
        "splenius"                    to MuscleInfo("Splenius", "Neck", "neck"),
        // -- Abs
        "rectus abdominis"            to MuscleInfo("Rectus abdominis", "Abs", "abs"),
        "transversus abdominis"       to MuscleInfo("Transverse abs", "Abs", "abs"),
        // -- Hip flexors (NOT abs - iliopsoas is not drawn on SVG map)
        "iliopsoas"                   to MuscleInfo("Iliopsoas", "Hip flexors", ""),
        // -- Obliques
        "obliques"                    to MuscleInfo("Obliques", "Obliques", "obliques"),
        "serratus anterior"           to MuscleInfo("Serratus anterior", "Obliques", "obliques"),
        "serratus ante"               to MuscleInfo("Serratus anterior", "Obliques", "obliques"),
        // -- Glutes
        "gluteus maximus"             to MuscleInfo("Glute max", "Glutes", "glutes"),
        "gluteus medius"              to MuscleInfo("Glute med", "Glutes", "glutes"),
        "gluteus minimus"             to MuscleInfo("Glute min", "Glutes", "glutes"),
        "deep hip external rotators"  to MuscleInfo("Deep hip rotators", "Glutes", "glutes"),
        // -- Quads
        "quadriceps"                  to MuscleInfo("Quadriceps", "Quads", "quads"),
        "sartorius"                   to MuscleInfo("Sartorius", "Quads", "quads"),
        // -- Hamstrings
        "hamstrings"                  to MuscleInfo("Hamstrings", "Hamstrings", "hamstrings"),
        "popliteus"                   to MuscleInfo("Popliteus", "Hamstrings", "hamstrings"),
        // -- Inner thigh (adductors)
        "adductor longus"             to MuscleInfo("Adductor longus", "Inner thigh", "adductors"),
        "adductor brevis"             to MuscleInfo("Adductor brevis", "Inner thigh", "adductors"),
        "adductor magnus"             to MuscleInfo("Adductor magnus", "Inner thigh", "adductors"),
        "gracilis"                    to MuscleInfo("Gracilis", "Inner thigh", "adductors"),
        "pectineus"                   to MuscleInfo("Pectineus", "Inner thigh", "adductors"),
        "tensor fasciae latae"        to MuscleInfo("TFL", "Inner thigh", "abductors"),
        // -- Calves
        "gastrocnemius"               to MuscleInfo("Gastrocnemius", "Calves", "calves"),
        "soleus"                      to MuscleInfo("Soleus", "Calves", "calves"),
        "tibialis anterior"           to MuscleInfo("Tibialis anterior", "Calves", "shins"),
    )

    // Also support SVG region IDs directly (e.g. "chest", "frontDelts")
    // and canonical registry IDs (e.g. "pectoralis_major_sternal_head")
    private val svgIdAliases: Map<String, MuscleInfo> = mapOf(
        "chest"        to MuscleInfo("Chest", "Chest", "chest"),
        "frontdelts"   to MuscleInfo("Front delt", "Shoulders", "frontDelts"),
        "sidedelts"    to MuscleInfo("Side delt", "Shoulders", "sideDelts"),
        "reardelts"    to MuscleInfo("Rear delt", "Shoulders", "rearDelts"),
        "triceps"      to MuscleInfo("Triceps", "Triceps", "triceps"),
        "biceps"       to MuscleInfo("Biceps", "Biceps", "biceps"),
        "forearms"     to MuscleInfo("Forearms", "Forearms", "forearms"),
        "traps"        to MuscleInfo("Traps", "Traps", "traps"),
        "lats"         to MuscleInfo("Lats", "Back", "lats"),
        "rotatorcuffs" to MuscleInfo("Rotator cuffs", "Back", "rotatorCuffs"),
        "lowerback"    to MuscleInfo("Lower back", "Lower back", "lowerBack"),
        "abs"          to MuscleInfo("Abs", "Abs", "abs"),
        "obliques"     to MuscleInfo("Obliques", "Obliques", "obliques"),
        "glutes"       to MuscleInfo("Glutes", "Glutes", "glutes"),
        "quads"        to MuscleInfo("Quads", "Quads", "quads"),
        "hamstrings"   to MuscleInfo("Hamstrings", "Hamstrings", "hamstrings"),
        "adductors"    to MuscleInfo("Adductors", "Inner thigh", "adductors"),
        "abductors"    to MuscleInfo("TFL", "Inner thigh", "abductors"),
        "calves"       to MuscleInfo("Calves", "Calves", "calves"),
        "shins"        to MuscleInfo("Shins", "Calves", "shins"),
        "neck"         to MuscleInfo("Neck", "Neck", "neck"),
    )

    private fun lookup(name: String): MuscleInfo? {
        val key = name.lowercase().trim()
        return entries[key]
            ?: svgIdAliases[key]
            ?: svgIdAliases[key.replace("_", "").replace(" ", "")]
    }

    /** SVG region ID, e.g. "glutes", "biceps". Null if not found or empty. */
    fun getSvgId(muscleName: String): String? {
        val info = lookup(muscleName) ?: return null
        return info.svgId.ifEmpty { null }
    }

    /** English display name. Falls back to capitalised input. */
    fun getDisplayName(muscleName: String): String =
        lookup(muscleName)?.displayName ?: muscleName.replaceFirstChar { it.uppercase() }

    /** @deprecated Use getDisplayName instead */
    @Deprecated("Use getDisplayName", ReplaceWith("getDisplayName(muscleName)"))
    fun getRuName(muscleName: String): String = getDisplayName(muscleName)

    /** One of 17 display groups. Falls back to "Other" and logs unknown name. */
    fun getGroup(muscleName: String): String {
        val info = lookup(muscleName)
        if (info == null && muscleName.isNotBlank()) {
            Log.w("MuscleSvgMap", "Unknown muscle name: '$muscleName'")
        }
        return info?.group ?: "Other"
    }

    /**
     * Merge per-muscle values into per-group values using MAX.
     * Input: muscle name -> value (0-100).
     * Output: group name -> max value among its members.
     * Unknown muscles are logged and skipped.
     */
    fun mergeToGroups(muscles: Map<String, Float>): Map<String, Float> {
        val grouped = mutableMapOf<String, Float>()
        for ((name, value) in muscles) {
            val group = getGroup(name)
            if (group == "Other") continue
            grouped[group] = maxOf(grouped[group] ?: 0f, value)
        }
        return grouped
    }
}
