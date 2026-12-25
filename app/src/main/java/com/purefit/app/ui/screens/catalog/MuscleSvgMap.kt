package com.purefit.app.ui.screens.catalog

data class MuscleInfo(val ruName: String, val group: String, val svgId: String)

/**
 * Single source of truth: API muscle name (lowercase) → Russian name, group, SVG region ID.
 * Mirrors MuscleSvgMapping.cs on the backend.
 *
 * 10 display groups: Грудь, Спина, Плечи, Бицепс, Трицепс, Предплечья, Пресс, Ягодицы, Бёдра, Икры
 */
object MuscleSvgMap {

    private val entries: Map<String, MuscleInfo> = mapOf(
        // ── Adductors → Бёдра ──────────────────────────────────────────────────
        "adductor longus"             to MuscleInfo("Приводящие", "Бёдра", "adductors"),
        "adductor brevis"             to MuscleInfo("Приводящие", "Бёдра", "adductors"),
        "adductor magnus"             to MuscleInfo("Приводящие", "Бёдра", "adductors"),
        "gracilis"                    to MuscleInfo("Приводящие", "Бёдра", "adductors"),
        "pectineus"                   to MuscleInfo("Приводящие", "Бёдра", "adductors"),
        // ── Abductors → Бёдра ──────────────────────────────────────────────────
        "tensor fasciae latae"        to MuscleInfo("Отводящие", "Бёдра", "abductors"),
        // ── Biceps ─────────────────────────────────────────────────────────────
        "biceps brachii"              to MuscleInfo("Бицепс", "Бицепс", "biceps"),
        "brachialis"                  to MuscleInfo("Плечевая", "Бицепс", "biceps"),
        // ── Forearms ───────────────────────────────────────────────────────────
        "brachioradialis"             to MuscleInfo("Плечелучевая", "Предплечья", "forearms"),
        "wrist extensors"             to MuscleInfo("Разгибатели запястья", "Предплечья", "forearms"),
        "wrist flexors"               to MuscleInfo("Сгибатели запястья", "Предплечья", "forearms"),
        // ── Calves → Икры ──────────────────────────────────────────────────────
        "gastrocnemius"               to MuscleInfo("Икроножная", "Икры", "calves"),
        "soleus"                      to MuscleInfo("Камбаловидная", "Икры", "calves"),
        // ── Chest ──────────────────────────────────────────────────────────────
        "pectoralis major clavicular head" to MuscleInfo("Грудь (верх)", "Грудь", "chest"),
        "pectoralis major sternal head"    to MuscleInfo("Грудь (низ)", "Грудь", "chest"),
        // ── Delts → Плечи ──────────────────────────────────────────────────────
        "anterior deltoid"            to MuscleInfo("Передние дельты", "Плечи", "frontDelts"),
        "lateral deltoid"             to MuscleInfo("Средние дельты", "Плечи", "sideDelts"),
        "posterior deltoid"           to MuscleInfo("Задние дельты", "Плечи", "rearDelts"),
        // ── Glutes ─────────────────────────────────────────────────────────────
        "gluteus maximus"             to MuscleInfo("Большая ягодичная", "Ягодицы", "glutes"),
        "gluteus medius"              to MuscleInfo("Средняя ягодичная", "Ягодицы", "glutes"),
        "gluteus minimus"             to MuscleInfo("Малая ягодичная", "Ягодицы", "glutes"),
        "deep hip external rotators"  to MuscleInfo("Ягодицы (глубокие)", "Ягодицы", "glutes"),
        // ── Hamstrings → Бёдра ─────────────────────────────────────────────────
        "hamstrings"                  to MuscleInfo("Задняя поверхность бедра", "Бёдра", "hamstrings"),
        "popliteus"                   to MuscleInfo("Подколенная", "Бёдра", "hamstrings"),
        // ── Lats → Спина ───────────────────────────────────────────────────────
        "latissimus dorsi"            to MuscleInfo("Широчайшие", "Спина", "lats"),
        "teres major"                 to MuscleInfo("Большая круглая", "Спина", "lats"),
        // ── Lower back → Спина ─────────────────────────────────────────────────
        "erector spinae"              to MuscleInfo("Разгибатели спины", "Спина", "lowerBack"),
        // ── Neck → Спина ───────────────────────────────────────────────────────
        "sternocleidomastoid"         to MuscleInfo("Грудино-ключично-сосцевидная", "Спина", "neck"),
        "levator scapulae"            to MuscleInfo("Поднимающая лопатку", "Спина", "neck"),
        "splenius"                    to MuscleInfo("Ременная", "Спина", "neck"),
        // ── Abs → Пресс ────────────────────────────────────────────────────────
        "rectus abdominis"            to MuscleInfo("Прямая брюшная", "Пресс", "abs"),
        "transversus abdominis"       to MuscleInfo("Поперечная брюшная", "Пресс", "abs"),
        "iliopsoas"                   to MuscleInfo("Подвздошно-поясничная", "Пресс", "abs"),
        // ── Obliques → Пресс ───────────────────────────────────────────────────
        "obliques"                    to MuscleInfo("Косые", "Пресс", "obliques"),
        "serratus anterior"           to MuscleInfo("Зубчатая", "Пресс", "obliques"),
        "serratus ante"               to MuscleInfo("Зубчатая", "Пресс", "obliques"),
        // ── Quads → Бёдра ──────────────────────────────────────────────────────
        "quadriceps"                  to MuscleInfo("Квадрицепс", "Бёдра", "quads"),
        "sartorius"                   to MuscleInfo("Портняжная", "Бёдра", "quads"),
        // ── Rotator cuffs → Спина ──────────────────────────────────────────────
        "infraspinatus"               to MuscleInfo("Подостная", "Спина", "rotatorCuffs"),
        "subscapularis"               to MuscleInfo("Подлопаточная", "Спина", "rotatorCuffs"),
        "teres minor"                 to MuscleInfo("Малая круглая", "Спина", "rotatorCuffs"),
        // ── Shins → Икры ───────────────────────────────────────────────────────
        "tibialis anterior"           to MuscleInfo("Передняя большеберцовая", "Икры", "shins"),
        // ── Traps → Спина ──────────────────────────────────────────────────────
        "trapezius upper fibers"      to MuscleInfo("Трапеция (верх)", "Спина", "traps"),
        "trapezius middle fibers"     to MuscleInfo("Трапеция (середина)", "Спина", "traps"),
        "trapezius lower fibers"      to MuscleInfo("Трапеция (низ)", "Спина", "traps"),
        // ── Triceps ────────────────────────────────────────────────────────────
        "triceps brachii"             to MuscleInfo("Трицепс", "Трицепс", "triceps"),
    )

    private fun lookup(name: String): MuscleInfo? = entries[name.lowercase().trim()]

    /** SVG region ID, e.g. "glutes", "biceps". Null if not found. */
    fun getSvgId(muscleName: String): String? = lookup(muscleName)?.svgId

    /** Russian display name. Falls back to capitalised input. */
    fun getRuName(muscleName: String): String =
        lookup(muscleName)?.ruName ?: muscleName.replaceFirstChar { it.uppercase() }

    /** One of 10 display groups: Грудь, Спина, Плечи, Бицепс, Трицепс,
     *  Предплечья, Пресс, Ягодицы, Бёдра, Икры. Falls back to "Прочее". */
    fun getGroup(muscleName: String): String =
        lookup(muscleName)?.group ?: "Прочее"
}
