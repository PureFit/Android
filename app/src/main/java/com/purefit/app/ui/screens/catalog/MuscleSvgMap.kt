package com.purefit.app.ui.screens.catalog

import android.util.Log

data class MuscleInfo(val ruName: String, val group: String, val svgId: String)

/**
 * Single source of truth: API muscle name (lowercase) -> Russian name, group, SVG region ID.
 *
 * 15 display groups (no general "Бедра"):
 * Грудь, Плечи, Трицепс, Бицепс, Предплечья, Трапеции, Спина, Поясница,
 * Пресс, Косые, Ягодицы, Квадрицепс, Задняя часть бедра, Внутренняя часть бедра, Икры
 */
object MuscleSvgMap {

    private val entries: Map<String, MuscleInfo> = mapOf(
        // -- Chest -> Грудь
        "pectoralis major clavicular head" to MuscleInfo("Грудь (верх)", "Грудь", "chest"),
        "pectoralis major sternal head"    to MuscleInfo("Грудь (низ)", "Грудь", "chest"),
        // -- Delts -> Плечи
        "anterior deltoid"            to MuscleInfo("Передние дельты", "Плечи", "frontDelts"),
        "lateral deltoid"             to MuscleInfo("Средние дельты", "Плечи", "sideDelts"),
        "posterior deltoid"           to MuscleInfo("Задние дельты", "Плечи", "rearDelts"),
        // -- Triceps
        "triceps brachii"             to MuscleInfo("Трицепс", "Трицепс", "triceps"),
        // -- Biceps
        "biceps brachii"              to MuscleInfo("Бицепс", "Бицепс", "biceps"),
        "brachialis"                  to MuscleInfo("Плечевая", "Бицепс", "biceps"),
        // -- Forearms -> Предплечья
        "brachioradialis"             to MuscleInfo("Плечелучевая", "Предплечья", "forearms"),
        "wrist extensors"             to MuscleInfo("Разгибатели запястья", "Предплечья", "forearms"),
        "wrist flexors"               to MuscleInfo("Сгибатели запястья", "Предплечья", "forearms"),
        // -- Traps -> Трапеции
        "trapezius upper fibers"      to MuscleInfo("Трапеция (верх)", "Трапеции", "traps"),
        "trapezius middle fibers"     to MuscleInfo("Трапеция (середина)", "Трапеции", "traps"),
        "trapezius lower fibers"      to MuscleInfo("Трапеция (низ)", "Трапеции", "traps"),
        // -- Lats -> Спина
        "latissimus dorsi"            to MuscleInfo("Широчайшие", "Спина", "lats"),
        "teres major"                 to MuscleInfo("Большая круглая", "Спина", "lats"),
        "infraspinatus"               to MuscleInfo("Подостная", "Спина", "rotatorCuffs"),
        "subscapularis"               to MuscleInfo("Подлопаточная", "Спина", "rotatorCuffs"),
        "teres minor"                 to MuscleInfo("Малая круглая", "Спина", "rotatorCuffs"),
        // -- Lower back -> Поясница
        "erector spinae"              to MuscleInfo("Разгибатели спины", "Поясница", "lowerBack"),
        // -- Neck -> Поясница (small group, merge with lower back)
        "sternocleidomastoid"         to MuscleInfo("Грудино-ключично-сосцевидная", "Поясница", "neck"),
        "levator scapulae"            to MuscleInfo("Поднимающая лопатку", "Поясница", "neck"),
        "splenius"                    to MuscleInfo("Ременная", "Поясница", "neck"),
        // -- Abs -> Пресс
        "rectus abdominis"            to MuscleInfo("Прямая брюшная", "Пресс", "abs"),
        "transversus abdominis"       to MuscleInfo("Поперечная брюшная", "Пресс", "abs"),
        "iliopsoas"                   to MuscleInfo("Подвздошно-поясничная", "Пресс", "abs"),
        // -- Obliques -> Косые
        "obliques"                    to MuscleInfo("Косые", "Косые", "obliques"),
        "serratus anterior"           to MuscleInfo("Зубчатая", "Косые", "obliques"),
        "serratus ante"               to MuscleInfo("Зубчатая", "Косые", "obliques"),
        // -- Glutes -> Ягодицы
        "gluteus maximus"             to MuscleInfo("Большая ягодичная", "Ягодицы", "glutes"),
        "gluteus medius"              to MuscleInfo("Средняя ягодичная", "Ягодицы", "glutes"),
        "gluteus minimus"             to MuscleInfo("Малая ягодичная", "Ягодицы", "glutes"),
        "deep hip external rotators"  to MuscleInfo("Ягодицы (глубокие)", "Ягодицы", "glutes"),
        // -- Quads -> Квадрицепс
        "quadriceps"                  to MuscleInfo("Квадрицепс", "Квадрицепс", "quads"),
        "sartorius"                   to MuscleInfo("Портняжная", "Квадрицепс", "quads"),
        // -- Hamstrings -> Задняя часть бедра
        "hamstrings"                  to MuscleInfo("Задняя поверхность бедра", "Задняя часть бедра", "hamstrings"),
        "popliteus"                   to MuscleInfo("Подколенная", "Задняя часть бедра", "hamstrings"),
        // -- Adductors -> Внутренняя часть бедра
        "adductor longus"             to MuscleInfo("Приводящие", "Внутренняя часть бедра", "adductors"),
        "adductor brevis"             to MuscleInfo("Приводящие", "Внутренняя часть бедра", "adductors"),
        "adductor magnus"             to MuscleInfo("Приводящие", "Внутренняя часть бедра", "adductors"),
        "gracilis"                    to MuscleInfo("Приводящие", "Внутренняя часть бедра", "adductors"),
        "pectineus"                   to MuscleInfo("Приводящие", "Внутренняя часть бедра", "adductors"),
        "tensor fasciae latae"        to MuscleInfo("Отводящие", "Внутренняя часть бедра", "abductors"),
        // -- Calves -> Икры
        "gastrocnemius"               to MuscleInfo("Икроножная", "Икры", "calves"),
        "soleus"                      to MuscleInfo("Камбаловидная", "Икры", "calves"),
        "tibialis anterior"           to MuscleInfo("Передняя большеберцовая", "Икры", "shins"),
    )

    private fun lookup(name: String): MuscleInfo? = entries[name.lowercase().trim()]

    /** SVG region ID, e.g. "glutes", "biceps". Null if not found. */
    fun getSvgId(muscleName: String): String? = lookup(muscleName)?.svgId

    /** Russian display name. Falls back to capitalised input. */
    fun getRuName(muscleName: String): String =
        lookup(muscleName)?.ruName ?: muscleName.replaceFirstChar { it.uppercase() }

    /** One of 15 display groups. Falls back to "Прочее" and logs unknown name. */
    fun getGroup(muscleName: String): String {
        val info = lookup(muscleName)
        if (info == null && muscleName.isNotBlank()) {
            Log.w("MuscleSvgMap", "Unknown muscle name: '$muscleName'")
        }
        return info?.group ?: "Прочее"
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
            if (group == "Прочее") continue
            grouped[group] = maxOf(grouped[group] ?: 0f, value)
        }
        return grouped
    }
}
