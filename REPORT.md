# Redesign Queue 2 — Report

Branch: `redesign-queue-2`

---

## Task 01 — Main workout card (`HomeScreen.kt`)

**Commit:** `9d11ed8`

**Changes:**
- GIF image on workout card: added `graphicsLayer { compositingStrategy = Offscreen; blendMode = BlendMode.Multiply }` so white background becomes transparent on the lime card
- Exercise title: replaced fixed font size with `WorkoutCardTitle` composable — manual stepping through `[50, 42, 36, 30, 28].sp` via `onTextLayout { hasVisualOverflow }`, text hidden until stable size found
- Removed word-break: dropped `Hyphens` / `LineBreak` props that caused mid-word splits

**Result:** BUILD SUCCESS

---

## Task 02 — Catalog exercise cards (`CatalogScreen.kt`)

**Commit:** `21442fb`

**Changes:**
- Redesigned `ExerciseCard`: white top (140dp image area), dark `#2B2F27` bottom, name `#F2F4EC` bold, body part label in `Lime`, corner radius 22dp
- Added `sanitizeExerciseName()` regex to fix "45B°" → "45°" (data artifact in DB)
- Added Russian body part name mapping (`bodyPartRu`) for display

**Result:** BUILD SUCCESS

---

## Task 03 — Workout hero image (`TrainingSetDetailScreen.kt`)

**Commit:** `cf62c92`

**Changes:**
- Real workout photo (non-null `imageUrl`): `ContentScale.Crop`, `Alignment.TopCenter`, dark `#1F231B` loading background
- GIF fallback (from first exercise): `ContentScale.Fit`, `Alignment.Center`, white background
- Added gradient overlay (top 80dp, black 35% → transparent) when showing real photo
- Bottom spacer: 16dp → 24dp

**Result:** BUILD SUCCESS

---

## Task 04 — Muscle load colors (`MuscleMapSheet.kt`, `Color.kt`)

**Commit:** `4ee9b20`

**Changes:**
- Added `LoadLow = #FFD84A`, `LoadMedium = #FF8A2A`, `LoadHigh = #F23A2E` to `Color.kt`
- Centralized color logic via `loadColor(fraction)` and `loadHex(fraction)`: fraction = muscle load / max loaded muscle
- Thresholds: ≥75% → red, ≥40% → orange, else → yellow
- SVG muscle map height: 220dp → 300dp (full body visible)
- Recovery map colors unchanged

**Result:** BUILD SUCCESS

---

## Task 05 — Place selection screen (`AddToSetSheet.kt`)

**Commit:** `206cd85`

**Changes:**
- Removed per-entry drop zones ("В начало", "После этого", "В конец блока")
- Single `DropZoneRow` per block at bottom: "В блок «Разминка»"
- "Новый блок" drop zone after each block (lime style)
- `DropZoneRow`: dashed border via `Modifier.dashedBorder` (custom `drawBehind` using `Paint.pathEffect`)
- Floating exercise panel: dark `#1F231B`, white card `#F2F4EC`, GIF 56×56, name 2-line, "Ещё не делали" (no history API), `DragHandle` icon right
- Hint text: "Перетащи в блок или нажми на пунктир"
- Removed "тяни" text; `ScreenHeader` title: `maxLines=2`; subtitle: `formatPlanDate()` or "Моя тренировка"
- Bottom content padding: 160dp → 180dp

**Result:** BUILD SUCCESS

---

## Task 06 — Values entry screen (`AddToSetSheet.kt`)

**Commit:** `d2743c4`

**Changes:**
- `SetValuesScreen` now renders as bottom sheet panel overlaying dimmed `PickPlaceScreen`, not a separate full-screen
- Scrim (alpha 70%) + tap-to-close behind the sheet
- Architecture: `Step.SetValues` mapped to `Step.PickPlace` for base layer, sheet rendered as overlay `Box`
- Sheet header: GIF 64×64, exercise name 20sp ExtraBold, context label (lime "Новый блок" / grey "Блок «X», N кругов")
- Fixed context text bug: was `"В «блок» · 3 3 круга"` → now `"Блок «Разминка», 3 круга"`
- Replaced `OutlinedTextField` fields with `StepperRow`: 48dp `−`/`+` buttons + tappable value (triggers keyboard)
- Rest/duration displayed as human-readable: "1 мин", "1 мин 30 с", "45 с" via `formatRestSeconds()`
- For existing block: no Подходы field; note "Кругов столько же, сколько у блока"
- Button text: "Создать блок" (new block) / "Добавить в блок" (existing)

**Result:** BUILD SUCCESS

---

## Task 07 — Drag animation (`AddToSetSheet.kt`)

**Commit:** `201dc49`

**Changes:**
- Ghost card stays in tray at `alpha=0.35` while dragging
- Floating copy follows finger at absolute root coordinates with `absoluteOffset`
- Scale: 1.04 on lift, 0.85 on hover over drop zone (animated 180ms)
- 2° clockwise rotation on floating card
- Floating card collapses to GIF + name only when hovering a zone
- Drop zone grows by 10dp and brightens to lime with `animateDpAsState` (200ms)
- Haptic: `LongPress` on lift; `TextHandleMove` on each new hovered zone
- Release on zone → snap + `onPlaceSelected()`; release miss → spring return (`DampingRatioMediumBouncy`)
- Edge-scroll: list auto-scrolls 10px per drag frame when finger within 60dp of list edge
- Reduced motion (`ANIMATOR_DURATION_SCALE == 0`): all `animationSpec = tween(0)`, rotation suppressed, only lime highlight shown

**Result:** BUILD SUCCESS

---

## Summary

| Task | File | Commit | Status |
|------|------|--------|--------|
| 01 | HomeScreen.kt | 9d11ed8 | Done |
| 02 | CatalogScreen.kt | 21442fb | Done |
| 03 | TrainingSetDetailScreen.kt | cf62c92 | Done |
| 04 | MuscleMapSheet.kt, Color.kt | 4ee9b20 | Done |
| 05 | AddToSetSheet.kt | 206cd85 | Done |
| 06 | AddToSetSheet.kt | d2743c4 | Done |
| 07 | AddToSetSheet.kt | 201dc49 | Done |

All 7 tasks completed. No reverts needed.
