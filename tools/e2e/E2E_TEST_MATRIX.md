# E2E Test Matrix — `gym-app`

Authoritative requirement-driven opaque-box test matrix derived strictly from `ORIGINAL_REQUEST.md` (R1–R8), `PROJECT.md § Feature Inventory` (F1.1–F8.1), and `TEST_INFRA.md`.

- **Total Features**: 24 (`F1.1`–`F8.1`)
- **Minimum Required Threshold**: `11 * 24 + max(5, 24 / 2) = 276`
- **Matrix Total**: **276 cases** (`120` Tier 1 + `120` Tier 2 + `24` Tier 3 + `12` Tier 4)
- **Verification Channels**:
  - `Static-Audit` -> `tools/e2e/verify_static_and_assets.py`
  - `JVM-Domain` -> JUnit4 suite under `app/src/test/java/com/gymapp/e2e/`
  - `ADB-UIAutomator` -> `tools/e2e/adb_e2e_verify.py` (Motorola wireless/USB ADB)

---

## Coverage Summary

| Feature | Description | Source | Tier 1 | Tier 2 | Tier 3 Appearances | Tier 4 Appearances | Total Feature Coverage |
|---|---|---|---:|---:|---:|---:|---:|
| F1.1 | Single Card-Based Main Panel | R1 | 5 | 5 | 1 | 3 | 14 |
| F1.2 | Latest Material 3 Expressive Design | R1 | 5 | 5 | 1 | 1 | 12 |
| F1.3 | Top Exercise Button & Today Hero Card | R1 | 5 | 5 | 1 | 2 | 13 |
| F1.4 | Card Access to All Views | R1 | 5 | 5 | 1 | 1 | 12 |
| F1.5 | Initial Onboarding, Language & Spanish UI | R1 | 5 | 5 | 2 | 3 | 15 |
| F2.1 | Adaptive Routine Groups & Weekday Slots | R2 | 5 | 5 | 1 | 3 | 14 |
| F2.2 | Gym Open-Days Calendar | R2 | 5 | 5 | 1 | 3 | 14 |
| F2.3 | Automatic Missed-Day & Recoverability Engine | R2 | 5 | 5 | 3 | 3 | 16 |
| F2.4 | Manual Rest & Forced Overrides | R2 | 5 | 5 | 1 | 4 | 15 |
| F2.5 | Debug Day-Simulation Utilities | R2 | 5 | 5 | 2 | 4 | 16 |
| F3.1 | Exercise Compendium Target Muscles | R3 | 5 | 5 | 3 | 4 | 17 |
| F3.2 | Continuous Live Muscle Volume Tracking | R3 | 5 | 5 | 3 | 4 | 17 |
| F3.3 | End-of-Session & Muscle Volume Summaries | R3 | 5 | 5 | 2 | 4 | 16 |
| F4.1 | Guided Sequential Routine Builder | R4 | 5 | 5 | 2 | 3 | 15 |
| F4.2 | Preset Auto-Ordering & Manual Reorder | R4 | 5 | 5 | 2 | 2 | 14 |
| F5.1 | Set Types (`Serie`, `Calentamiento`, `Aproximación`) | R5 | 5 | 5 | 3 | 3 | 16 |
| F5.2 | Failure (`fallo`), RIR & RM Tracking | R5 | 5 | 5 | 3 | 4 | 17 |
| F5.3 | PR Achievement Notifications & Badges | R5 | 5 | 5 | 2 | 3 | 15 |
| F5.4 | Weight Progression Charts | R5 | 5 | 5 | 3 | 3 | 16 |
| F6.1 | Rich Daily & Session Notes | R6 | 5 | 5 | 2 | 3 | 15 |
| F6.2 | Goals Tied to Routines or Exercises | R6 | 5 | 5 | 4 | 4 | 18 |
| F6.3 | Hybrid Alternative Exercises | R6 | 5 | 5 | 3 | 3 | 16 |
| F7.1 | Offline-First, Fast, Zero Data Collection | R7 | 5 | 5 | 1 | 4 | 15 |
| F8.1 | Automated Tests + Motorola ADB Verification | R8 | 5 | 5 | 1 | 2 | 13 |
| **Totals** | **All 24 Survey Features (`F1.1`–`F8.1`)** | **R1–R8** | **120** | **120** | **24 cases (48 pair slots)** | **12 scenarios** | **276 distinct cases** |

---

## Tier 1 — Core Functional Cases (120 Cases)

| Test ID | Feature | Title | Preconditions | Inputs / Steps | Concrete Expected Assertions (Non-Tautological) | Channel |
|---|---|---|---|---|---|---|
| T1-F1.1-01 | F1.1 | Main panel renders without bottom `NavigationBar` | Onboarding complete | Open `HomePanelScreen` and audit `ui/*.kt` | 0 `NavigationBar`/`NavigationBarItem` nodes in bottom 15% of XML; 0 occurrences in source | `Static-Audit`, `ADB-UIAutomator` |
| T1-F1.1-02 | F1.1 | Main panel is vertically scrollable card stack | Onboarding complete | Scroll down on `HomePanelScreen` | Lower cards (`Objetivos`, `Ajustes`) enter viewport bounds and report `clickable=true` | `ADB-UIAutomator` |
| T1-F1.1-03 | F1.1 | Card navigation pushes child screen onto route stack | On `HomePanelScreen` | Tap Routine Groups card | `RoutineGroupsScreen` title and weekday slots render | `ADB-UIAutomator` |
| T1-F1.1-04 | F1.1 | Back navigation returns from child screen to `HomePanelScreen` | On `RoutineGroupsScreen` | Press system Back (`KEYCODE_BACK`) | Returns to `HomePanelScreen` (`Rutina de hoy` visible) without exiting app | `ADB-UIAutomator` |
| T1-F1.1-05 | F1.1 | Active workout banner/pill on Hero card resumes active session | Active workout exists in DB | Navigate Home, tap resume CTA on Hero card | Opens `WorkoutScreen` with preserved workout title and existing sets | `ADB-UIAutomator` |
| T1-F1.2-01 | F1.2 | `Theme.kt` defines M3 tonal `surfaceContainer*` roles & expressive `Shapes` | Source present | Inspect `Theme.kt` | Defines `surfaceContainer*` tonal tokens, rounded `Shapes`, and custom `Typography` | `Static-Audit` |
| T1-F1.2-02 | F1.2 | `GymTheme` applied at `MainActivity` root | App launched | Inspect main panel UI hierarchy | M3 surface hierarchy renders cleanly with zero unstyled fallback crash | `ADB-UIAutomator` |
| T1-F1.2-03 | F1.2 | Primary Hero card uses elevated rounded shape & pill CTA | On `HomePanelScreen` | Inspect Hero card bounds in XML | Hero card width > 85% of screen width; primary CTA node is clickable and inside card bounds | `ADB-UIAutomator` |
| T1-F1.2-04 | F1.2 | Filter/tag chips render with distinct selected vs unselected state | On `ExercisesScreen` | Tap `Pecho` filter chip | Chip selected state changes and displayed exercise count updates to chest subset | `ADB-UIAutomator` |
| T1-F1.2-05 | F1.2 | `AnimatedContent` transition between screens completes without crash | On `HomePanelScreen` | Open and back out of 3 distinct cards sequentially | Zero ANRs/crashes; each destination screen header renders cleanly | `ADB-UIAutomator` |
| T1-F1.3-01 | F1.3 | Top button `Ejercicios` visible at top of `HomePanelScreen` | Onboarding complete | Inspect XML bounds of `Ejercicios` button | Button center sits in top 25% of screen (`cy < 0.25 * screen_h`) | `ADB-UIAutomator` |
| T1-F1.3-02 | F1.3 | Tapping top `Ejercicios` button opens Exercise Compendium | On `HomePanelScreen` | Tap top `Ejercicios` button | Opens `ExercisesScreen` displaying seeded exercises (`32` built-in exercises) | `ADB-UIAutomator` |
| T1-F1.3-03 | F1.3 | Today Hero card displays scheduled routine name for today | `Push Day` scheduled for today's weekday | View `HomePanelScreen` | Hero card displays `Push Day` and scheduled exercise preview | `ADB-UIAutomator` |
| T1-F1.3-04 | F1.3 | Tapping Hero card CTA starts today's scheduled routine | No active workout; routine scheduled today | Tap `Iniciar` on Hero card | Opens `WorkoutScreen` titled with today's routine and pre-populated exercises | `ADB-UIAutomator` |
| T1-F1.3-05 | F1.3 | Hero card offers quick fallback to `Entreno Libre` on rest day | Today slot is rest (`routineId == null`) | View `HomePanelScreen` | Displays rest-day state and `Entreno Libre` / override action | `ADB-UIAutomator` |
| T1-F1.4-01 | F1.4 | Card opens Routine Groups & Calendar (`RoutineGroupsScreen`) | On `HomePanelScreen` | Tap Routine Groups card | Displays routine groups list and Mon–Sun slot assignments | `ADB-UIAutomator` |
| T1-F1.4-02 | F1.4 | Card opens Guided Routine Builder (`RoutineBuilderScreen`) | On `HomePanelScreen` | Tap Routine Builder card | Displays sequential muscle-group picker | `ADB-UIAutomator` |
| T1-F1.4-03 | F1.4 | Card opens History & Charts (`HistoryScreen`) | On `HomePanelScreen` | Tap History card | Displays workout history list and chart section | `ADB-UIAutomator` |
| T1-F1.4-04 | F1.4 | Card opens Goals (`GoalsScreen`) | On `HomePanelScreen` | Tap Goals card | Displays active goals list and create-goal CTA | `ADB-UIAutomator` |
| T1-F1.4-05 | F1.4 | Cards open Settings (`SettingsScreen`) & Daily Notes | On `HomePanelScreen` | Tap Settings card, return, tap Daily Notes action | `SettingsScreen` opens and Daily Notes input dialog opens cleanly | `ADB-UIAutomator` |
| T1-F1.5-01 | F1.5 | Fresh launch presents `OnboardingScreen` | `onboardingCompleted = false` | Launch app cleanly | Displays `Español` & `English` language choices and gym open-day toggles | `ADB-UIAutomator` |
| T1-F1.5-02 | F1.5 | `UserPreferencesEntity` defaults `language = AppLanguage.ES` | Fresh entity | Construct `UserPreferencesEntity()` | `language == AppLanguage.ES && !onboardingCompleted` | `JVM-Domain` |
| T1-F1.5-03 | F1.5 | Selecting `Español` + open days persists onboarding completion | On `OnboardingScreen` | Select `Español`, confirm open days, tap Continue | Navigates to `HomePanelScreen`; relaunch skips `OnboardingScreen` | `ADB-UIAutomator` |
| T1-F1.5-04 | F1.5 | Active UI copy is in Spanish | `language == AppLanguage.ES` | Inspect screens & source strings | Core Spanish tokens (`Ejercicios`, `Rutina de hoy`, `Historial`, `Objetivos`, `Ajustes`, `Calentamiento`, `Fallo`) present | `Static-Audit`, `ADB-UIAutomator` |
| T1-F1.5-05 | F1.5 | Language selector accessible and persisted in `SettingsScreen` | Onboarding complete | Open `SettingsScreen` | Shows `Español` selected and persists updated choice | `ADB-UIAutomator` |
| T1-F2.1-01 | F2.1 | Create 3-day group (Mon/Wed/Fri routines, rest on others) | 3 routines created | Create group + 7 `RoutineGroupSlotEntity` rows | Exactly 3 slots have non-null `routineId`; 4 slots have `routineId == null` | `JVM-Domain` |
| T1-F2.1-02 | F2.1 | Create second 4-day group & switch `activeRoutineGroupId` | Group A active | Create Group B and set active | `activeRoutineGroupId == B.id`; scheduler evaluates Group B slots | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F2.1-03 | F2.1 | Edit weekday slot in existing routine group | Group A exists | Reassign Wednesday (`dayOfWeekIso=3`) to Routine 2 | Wed slot returns Routine 2 without altering Mon/Fri slots | `ADB-UIAutomator` |
| T1-F2.1-04 | F2.1 | Delete inactive routine group without deleting shared routines | Groups A and B exist | Delete inactive Group B | Group B deleted; underlying `RoutineEntity` rows remain intact | `ADB-UIAutomator` |
| T1-F2.1-05 | F2.1 | `SeedCatalog` provides default starter `RoutineGroup` + starter routines | Fresh `SeedCatalog` | Inspect default seed methods | Provides >=1 default `RoutineGroup` and >=3 starter routines | `JVM-Domain` |
| T1-F2.2-01 | F2.2 | Recurring open-days bitmask Mon–Fri (`0b0011111`) | `UserPreferencesEntity` | Check `isGymOpenOn(1..7)` with `openDaysMask = 0b0011111` | Days 1..5 return `true`; days 6..7 return `false` | `JVM-Domain` |
| T1-F2.2-02 | F2.2 | Toggle recurring open weekdays in UI persists across restart | On `SettingsScreen` | Toggle Saturday/Sunday open state, force-stop, relaunch | Updated open-day state persists in Settings/Calendar | `ADB-UIAutomator` |
| T1-F2.2-03 | F2.2 | Per-date `GYM_CLOSED` override closes only that date | Mon–Fri open | Add `GYM_CLOSED` on this Wednesday | This Wednesday evaluated closed; next week's Wednesday remains open | `JVM-Domain` |
| T1-F2.2-04 | F2.2 | Per-date `GYM_OPEN_SPECIAL` override opens a closed Sunday | Sunday closed in mask | Add `GYM_OPEN_SPECIAL` on this Sunday | `remainingOpenDaysCount` increases by 1 and includes Sunday | `JVM-Domain` |
| T1-F2.2-05 | F2.2 | Single-bit masks `1 shl (iso-1)` map 1:1 to ISO `1..7` | ISO weekdays `1..7` | Evaluate `UserPreferencesEntity(openDaysMask = 1 shl (iso - 1))` | Only weekday `iso` returns `true`; all other 6 weekdays return `false` | `JVM-Domain` |
| T1-F2.3-01 | F2.3 | All planned sessions up to today completed -> `ON_TRACK` | Mon done; today Wed | Evaluate `AdaptiveScheduler.evaluateWeek` on Wed | `status == ON_TRACK`, `missedSlots.isEmpty()`, `suggestedRoutineId == wedRoutineId` | `JVM-Domain` |
| T1-F2.3-02 | F2.3 | Missed Tue recoverable on Wed rest -> `RECOVERABLE_WITHOUT_REST` | Mon done, Tue missed, Wed rest | Evaluate on Wed | `status == RECOVERABLE_WITHOUT_REST`, `suggestedRoutineId == tueRoutineId` | `JVM-Domain` |
| T1-F2.3-03 | F2.3 | Missed sessions > remaining open days -> `IMPOSSIBLE_NO_OPEN_DAYS` | Mon & Wed missed; Fri open (1 open day, 3 pending) | Evaluate on Fri | `status == IMPOSSIBLE_NO_OPEN_DAYS`, `remainingOpenDaysCount == 1`, `pendingSessionsCount == 3` | `JVM-Domain` |
| T1-F2.3-04 | F2.3 | Suggests smaller fallback group when active group is impossible | 4-day impossible + 2-day group feasible | Evaluate `AdaptiveScheduler.evaluateWeek` | `suggestedFallbackGroupId` equals the feasible 2-day group ID | `JVM-Domain` |
| T1-F2.3-05 | F2.3 | Completing missed routine on recovery day clears deficit | Tue routine completed on Wed | Evaluate on Thu | Tue no longer appears in `missedSlots` | `JVM-Domain` |
| T1-F2.4-01 | F2.4 | `REST_MANUAL` marks scheduled training day as `REST_DAY` | Today Push scheduled | Apply `REST_MANUAL` override for today | `status == REST_DAY` and `suggestedRoutineId == null` | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F2.4-02 | F2.4 | `SKIPPED_MISSED` clears missed-day penalty | Mon missed | Apply `SKIPPED_MISSED` on Monday's `epochDay` | Monday removed from `missedSlots`; `pendingSessionsCount` decreases by 1 | `JVM-Domain` |
| T1-F2.4-03 | F2.4 | `FORCED_ROUTINE` overrides today's suggestion | Today rest or Push scheduled | Apply `FORCED_ROUTINE(pullId)` for today | `suggestedRoutineId == pullId` | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F2.4-04 | F2.4 | Force routine group switch updates active group immediately | Group A active | Force switch to Group B | `activeRoutineGroupId == B.id` and Hero schedule updates to Group B | `ADB-UIAutomator` |
| T1-F2.4-05 | F2.4 | Removing manual override restores automatic schedule | `REST_MANUAL` active today | Remove today's `DayOverrideEntity` | Restores originally scheduled routine ID | `JVM-Domain` |
| T1-F2.5-01 | F2.5 | `AppClock.today()` with offset `0` matches `LocalDate.now()` | Offset `0` | Call `today()` and `todayEpochDay()` | Equals system `LocalDate.now()` and `LocalDate.now().toEpochDay()` | `JVM-Domain` |
| T1-F2.5-02 | F2.5 | `AppClock.today()` with offset `+3` equals `LocalDate.now().plusDays(3)` | Offset `+3` | Call `today()` | Equals base date `+ 3` days | `JVM-Domain` |
| T1-F2.5-03 | F2.5 | `AppClock.nowMillis()` shifts by `offsetDays * 86_400_000L` | Offset `+2` vs `0` | Compare `nowMillis()` | Delta equals `2 * 86_400_000L` | `JVM-Domain` |
| T1-F2.5-04 | F2.5 | Settings UI `+1 día` / `Resetear` updates simulated date label | On `SettingsScreen` | Tap `+1 día`, verify date, tap `Resetear` | Displayed simulated date advances +1 day then returns to real date | `ADB-UIAutomator` |
| T1-F2.5-05 | F2.5 | `debugDayOffsetDays` persists across app restart | Offset `+2` set | Force-stop and relaunch | Settings & scheduler retain `+2` day offset | `ADB-UIAutomator` |
| T1-F3.1-01 | F3.1 | All 32 built-in exercises have non-empty `primaryMuscles` | `SeedCatalog.builtInExercises()` | Parse `primaryMuscles` for all 32 entries | Every exercise yields >=1 valid `MuscleGroup` enum value | `JVM-Domain` |
| T1-F3.1-02 | F3.1 | Compound exercises define realistic `secondaryMuscles` | `SeedCatalog` | Inspect `bench_press`, `back_squat`, `barbell_row`, `deadlift` | Each defines >=1 distinct valid secondary `MuscleGroup` | `JVM-Domain` |
| T1-F3.1-03 | F3.1 | Compendium & `ExerciseDetailDialog` show primary & secondary muscles | On `ExercisesScreen` | Tap `Press de Banca (Barra)` | Detail dialog renders primary `Pecho` and secondary `Tríceps`, `Hombros` | `ADB-UIAutomator` |
| T1-F3.1-04 | F3.1 | All 32 GIFs exist with valid `GIF89a`/`GIF87a` headers and match `SeedCatalog` | Assets & `SeedCatalog.kt` | Run `verify_static_and_assets.py` | 32/32 valid GIF files present and matched 1:1 to seeded `gifAsset` slugs | `Static-Audit` |
| T1-F3.1-05 | F3.1 | Muscle filter chips & search filter compendium accurately | On `ExercisesScreen` | Select `Espalda`, enter `"remo"` | Only matching back row exercises render | `ADB-UIAutomator` |
| T1-F3.2-01 | F3.2 | 1 working set (`80x10`) on `bench_press` updates `VolumeCalculator` | `bench_press` mapped | Complete `80 kg x 10` `WORKING` set | `totalWorkingSets == 1`, `totalVolumeKg == 800.0`, `CHEST == 1.0` eff sets, `TRICEPS == 0.5` eff sets | `JVM-Domain` |
| T1-F3.2-02 | F3.2 | Live volume bar in `WorkoutScreen` displays updated kg & muscles | Active workout | Complete `60 kg x 8` working set | Live volume bar displays `480 kg` and affected muscles | `ADB-UIAutomator` |
| T1-F3.2-03 | F3.2 | Unchecking completed set decrements live volume immediately | 1 completed working set | Uncheck completion box | `totalWorkingSets == 0`, `totalVolumeKg == 0.0` | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F3.2-04 | F3.2 | Two exercises hitting `TRICEPS` (indirect + direct) aggregate `1.5` effective sets | `bench_press` + `tricep_pushdown` | Complete 1 working set of each | `TRICEPS`: `directSets == 1`, `indirectSets == 1`, `effectiveSets == 1.5` | `JVM-Domain` |
| T1-F3.2-05 | F3.2 | Deleting completed set removes its volume immediately | 2 completed working sets | Delete 1 completed set | Total working kg drops by exact deleted `weightKg * reps` | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F3.3-01 | F3.3 | Finishing workout shows summary sheet with total kg, sets & muscle breakdown | Active workout >=2 completed sets | Tap `Finalizar`, confirm | End-of-session sheet displays exact total kg, working sets, and muscle rows | `ADB-UIAutomator` |
| T1-F3.3-02 | F3.3 | History workout card shows session & muscle volume breakdown | 1 finished workout | Open `HistoryScreen` and expand workout card | Displays total working sets, kg volume, and per-muscle breakdown | `ADB-UIAutomator` |
| T1-F3.3-03 | F3.3 | Weekly muscle volume aggregation sums across multiple sessions | 2 finished workouts in week | Aggregate weekly muscle volume | Each muscle's weekly sets and kg equal exact sum across both sessions | `JVM-Domain` |
| T1-F3.3-04 | F3.3 | Summary separates warmup/feeder counts from working sets | 1W + 1A + 2 Working sets | Inspect session volume summary | `totalWorkingSets == 2`, `warmupAndFeederSets == 2`, working kg excludes W/A | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F3.3-05 | F3.3 | Session & muscle summaries persist across restart | Workout finished | Force-stop, relaunch, open `HistoryScreen` | Exact session & muscle totals remain persisted | `ADB-UIAutomator` |
| T1-F4.1-01 | F4.1 | Step 1 lets user choose first muscle group (`Pecho`) | Open `RoutineBuilderScreen` | Select `Pecho` as stage 1 | Exercise picker filters to Chest exercises | `ADB-UIAutomator` |
| T1-F4.1-02 | F4.1 | Pick exercises for step 1, then advance to `Tríceps` | `bench_press` picked in step 1 | Advance to next muscle `Tríceps`, pick `tricep_pushdown` | Draft preserves `Pecho` block followed by `Tríceps` block in sequence | `ADB-UIAutomator` |
| T1-F4.1-03 | F4.1 | Saving guided routine persists `RoutineEntity` + `RoutineExerciseEntity` | `Pecho + Tríceps`, 3 exercises | Enter name and tap `Guardar` | Routine appears in list and launches with all 3 exercises in `WorkoutScreen` | `ADB-UIAutomator` |
| T1-F4.1-04 | F4.1 | Editing existing routine loads current exercises and saves in place | Routine exists | Edit routine, add 1 exercise, save | Routine updates in place without creating a duplicate routine | `ADB-UIAutomator` |
| T1-F4.1-05 | F4.1 | Guided builder supports >=3 sequential muscle stages | On `RoutineBuilderScreen` | Add `Pecho -> Hombros -> Tríceps` | All 3 muscle stages preserved in sequential order | `ADB-UIAutomator` |
| T1-F4.2-01 | F4.2 | `BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST` keeps muscle sequence with compounds first | `[CHEST, TRICEPS]` mixed | Call `RoutineOrderer.orderExercises` | All Chest precede Triceps; `bench_press` precedes `cable_fly` | `JVM-Domain` |
| T1-F4.2-02 | F4.2 | `COMPOUNDS_FIRST_GLOBAL` puts all compounds before isolations | Mixed compounds & isolations | Call `RoutineOrderer(COMPOUNDS_FIRST_GLOBAL)` | Every `COMPOUND` precedes every `ISOLATION` regardless of muscle | `JVM-Domain` |
| T1-F4.2-03 | F4.2 | `ALTERNATING_MUSCLES` interleaves exercises across muscles | 2 Chest + 2 Back exercises | Call `RoutineOrderer(ALTERNATING_MUSCLES)` | Adjacent items alternate muscles (`CHEST, BACK, CHEST, BACK`) | `JVM-Domain` |
| T1-F4.2-04 | F4.2 | `MANUAL` preset preserves input order and UI move up/down swaps neighbors | `[A, B, C]` | Move `B` up in UI / `MANUAL` preset | Order `[B, A, C]` persists on save | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F4.2-05 | F4.2 | Custom `defaultSets` & `restSeconds` persist into `RoutineExerciseEntity` | `defaultSets=4, restSeconds=120` | Save and start routine | Workout generates 4 sets for exercise and uses 120s rest | `ADB-UIAutomator` |
| T1-F5.1-01 | F5.1 | Cycle `SetType` across `WORKING` (`Serie`), `WARMUP` (`Calentamiento`), `FEEDER` (`Aproximación`) | Active set row | Cycle set type control | Label and state cycle `WORKING -> WARMUP -> FEEDER -> WORKING` | `ADB-UIAutomator` |
| T1-F5.1-02 | F5.1 | `isWarmup` stays synced (`isWarmup == (setType == SetType.WARMUP)`) | `WorkoutSetEntity` | Call `withSetType(WARMUP/FEEDER/WORKING)` | `WARMUP -> isWarmup=true`; `FEEDER` & `WORKING -> isWarmup=false` | `JVM-Domain` |
| T1-F5.1-03 | F5.1 | `WARMUP`/`FEEDER` sets excluded from working rest timer & PRs | Prior max 60x5; active set 80x5 | Mark `WARMUP` / `FEEDER` and complete | `PrDetector.evaluateSet` returns `null`; no working PR/volume triggered | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F5.1-04 | F5.1 | Set labels show `W`/`C`/`A` tags and sequential `1, 2` for working sets | 1W + 1A + 2 Working sets | Inspect `WorkoutScreen` set labels | Warmup/feeder tagged distinctly; working sets numbered `1, 2` | `ADB-UIAutomator` |
| T1-F5.1-05 | F5.1 | `SetType` persists in Room and renders in `HistoryScreen` | Finished workout w/ W+A+Working | Open `HistoryScreen` and expand | Persisted set types render accurately per set | `ADB-UIAutomator` |
| T1-F5.2-01 | F5.2 | Toggling `Fallo` sets `reachedFailure=true` and `rir=0` | Active working set | Tap `Fallo` toggle | `reachedFailure == true && rir == 0` | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F5.2-02 | F5.2 | Entering `RIR = 2` sets `rir=2` and `reachedFailure=false` | Active working set | Enter `2` in RIR input | `rir == 2 && !reachedFailure` | `ADB-UIAutomator` |
| T1-F5.2-03 | F5.2 | Live e1RM (`WorkoutMath.estimatedOneRepMax`) displays for completed working set | `100 kg x 6` | Complete working set | `estimatedOneRepMax(100.0, 6) == 120.0` (`120 kg`) | `JVM-Domain`, `ADB-UIAutomator` |
| T1-F5.2-04 | F5.2 | Recording explicit `manualRmKg` persists and displays in History | `manualRmKg = 115.0` | Finish workout and expand in History | `115 kg` manual RM displayed alongside set | `ADB-UIAutomator` |
| T1-F5.2-05 | F5.2 | Toggling `Fallo` off allows setting `RIR = 1` | `reachedFailure == true` | Toggle `Fallo` off, enter `1` in RIR | `reachedFailure == false && rir == 1` | `ADB-UIAutomator` |
| T1-F5.3-01 | F5.3 | Beating prior max weight triggers `WEIGHT_PR` or `BOTH` | Prior `80x5` | Call `PrDetector.evaluateSet(85x5)` | Returns non-null `PrResult` with type `WEIGHT_PR` or `BOTH` | `JVM-Domain` |
| T1-F5.3-02 | F5.3 | Beating prior e1RM via reps at same weight triggers `E1RM_PR` | Prior `80x5` (e1RM 93.3) | Call `PrDetector.evaluateSet(80x10)` (e1RM 106.7) | Returns `PrResult` with `E1RM_PR` | `JVM-Domain` |
| T1-F5.3-03 | F5.3 | `WorkoutScreen` shows Spanish PR banner/snackbar + set `PR` badge | Prior `60x8` | Complete `70x8` working set in UI | Spanish PR banner (`¡Nuevo PR!`) and set `PR` badge become visible | `ADB-UIAutomator` |
| T1-F5.3-04 | F5.3 | Equal weight & equal e1RM does NOT trigger PR | Prior `80x5` | Call `PrDetector.evaluateSet(80x5)` | Returns `null` | `JVM-Domain` |
| T1-F5.3-05 | F5.3 | New PR updates `bestPrByExercise` in `ExercisesScreen` & detail dialog | PR workout finished | Open `ExercisesScreen` | Exercise displays updated `PR ... kg` badge | `ADB-UIAutomator` |
| T1-F5.4-01 | F5.4 | `HistoryScreen` renders Compose `Canvas` progression chart for >=2 sessions | >=2 sessions for exercise | Open `HistoryScreen`, select exercise | Chart canvas and metric toggles (`Peso máx`, `1RM est.`, `Volumen`) render | `ADB-UIAutomator` |
| T1-F5.4-02 | F5.4 | Switching metric (`Peso máx` / `1RM est.` / `Volumen`) updates values | 3 sessions logged | Tap each metric chip sequentially | Displayed peak/latest chart values match selected metric | `ADB-UIAutomator` |
| T1-F5.4-03 | F5.4 | Chart excludes warmup/feeder sets from Max Weight & e1RM series | Warmup `100x5` + Working `60x8` | Compute progression series | Session max weight equals `60.0 kg`, not `100.0 kg` | `JVM-Domain` |
| T1-F5.4-04 | F5.4 | Weekly muscle volume summary renders in `HistoryScreen` | Completed workouts | Open `HistoryScreen` | Per-muscle weekly volume bars and totals visible | `ADB-UIAutomator` |
| T1-F5.4-05 | F5.4 | Switching exercise in chart picker updates plotted series | Data for Squat & Bench | Switch chart exercise selector to Squat | Chart title and series values update to Squat | `ADB-UIAutomator` |
| T1-F6.1-01 | F6.1 | Preset tags (`Dormí mal`, `Tomé pre-entreno`, etc.) selectable and saved | Active workout | Select 2 preset tags and save | `tagsCsv` persists both tags | `ADB-UIAutomator` |
| T1-F6.1-02 | F6.1 | Custom free-text note persists alongside tags | Active workout | Select `Dormí mal` + type `"Dolor leve"`, finish | Both tag and custom text appear in `HistoryScreen` | `ADB-UIAutomator` |
| T1-F6.1-03 | F6.1 | Standalone daily note (`workoutId = null`) saves for `todayEpochDay()` | No active workout | Add daily note from `HomePanelScreen` | Standalone note renders in `HistoryScreen` for today | `ADB-UIAutomator` |
| T1-F6.1-04 | F6.1 | Note tags & text preserve UTF-8 Spanish accents | Note dialog open | Enter Spanish accented text & save | Reopened note preserves exact UTF-8 characters | `ADB-UIAutomator` |
| T1-F6.1-05 | F6.1 | Multiple notes on same day retained without overwriting | 1 standalone + 1 workout note | Save both on same `logicalEpochDay` | Both notes remain persisted and visible in `HistoryScreen` | `ADB-UIAutomator` |
| T1-F6.2-01 | F6.2 | `GoalEvaluator` marks `REP_BASED` met (`3 sets x 8-12 reps`) | `REP_BASED` goal `3 x (8..12)` | Evaluate 3 completed working sets (`10, 9, 8` reps) | `completedTargetSets == 3 && isMet == true` | `JVM-Domain` |
| T1-F6.2-02 | F6.2 | `GoalEvaluator` marks `RIR_BASED` met (`3 sets @ RIR <= 2`) | `RIR_BASED` goal `RIR<=2`, `8..12` | Evaluate sets `(rir=1, rir=2, reachedFailure=true)` | `completedTargetSets == 3 && isMet == true` | `JVM-Domain` |
| T1-F6.2-03 | F6.2 | Create exercise-scoped & routine-scoped goals in `GoalsScreen` | On `GoalsScreen` | Create 1 exercise goal + 1 routine goal, restart app | Both goals persist and display scope/target details | `ADB-UIAutomator` |
| T1-F6.2-04 | F6.2 | Live goal progress chips update in `WorkoutScreen` | Active goal `3 sets` | Complete 2nd then 3rd qualifying set | Progress chip updates `2/3` -> `3/3` met state | `ADB-UIAutomator` |
| T1-F6.2-05 | F6.2 | Delete/deactivate goal removes it from active list & workout | 1 active goal | Delete or deactivate goal | Removed from active goals and live workout chips | `ADB-UIAutomator` |
| T1-F6.3-01 | F6.3 | `AlternativeExerciseEngine` ranks explicit `alternativeSlugs` + same primary muscle highest | `bench_press` occupied | Call `rankAlternatives` | Top `autoSuggestions` are chest compound presses; `bench_press` excluded | `JVM-Domain` |
| T1-F6.3-02 | F6.3 | Excludes exercises already in active workout from `autoSuggestions` | `incline_db_press` in workout | Call `rankAlternatives` | `incline_db_press` omitted from `autoSuggestions` | `JVM-Domain` |
| T1-F6.3-03 | F6.3 | `manualCatalog` supports query + muscle filter independently | Full 32-exercise catalog | Filter `"mancuerna"` + `MuscleGroup.CHEST` | Returns only matching dumbbell chest exercises | `JVM-Domain` |
| T1-F6.3-04 | F6.3 | Swapping occupied exercise in `WorkoutScreen` preserves `replacedFromExerciseId` | Active `bench_press` | Swap to `incline_db_press` | Pending sets swap cleanly and track `replacedFromExerciseId = bench_press.id` | `ADB-UIAutomator` |
| T1-F6.3-05 | F6.3 | Mid-exercise swap preserves completed sets on original exercise | 1 completed + 2 pending sets | Swap remaining pending sets to `push_up` | Completed `bench_press` set stays intact; remaining sets become `push_up` | `ADB-UIAutomator` |
| T1-F7.1-01 | F7.1 | Source `AndroidManifest.xml` has 0 `<uses-permission>` tags | Source manifest | Run `verify_static_and_assets.py` | 0 `<uses-permission>` or `<uses-permission-sdk-23>` tags | `Static-Audit` |
| T1-F7.1-02 | F7.1 | Merged manifest has 0 network/privacy permissions (`INTERNET`, `AD_ID`, etc.) | Debug build merged manifest | Run `verify_static_and_assets.py` | Only `com.gymapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` allowed | `Static-Audit` |
| T1-F7.1-03 | F7.1 | Gradle catalogs/scripts declare 0 network/analytics/telemetry libraries | `libs.versions.toml`, `*.gradle.kts` | Run `verify_static_and_assets.py` | 0 forbidden network/telemetry dependencies declared | `Static-Audit` |
| T1-F7.1-04 | F7.1 | Kotlin/Java sources under `app/src/main/` have 0 network/HTTP/telemetry imports or APIs | App sources | Run `verify_static_and_assets.py` | 0 forbidden imports, socket/HTTP calls, or WebView APIs | `Static-Audit` |
| T1-F7.1-05 | F7.1 | Full end-to-end flows work in Airplane Mode / Wi-Fi off on Motorola | Device network disabled | Run E2E flows on Motorola | All 32 GIFs, logging, adaptive schedule, and charts work offline | `ADB-UIAutomator` |
| T1-F8.1-01 | F8.1 | `./gradlew.bat testDebugUnitTest` passes 100% (exit code 0) | Full repo | Run `./gradlew.bat testDebugUnitTest` | Exit code `0`, zero test failures or skipped tests | `JVM-Domain` |
| T1-F8.1-02 | F8.1 | `./gradlew.bat assembleDebug` produces `app-debug.apk` >= 1 MB | Full repo | Run Gradle + `verify_static_and_assets.py --require-apk` | `app/build/outputs/apk/debug/app-debug.apk` exists and `>= 1,000,000` bytes | `Static-Audit` |
| T1-F8.1-03 | F8.1 | `adb devices` shows Motorola `device` online (`192.168.1.98:44053` or USB) | Device connected | Run `adb devices -l` | Target serial listed in `device` state | `ADB-UIAutomator` |
| T1-F8.1-04 | F8.1 | `adb install -r app/build/outputs/apk/debug/app-debug.apk` succeeds | APK & online device | Execute `adb install -r -d` | Output contains `Success` | `ADB-UIAutomator` |
| T1-F8.1-05 | F8.1 | `tools/e2e/adb_e2e_verify.py` passes all UI-Automator assertions | Installed APK | Execute `python tools/e2e/adb_e2e_verify.py` | Exit code `0` across all 6 flows; zero fatal exceptions in logcat | `ADB-UIAutomator` |

---

## Tier 2 — Boundary, Corner & Negative Cases (120 Cases)

| Test ID | Feature | Title | Preconditions | Inputs / Steps | Concrete Expected Assertions (Non-Tautological) | Channel |
|---|---|---|---|---|---|---|
| T2-F1.1-01 | F1.1 | Repeated Back on `HomePanelScreen` does not return to Onboarding | Onboarding complete | Trigger `BackHandler` from `HomePanelScreen` | Onboarding screen never reappears once `onboardingCompleted == true` | `ADB-UIAutomator` |
| T2-F1.1-02 | F1.1 | Rapid double-tap on main panel card does not push duplicate destinations | On `HomePanelScreen` | Rapidly double-tap History card | A single Back press returns directly to `HomePanelScreen` | `ADB-UIAutomator` |
| T2-F1.1-03 | F1.1 | Recomposition/rotation preserves current route | On `ExercisesScreen` | Rotate device orientation | Current screen remains `ExercisesScreen` without resetting to Home | `ADB-UIAutomator` |
| T2-F1.1-04 | F1.1 | Multi-level route chain unwinds cleanly | On `HomePanelScreen` | Navigate Home -> RoutineGroups -> RoutineBuilder -> Back x2 | Unwinds step-by-step back to `HomePanelScreen` | `ADB-UIAutomator` |
| T2-F1.1-05 | F1.1 | Process kill & relaunch with active workout restores Hero resume state | Active workout in DB | Force-stop `com.gymapp` and relaunch | `HomePanelScreen` shows active workout resume CTA with persisted sets | `ADB-UIAutomator` |
| T2-F1.2-01 | F1.2 | Font scale 1.3x does not push primary CTA off-screen | Font scale `1.3` | Render `HomePanelScreen` | Hero CTA stays within screen bounds and remains clickable | `ADB-UIAutomator` |
| T2-F1.2-02 | F1.2 | Narrow 360dp viewport renders cards without overlap | 360dp screen width | Dump XML on `HomePanelScreen` | Adjacent card bounds do not overlap (`card[i].y2 <= card[i+1].y1`) | `ADB-UIAutomator` |
| T2-F1.2-03 | F1.2 | Long routine title (>40 chars) in Hero card wraps/ellipsizes cleanly | 45-char routine title | View Hero card on `HomePanelScreen` | Title displays without clipping or hiding the start CTA | `ADB-UIAutomator` |
| T2-F1.2-04 | F1.2 | Tonal contrast on `WorkoutScreen` inputs remains readable | Active workout open | Inspect KG/REPS/RIR/RM editable nodes | All editable fields present, enabled, and focusable | `ADB-UIAutomator` |
| T2-F1.2-05 | F1.2 | Edge-to-edge padding avoids status bar overlap with top Exercise button | App launched | Inspect top `Ejercicios` button `y1` bound | `y1 >= statusBarHeight` and clickable | `ADB-UIAutomator` |
| T2-F1.3-01 | F1.3 | Hero card clears resume pill immediately when workout is discarded | Active workout open | Tap `Descartar`, return Home | Resume pill disappears; today's scheduled routine CTA restores | `ADB-UIAutomator` |
| T2-F1.3-02 | F1.3 | Hero card reflects closed-gym status (`GYM_CLOSED_TODAY`) | Today marked closed | View `HomePanelScreen` | Displays closed-gym status cleanly with manual override option | `ADB-UIAutomator` |
| T2-F1.3-03 | F1.3 | Hero card updates when debug clock advances +1 day | Debug offset `+1` | View `HomePanelScreen` | Scheduled routine updates from Day N to Day N+1 | `ADB-UIAutomator` |
| T2-F1.3-04 | F1.3 | Top `Ejercicios` button works while a workout is active | Active workout exists | Go Home, tap `Ejercicios`, press Back | Compendium opens and returns without discarding active workout | `ADB-UIAutomator` |
| T2-F1.3-05 | F1.3 | Hero card handles `NO_ACTIVE_GROUP` cleanly | `activeRoutineGroupId == null` | View `HomePanelScreen` | Prompts user to pick or create a routine group without crashing | `ADB-UIAutomator` |
| T2-F1.4-01 | F1.4 | History card summary matches persisted workout count | 2 completed workouts | Inspect History card subtitle | Subtitle reflects exact `2` completed sessions | `ADB-UIAutomator` |
| T2-F1.4-02 | F1.4 | Goals card badge updates on goal creation | 0 -> 1 active goal | Create 1 goal, return Home | Goals card badge/subtitle reflects `1` active goal | `ADB-UIAutomator` |
| T2-F1.4-03 | F1.4 | Standalone daily note from main panel appears in History | No active workout | Add daily note from Home, open History | Note renders under today's date in `HistoryScreen` | `ADB-UIAutomator` |
| T2-F1.4-04 | F1.4 | Routine Groups card reflects switched active group name | Switch active Group A -> B | Return to `HomePanelScreen` | Routine Groups card shows Group B as active | `ADB-UIAutomator` |
| T2-F1.4-05 | F1.4 | All 6+ views reachable cleanly after fresh DB seed | Fresh install | Complete onboarding, visit every card | Zero crashes, deadlocks, or missing routes | `ADB-UIAutomator` |
| T2-F1.5-01 | F1.5 | Onboarding handles 0 open days checked safely | On `OnboardingScreen` | Uncheck all 7 open days | Continue CTA disabled or shows Spanish validation without crashing | `ADB-UIAutomator` |
| T2-F1.5-02 | F1.5 | Switching language EN <-> ES in Settings updates compendium names | On `SettingsScreen` | Toggle EN -> ES and inspect `ExercisesScreen` | Names switch accurately (`Bench Press (Barbell)` <-> `Press de Banca (Barra)`) | `ADB-UIAutomator` |
| T2-F1.5-03 | F1.5 | Onboarding state survives app backgrounding | On `OnboardingScreen` | Background app 3s and resume | Remains on `OnboardingScreen` without bypassing setup | `ADB-UIAutomator` |
| T2-F1.5-04 | F1.5 | All 32 seed exercises have non-blank Spanish & English fields | `SeedCatalog.builtInExercises()` | Iterate all 32 entries | Non-blank `nameEs`, `nameEn`, `muscleGroupEs`, `instructionsEs` on all 32 | `JVM-Domain` |
| T2-F1.5-05 | F1.5 | Spanish diacritics (`á, é, í, ó, ú, ñ`) render without mojibake | Spanish active | Inspect source files & UIAutomator XML | Zero mojibake or replacement characters (``) | `Static-Audit`, `ADB-UIAutomator` |
| T2-F2.1-01 | F2.1 | Delete currently active routine group | Group A active | Delete Group A | Cleanly falls back to another group or `NO_ACTIVE_GROUP` without crash | `JVM-Domain`, `ADB-UIAutomator` |
| T2-F2.1-02 | F2.1 | Group with all 7 slots rest (`routineId=null`) | 7 rest slots | Evaluate `AdaptiveScheduler` | `status == REST_DAY`, `pendingSessionsCount == 0` | `JVM-Domain` |
| T2-F2.1-03 | F2.1 | 7-day group when gym open 5 days flags `IMPOSSIBLE_NO_OPEN_DAYS` on missed day | 7 routine slots, 5 open days | Miss 1 scheduled session | `status == IMPOSSIBLE_NO_OPEN_DAYS` | `JVM-Domain` |
| T2-F2.1-04 | F2.1 | Partial slot list (missing some weekdays) handled gracefully | Only Mon & Fri slots present | Evaluate `AdaptiveScheduler` | Unlisted weekdays treated as rest with zero exceptions | `JVM-Domain` |
| T2-F2.1-05 | F2.1 | Deleting a routine referenced by a slot cleans/nullifies slot safely | Routine 1 assigned to Mon | Delete Routine 1 | Evaluating Monday does not crash or reference dangling ID | `ADB-UIAutomator` |
| T2-F2.2-01 | F2.2 | `openDaysMask == 0` yields `remainingOpenDaysCount == 0` | `openDaysMask = 0` | Evaluate `AdaptiveScheduler` | `remainingOpenDaysCount == 0` and `GYM_CLOSED_TODAY` / `IMPOSSIBLE_NO_OPEN_DAYS` | `JVM-Domain` |
| T2-F2.2-02 | F2.2 | `openDaysMask == 0b1111111` (all 7 days open) | `openDaysMask = 127` | Evaluate all 7 weekdays | All 7 weekdays report open unless overridden | `JVM-Domain` |
| T2-F2.2-03 | F2.2 | Past `GYM_OPEN_SPECIAL` override does not inflate future open days | Override yesterday | Evaluate today | Yesterday excluded from `remainingOpenDaysCount` | `JVM-Domain` |
| T2-F2.2-04 | F2.2 | Upserting `GYM_OPEN_SPECIAL` over `GYM_CLOSED` on same `epochDay` replaces cleanly | Same `epochDay` | Upsert new `DayOverrideEntity` | Latest override replaces prior one without duplicate key error | `JVM-Domain` |
| T2-F2.2-05 | F2.2 | Out-of-range mask bits (`255`) ignored safely | `openDaysMask = 255` | Evaluate Mon..Sun (`1..7`) and `0`/`8` | Only bits `0..6` evaluated; `isGymOpenOn(0/8)` returns `false` | `JVM-Domain` |
| T2-F2.3-01 | F2.3 | `IMPOSSIBLE_NO_OPEN_DAYS` becomes `RECOVERABLE_WITHOUT_REST` via `GYM_OPEN_SPECIAL` | Fri 2 pending, 1 open day; add Sun special open | Re-evaluate on Fri | `remainingOpenDaysCount` increases +1; status flips to `RECOVERABLE_WITHOUT_REST` | `JVM-Domain` |
| T2-F2.3-02 | F2.3 | Closed today with 0 missed days -> `GYM_CLOSED_TODAY` | Sun closed, Mon–Sat on track | Evaluate on Sun | `status == GYM_CLOSED_TODAY` | `JVM-Domain` |
| T2-F2.3-03 | F2.3 | Unfinished workout (`finishedAt == null`) does not satisfy slot | Unfinished workout yesterday | Evaluate today | Yesterday remains missed/pending until `finishedAt != null` | `JVM-Domain` |
| T2-F2.3-04 | F2.3 | Last week's workouts do not satisfy this week's slots | Workout completed 7 days ago | Evaluate this Wednesday | This week's Monday slot remains pending if not completed this week | `JVM-Domain` |
| T2-F2.3-05 | F2.3 | Rest day with 0 missed days -> `REST_DAY` | Mon done, Tue rest | Evaluate on Tue | `status == REST_DAY`, `suggestedRoutineId == null` | `JVM-Domain` |
| T2-F2.4-01 | F2.4 | `FORCED_ROUTINE` on `GYM_CLOSED` day honors explicit force | Today `GYM_CLOSED` | Apply `FORCED_ROUTINE(id)` | `suggestedRoutineId == id` | `JVM-Domain` |
| T2-F2.4-02 | F2.4 | `FORCED_ROUTINE` with nonexistent `routineId` does not crash | `FORCED_ROUTINE(9999)` | Evaluate schedule | Handled cleanly without exception | `JVM-Domain` |
| T2-F2.4-03 | F2.4 | `SKIPPED_MISSED` on future date has no side effect | Override on tomorrow | Evaluate today | Today's `missedSlots` remain unchanged | `JVM-Domain` |
| T2-F2.4-04 | F2.4 | Toggling `REST_MANUAL` on then off is idempotent | Today normal | Set `REST_MANUAL` then clear | Final schedule state equals initial schedule state | `ADB-UIAutomator` |
| T2-F2.4-05 | F2.4 | `REST_MANUAL` today recalculates remaining open days accurately | 1 open day tomorrow | Set `REST_MANUAL` today | Today excluded from `remainingOpenDaysCount` | `JVM-Domain` |
| T2-F2.5-01 | F2.5 | Negative offset (`-7`) rewinds date cleanly | Offset `-7` | Call `AppClock.today()` | Equals base date minus 7 days | `JVM-Domain` |
| T2-F2.5-02 | F2.5 | Year rollover `2026-12-31 + 1 day` -> `2027-01-01` | Base `2026-12-31`, offset `+1` | Call `AppClock.today()` | Returns `LocalDate.of(2027, 1, 1)` | `JVM-Domain` |
| T2-F2.5-03 | F2.5 | Extreme offset (`+3650` days) avoids `Long` overflow | Offset `+3650` | Call `today()` & `nowMillis()` | Valid date +10 years and strictly positive epoch millis | `JVM-Domain` |
| T2-F2.5-04 | F2.5 | Workout completed under `+2` offset uses simulated timestamp | Offset `+2` | Finish workout | Stored `logicalEpochDay` and `finishedAt` match simulated `today() + 2` | `ADB-UIAutomator` |
| T2-F2.5-05 | F2.5 | Resetting clock to `0` immediately updates Hero card | Offset `+1 -> 0` | Reset clock in Settings, return Home | Hero card immediately reflects real today's routine | `ADB-UIAutomator` |
| T2-F3.1-01 | F3.1 | `primaryMuscles` and `secondaryMuscles` are disjoint (`∩ == ∅`) | `SeedCatalog` | Inspect all 32 built-in exercises | Zero overlap between `primaryMuscles` and `secondaryMuscles` | `JVM-Domain` |
| T2-F3.1-02 | F3.1 | Custom exercise with blank `primaryMuscles` falls back to `muscleGroup` | Custom exercise | Resolve target muscles | Resolves fallback muscle cleanly without exception | `JVM-Domain`, `ADB-UIAutomator` |
| T2-F3.1-03 | F3.1 | Invalid muscle CSV token ignored safely | `"CHEST,BAD_TOKEN"` | Call `MuscleGroup.parseCsv` | Returns `[MuscleGroup.CHEST]` without throwing | `JVM-Domain` |
| T2-F3.1-04 | F3.1 | Whitespace query shows all; unmatched query shows 0 count cleanly | On `ExercisesScreen` | Search `"   "` then `"zzzz"` | Whitespace shows full list; `"zzzz"` shows empty state without crash | `ADB-UIAutomator` |
| T2-F3.1-05 | F3.1 | All `alternativeSlugs` resolve to valid built-in slugs (no self-reference) | `SeedCatalog` | Validate all 32 `alternativeSlugs` | 100% resolve to existing built-in slugs; zero self-references | `JVM-Domain` |
| T2-F3.2-01 | F3.2 | `WARMUP` & `FEEDER` sets excluded from working kg & effective sets | 1W + 1A + 1 Working | Call `VolumeCalculator.computeSessionVolume` | `warmupAndFeederSets == 2`, `totalWorkingSets == 1` | `JVM-Domain` |
| T2-F3.2-02 | F3.2 | Bodyweight set (`0 kg x 12`) counts `directSets=1, 0.0 kg` | `push_up` `0x12` working | Call `computeSessionVolume` | `totalWorkingSets == 1`, `CHEST.directSets == 1`, `totalVolumeKg == 0.0` | `JVM-Domain` |
| T2-F3.2-03 | F3.2 | Set with `weightKg > 0, reps = 0` contributes `0.0 kg` | `100 kg x 0` completed | Call `computeSessionVolume` | `totalVolumeKg == 0.0` | `JVM-Domain` |
| T2-F3.2-04 | F3.2 | Empty set list returns zeroed summary | `emptyList()` | Call `computeSessionVolume` | `totalWorkingSets == 0`, `totalVolumeKg == 0.0`, `byMuscle.isEmpty()` | `JVM-Domain` |
| T2-F3.2-05 | F3.2 | Unknown `exerciseId` in set does not crash `VolumeCalculator` | `exerciseId = 9999L` | Call `computeSessionVolume` | Working totals computed safely without throwing | `JVM-Domain` |
| T2-F3.3-01 | F3.3 | Finishing workout with 0 completed sets shows `0` sets & `0 kg` | Empty active workout | Tap `Finalizar`, confirm | Displays `0` sets and `0 kg` cleanly with zero divide-by-zero | `ADB-UIAutomator` |
| T2-F3.3-02 | F3.3 | Warmup/feeder-only workout reports `0` working kg | 3 completed `WARMUP` sets | Compute session summary | `totalWorkingSets == 0`, `totalVolumeKg == 0.0` | `JVM-Domain` |
| T2-F3.3-03 | F3.3 | Discarding workout leaves zero entry in History or weekly muscle volume | Active workout with sets | Tap `Descartar` | History session count and weekly muscle totals remain unchanged | `ADB-UIAutomator` |
| T2-F3.3-04 | F3.3 | Negative weight/reps clamped/ignored so volume never goes negative | `weightKg = -10.0, reps = 5` | Compute volume summary | Total volume >= `0.0` | `JVM-Domain` |
| T2-F3.3-05 | F3.3 | Large session (`>50,000 kg`) formats without scientific notation | 50 sets x `100 kg x 10` | Format session volume | Formatted string contains `50000` (not `5.0E4`) | `JVM-Domain` |
| T2-F4.1-01 | F4.1 | Save disabled/rejected when routine name is blank | 2 exercises selected, name `""` | Attempt Save | Save blocked/rejected; zero nameless routine persisted | `ADB-UIAutomator` |
| T2-F4.1-02 | F4.1 | Save disabled/rejected when 0 exercises selected | Name `"Vacía"`, 0 exercises | Attempt Save | Save blocked/rejected; zero empty routine persisted | `ADB-UIAutomator` |
| T2-F4.1-03 | F4.1 | Muscle filter with 0 matches shows Spanish empty-state hint | Filter/query yields 0 exercises | Inspect picker | Friendly Spanish empty-state message displayed without crash | `ADB-UIAutomator` |
| T2-F4.1-04 | F4.1 | Toggling exercise off then back on avoids duplicate IDs | Pick, unpick, repick `bench_press` | Inspect draft exercise list | `bench_press` appears exactly once | `ADB-UIAutomator` |
| T2-F4.1-05 | F4.1 | Canceling/backing out discards unsaved draft | Unsaved draft with 3 exercises | Press Back / Cancel | Persisted routine count unchanged | `ADB-UIAutomator` |
| T2-F4.2-01 | F4.2 | Empty item list returns empty list for all 4 presets | `emptyList()` | Call `RoutineOrderer.orderExercises` for all 4 presets | Returns `emptyList()` without exception | `JVM-Domain` |
| T2-F4.2-02 | F4.2 | Single-item list returns `[A]` for all 4 presets | `[A]` | Call `RoutineOrderer.orderExercises` for all 4 presets | Returns `[A]` unchanged | `JVM-Domain` |
| T2-F4.2-03 | F4.2 | Moving first UP or last DOWN in manual UI is safe no-op | `[A, B]` | Tap Move Up on `A` and Move Down on `B` | Order remains `[A, B]` with zero `IndexOutOfBoundsException` | `ADB-UIAutomator` |
| T2-F4.2-04 | F4.2 | `ALTERNATING_MUSCLES` with skewed counts (4 Chest, 1 Back) places all 5 | 4 Chest + 1 Back | Call `RoutineOrderer(ALTERNATING_MUSCLES)` | Output size == `5`, contains all 5 items, terminates cleanly | `JVM-Domain` |
| T2-F4.2-05 | F4.2 | Unknown `exerciseId` in `RoutineDraftItem` preserved safely | Unmapped `exerciseId` | Call `RoutineOrderer` across all 4 presets | Output size == input size, zero `NoSuchElementException` | `JVM-Domain` |
| T2-F5.1-01 | F5.1 | Switching completed `WORKING` to `FEEDER` immediately subtracts kg from live volume | Completed `WORKING` `100x5` | Switch `SetType` to `FEEDER` | Live volume decreases by `500.0 kg` | `JVM-Domain`, `ADB-UIAutomator` |
| T2-F5.1-02 | F5.1 | Switching `WARMUP` back to `WORKING` restores kg & PR eligibility | Completed `WARMUP` `120x5` | Switch `SetType` to `WORKING` | Volume adds `600.0 kg` and PR detector evaluates the set | `JVM-Domain` |
| T2-F5.1-03 | F5.1 | `WorkoutMath.totalVolumeKg` excludes `isWarmup` and `setType != WORKING` | Mixed W/A/Working sets | Call `WorkoutMath.totalVolumeKg` | Sums only completed `WORKING` sets | `JVM-Domain` |
| T2-F5.1-04 | F5.1 | Adding set after `WARMUP` defaults new set to `WORKING` | Last set is `WARMUP` | Tap `Agregar Serie` | Newly added set has `SetType.WORKING` | `ADB-UIAutomator` |
| T2-F5.1-05 | F5.1 | `MIGRATION_2_3` maps legacy `isWarmup=true` -> `WARMUP`, `false` -> `WORKING` | `GymDatabase.kt` `MIGRATION_2_3` | Audit migration SQL | Backfills `setType` from `isWarmup` with zero data loss | `Static-Audit` |
| T2-F5.2-01 | F5.2 | Entering `RIR = 0` manually sets `reachedFailure = true` | Active working set | Enter `0` in RIR field | `reachedFailure` syncs to `true` | `ADB-UIAutomator` |
| T2-F5.2-02 | F5.2 | Negative or >10 RIR clamped/rejected safely | Active working set | Input `-1` or `15` | Value clamped to `0..10` or rejected cleanly without crash | `ADB-UIAutomator` |
| T2-F5.2-03 | F5.2 | `estimatedOneRepMax(140.0, 1)` returns exact `140.0` | `140 kg x 1` | Call `WorkoutMath.estimatedOneRepMax(140.0, 1)` | Returns exact `140.0` (not `144.67`) | `JVM-Domain` |
| T2-F5.2-04 | F5.2 | Blank/`0.0` `manualRmKg` saved as `null` | Blank RM field | Save set | `manualRmKg == null` | `ADB-UIAutomator` |
| T2-F5.2-05 | F5.2 | `Fallo` and `RIR` work with decimal weights (`62.5 kg`) | `62.5 kg x 8, Fallo` | Complete set | Volume `500.0 kg`, e1RM `79.17 kg` (`62.5 * (1 + 8/30)`) | `JVM-Domain`, `ADB-UIAutomator` |
| T2-F5.3-01 | F5.3 | Empty prior history does NOT trigger false PR | `priorSets = emptyList()` | Call `PrDetector.evaluateSet(60x10)` | Returns `null` (first-ever logged set is baseline, not PR alert) | `JVM-Domain` |
| T2-F5.3-02 | F5.3 | `WARMUP`/`FEEDER` heavier than prior max never triggers PR | Prior `60x5` | Call `PrDetector.evaluateSet(WARMUP 100x5)` | Returns `null` | `JVM-Domain` |
| T2-F5.3-03 | F5.3 | Incomplete set (`isCompleted=false`) never triggers PR | Prior `60x5` | Call `PrDetector.evaluateSet(100x5, isCompleted=false)` | Returns `null` | `JVM-Domain` |
| T2-F5.3-04 | F5.3 | Zero weight or zero reps never triggers PR | Prior `0x5` or valid prior | Call `PrDetector.evaluateSet(0x15)` | Returns `null` | `JVM-Domain` |
| T2-F5.3-05 | F5.3 | Unchecking a PR set clears its `PR` badge | Set just triggered PR | Uncheck completion box | `PR` badge removed from row | `ADB-UIAutomator` |
| T2-F5.4-01 | F5.4 | Zero completed workouts displays empty chart state (no divide-by-zero) | 0 completed workouts | Open `HistoryScreen` | Spanish empty-state message shown with zero crashes | `ADB-UIAutomator` |
| T2-F5.4-02 | F5.4 | Single data point renders cleanly (`size == 1`) | 1 completed session | Open progression chart | Renders 1 point cleanly without `size - 1 == 0` division error | `ADB-UIAutomator` |
| T2-F5.4-03 | F5.4 | Flat progression (`min == max`) avoids zero-range division | 3 sessions all `80 kg` | Render chart | Horizontal line renders cleanly without `NaN` | `ADB-UIAutomator` |
| T2-F5.4-04 | F5.4 | Wide range (`2.5 kg` to `250 kg`) scales without clipping | Sessions at `2.5 kg` and `250 kg` | Render chart | Labels and plotted points stay within canvas bounds | `ADB-UIAutomator` |
| T2-F5.4-05 | F5.4 | Sessions with only incomplete sets excluded from progression | Session has only `isCompleted=false` sets | Compute progression series | Excluded from series so no fake `0 kg` dip appears | `JVM-Domain` |
| T2-F6.1-01 | F6.1 | Blank text with 0 tags prevented from creating empty note | Empty note dialog | Tap Save with 0 tags and whitespace text | Zero blank `SessionNoteEntity` rows inserted | `ADB-UIAutomator` |
| T2-F6.1-02 | F6.1 | Toggling preset tag on then off removes it | Active note dialog | Tap `Dormí mal` twice, save | `Dormí mal` absent from saved `tagsCsv` | `ADB-UIAutomator` |
| T2-F6.1-03 | F6.1 | Long custom note (500 chars) saves and wraps cleanly | 500-char string | Save note & view in `HistoryScreen` | Full text persists and wraps without clipping/crash | `ADB-UIAutomator` |
| T2-F6.1-04 | F6.1 | Standalone note under `+3` debug offset uses simulated `logicalEpochDay` | Offset `+3` active | Create standalone note | Stored `logicalEpochDay == todayEpochDay + 3` | `ADB-UIAutomator` |
| T2-F6.1-05 | F6.1 | Deleting workout cascades/cleans linked note safely | Workout with linked note | Delete workout (`ON DELETE SET NULL` / cascade) | Zero orphan crashes when opening `HistoryScreen` | `Static-Audit`, `ADB-UIAutomator` |
| T2-F6.2-01 | F6.2 | `WARMUP`/`FEEDER` sets never satisfy `REP_BASED` or `RIR_BASED` goals | 3 `WARMUP` sets of `10` reps | Call `GoalEvaluator.evaluate` | `completedTargetSets == 0 && isMet == false` | `JVM-Domain` |
| T2-F6.2-02 | F6.2 | `RIR_BASED` with `targetRir=0` accepts `reachedFailure=true` when `rir==null` | `targetRir=0`, `reachedFailure=true`, `rir=null` | Call `GoalEvaluator.evaluate` | Set qualifies (`completedTargetSets == 1`) | `JVM-Domain` |
| T2-F6.2-03 | F6.2 | `RIR_BASED` rejects set when `rir==null && !reachedFailure` | `targetRir=2`, `rir=null`, `!reachedFailure` | Call `GoalEvaluator.evaluate` | `completedTargetSets == 0` | `JVM-Domain` |
| T2-F6.2-04 | F6.2 | Optional `targetWeightKg` filters lighter sets | `targetWeightKg=80.0`; set `70kg x 10` | Call `GoalEvaluator.evaluate` | `completedTargetSets == 0` | `JVM-Domain` |
| T2-F6.2-05 | F6.2 | `targetSets=0` or inverted rep range handled without divide-by-zero | `targetSets=0` or `min > max` | Call `GoalEvaluator.evaluate` | Returns clamped progress (`0f..1f`) without exception | `JVM-Domain` |
| T2-F6.3-01 | F6.3 | Custom exercise with blank `alternativeSlugs` falls back to `muscleGroup` | Custom Chest exercise | Call `AlternativeExerciseEngine.rankAlternatives` | Returns built-in Chest exercises cleanly | `JVM-Domain` |
| T2-F6.3-02 | F6.3 | All same-muscle exercises already in workout falls back gracefully | All Chest IDs in `alreadyInWorkoutIds` | Call `rankAlternatives` | Returns without crash; `manualCatalog` stays populated | `JVM-Domain` |
| T2-F6.3-03 | F6.3 | Different-equipment preference boosts non-machine alternatives when machine occupied | `leg_press` (Machine) | Call `rankAlternatives` | Free-weight quad alternatives rank ahead of machines | `JVM-Domain` |
| T2-F6.3-04 | F6.3 | Double swap (`A -> B -> C`) leaves zero orphan/duplicate sets | Active workout | Swap A -> B, then B -> C | Sequential set numbers maintained with zero duplicates | `ADB-UIAutomator` |
| T2-F6.3-05 | F6.3 | `occupiedExercise` never included in `autoSuggestions` or `manualCatalog` | `alreadyInWorkoutIds = emptySet()` | Call `rankAlternatives` | `occupiedExercise.id` absent from both `autoSuggestions` and `manualCatalog` | `JVM-Domain` |
| T2-F7.1-01 | F7.1 | Static GIF thumb cache avoids UI jank when flinging 32 exercises | On `ExercisesScreen` | Fling list up and down | Smooth local asset decode with zero ANRs | `ADB-UIAutomator` |
| T2-F7.1-02 | F7.1 | Room entities store zero PII/device IDs | `Entities.kt` | Audit entity columns | Zero email, phone, IMEI, advertising ID, or location columns | `Static-Audit` |
| T2-F7.1-03 | F7.1 | Cold start to first screen `< 3000 ms` | Force-stopped app | Run `adb shell am start -W -n com.gymapp/.MainActivity` | `TotalTime < 3000` ms and `Status: ok` | `ADB-UIAutomator` |
| T2-F7.1-04 | F7.1 | Zero hardcoded `http://` or `https://` endpoints in `app/src/main/java/` | Kotlin/Java sources | Run `verify_static_and_assets.py` | Zero remote URL string literals in source code | `Static-Audit` |
| T2-F7.1-05 | F7.1 | `GymDatabase` defines explicit `MIGRATION_2_3` preserving v2 data | `GymDatabase.kt` | Inspect `MIGRATION_2_3` | `MIGRATION_2_3` registered on `Room.databaseBuilder` | `Static-Audit` |
| T2-F8.1-01 | F8.1 | `pm clear com.gymapp` deterministically resets to `OnboardingScreen` | Installed APK | Run `adb shell pm clear com.gymapp` and launch | `OnboardingScreen` renders deterministically on launch | `ADB-UIAutomator` |
| T2-F8.1-02 | F8.1 | Logcat has zero `FATAL EXCEPTION` / ANR for `com.gymapp` across full run | Full ADB run | Run `adb logcat -d -s AndroidRuntime:E` | Zero `FATAL EXCEPTION` or ANR entries for `com.gymapp` | `ADB-UIAutomator` |
| T2-F8.1-03 | F8.1 | All JVM `@Test` methods contain non-tautological assertions | `app/src/test/` | Audit all test methods | Every test exercises real logic and asserts non-trivial state/values | `Static-Audit` |
| T2-F8.1-04 | F8.1 | `adb_e2e_verify.py` exits non-zero (`2`) with clear message when device missing | No ADB device online | Run `python tools/e2e/adb_e2e_verify.py --skip-install` | Exit code `2` with actionable device setup message and no traceback | `ADB-UIAutomator` |
| T2-F8.1-05 | F8.1 | `verify_static_and_assets.py` fails (exit `1`) when violations are present | Synthetic or unmigrated fixture | Run `--self-test` / `--mode full` on incomplete UI | Returns exit code `1` naming exact violation | `Static-Audit` |

---

## Tier 3 — Pairwise Cross-Feature Interactions (24 Cases)

| Test ID | Features | Pairwise Interaction | Preconditions | Inputs / Steps | Concrete Expected Assertions (Non-Tautological) | Channel |
|---|---|---|---|---|---|---|
| T3-PW-01 | `F1.3 x F2.3` | Hero card reflects `RECOVERABLE_WITHOUT_REST` & `IMPOSSIBLE_NO_OPEN_DAYS` | Active routine group & open-days calendar | Simulate missed day (recoverable) then close remaining open days (impossible) and open Home | Hero card first displays missed-day recovery routine CTA, then updates to impossible-schedule status + group-switch prompt | `ADB-UIAutomator` |
| T3-PW-02 | `F2.1 x F2.3` | Multi-group fallback suggestion when active group impossible | 4-day active group + 2-day group available | Miss 2 sessions leaving only 2 open days in week | `AdaptiveScheduler` returns `IMPOSSIBLE_NO_OPEN_DAYS` and sets `suggestedFallbackGroupId` to the 2-day group | `JVM-Domain` |
| T3-PW-03 | `F2.2 x F2.4` | `GYM_CLOSED` override + `FORCED_ROUTINE` on same day | Today marked `GYM_CLOSED` | Apply `FORCED_ROUTINE(pushId)` on same `epochDay` | `FORCED_ROUTINE` takes precedence so `suggestedRoutineId == pushId` without crashing | `JVM-Domain` |
| T3-PW-04 | `F2.5 x F2.3` | Debug clock advancing past missed open days triggers scheduler transitions | Mon/Wed/Fri group; Mon done | Advance `AppClock` from Mon -> Thu (missing Wed) -> Sat | Thu evaluates `RECOVERABLE_WITHOUT_REST`; Sat evaluates `IMPOSSIBLE_NO_OPEN_DAYS` | `JVM-Domain`, `ADB-UIAutomator` |
| T3-PW-05 | `F2.5 x F6.1` | Standalone daily note under simulated clock uses simulated `logicalEpochDay` | `debugDayOffsetDays = +3` | Save standalone note from Home, open History | Saved `SessionNoteEntity.logicalEpochDay == realToday + 3` and renders on `+3` date | `ADB-UIAutomator` |
| T3-PW-06 | `F1.5 x F3.1` | Language toggle ES<->EN updates compendium primary & secondary muscles | Compendium seeded | Toggle `ES -> EN -> ES` in Settings and view `ExercisesScreen` | Exercise names and primary/secondary muscle labels switch between `Pecho/Tríceps` and `Chest/Triceps` | `ADB-UIAutomator` |
| T3-PW-07 | `F3.1 x F4.1` | Guided builder step filters exercises by `primaryMuscles` | On `RoutineBuilderScreen` | Pick `Hombros` then `Tríceps` sequentially | Step 1 lists `overhead_press`/`lateral_raise`; Step 2 lists `tricep_pushdown`/`skullcrusher` | `ADB-UIAutomator` |
| T3-PW-08 | `F4.1 x F4.2` | Guided selection + `COMPOUNDS_FIRST_GLOBAL` auto-order -> manual tweak | Selected `cable_fly`, `tricep_pushdown`, `bench_press` | Apply `COMPOUNDS_FIRST_GLOBAL`, then manually swap 2nd/3rd | Auto-order places `bench_press` first; manual tweak updates order and persists | `JVM-Domain`, `ADB-UIAutomator` |
| T3-PW-09 | `F4.2 x F3.2` | `ALTERNATING_MUSCLES` routine accumulates live muscle volume accurately | 2 Chest + 2 Back exercises ordered alternating | Complete 1 working set per exercise in order | `VolumeCalculator` yields exact direct/indirect effective sets and kg for Chest, Back, Biceps, Triceps | `JVM-Domain` |
| T3-PW-10 | `F5.1 x F3.2` | `WARMUP` + `FEEDER` + `WORKING` sets update live muscle volume selectively | Active `bench_press` | Log 1 `WARMUP` (`40x10`), 1 `FEEDER` (`60x5`), 1 `WORKING` (`80x8`) | `warmupAndFeederSets == 2`, `totalWorkingSets == 1`, `totalVolumeKg == 640.0` | `JVM-Domain` |
| T3-PW-11 | `F5.1 x F5.3` | `FEEDER` set heavier than prior max yields no PR; subsequent `WORKING` does | Prior working max `80x5` | Complete `FEEDER 90x5`, then `WORKING 85x5` | `FEEDER` returns `null`; `WORKING 85x5` triggers `WEIGHT_PR` against `80x5` | `JVM-Domain` |
| T3-PW-12 | `F5.2 x F5.3` | `Fallo` high-rep set (`80x12` vs `90x5`) triggers `E1RM_PR` | Prior best `90x5` (e1RM `105.0`) | Log `80x12` with `Fallo` (`rir=0`, e1RM `112.0`) | `PrDetector` returns `E1RM_PR` (not `WEIGHT_PR`) with `112.0 > 105.0` | `JVM-Domain` |
| T3-PW-13 | `F5.2 x F6.2` | `Fallo` (`rir=0`) satisfies `RIR_BASED` goal (`targetRir <= 1`) | Goal `3 sets @ RIR<=1, 6..10 reps` | Complete 3 sets (`80x8` with `reachedFailure=true, rir=0`) | `GoalEvaluator` marks all 3 sets qualifying and `isMet == true` | `JVM-Domain` |
| T3-PW-14 | `F5.1 x F6.2` | `WARMUP`/`FEEDER` sets never advance `GoalEvaluator` | `REP_BASED` goal `2 x (8..12)` | Complete 2 `WARMUP` + 1 `FEEDER` sets of `10` reps | `completedTargetSets == 0`, `isMet == false` | `JVM-Domain` |
| T3-PW-15 | `F6.3 x F3.2` | Swapping occupied exercise recalculates live muscle volume for substitute | `bench_press` replaced by `incline_db_press` | Complete 1 set of `bench_press` (`80x8`), swap remaining to `incline_db_press` (`30x10`) | Live volume combines `bench_press` (`640 kg`) + `incline_db_press` (`300 kg`) = `940 kg` | `JVM-Domain`, `ADB-UIAutomator` |
| T3-PW-16 | `F6.3 x F5.4` | Replaced exercise keeps original chart/PR history isolated from substitute | Swapped `bench_press -> push_up` | Compute progression chart series for `bench_press` vs `push_up` | `push_up` working sets plot under `push_up` only, never polluting `bench_press` weight series | `JVM-Domain` |
| T3-PW-17 | `F6.3 x F6.2` | Alternative swap preserves routine-level goal tracking + `replacedFromExerciseId` | Routine-level `REP_BASED` goal active | Swap exercise and complete target sets on substitute | Routine goal counts substitute's qualifying sets and retains `replacedFromExerciseId` | `JVM-Domain` |
| T3-PW-18 | `F5.2 x F5.4` | `manualRmKg` + working sets plot accurate `Max Weight`/`e1RM` chart points | 2 workouts with working sets & `manualRmKg` | Compute `Max Weight`, `e1RM`, and `Volume` chart series | Points preserve chronological order, exact `max(weightKg)`, `max(e1RM)`, and session `volumeKg` | `JVM-Domain` |
| T3-PW-19 | `F3.3 x F5.4` | Session/muscle summaries align numerically with weekly muscle volume totals | 2 sessions in same week | Compare sum of session summaries vs weekly muscle summary | Total working kg and per-muscle effective sets match within `0.001` | `JVM-Domain` |
| T3-PW-20 | `F6.1 x F3.3` | Rich session note tags render alongside volume summary in History | Workout with `Dormí mal` + custom note + sets | Finish workout and open `HistoryScreen` | Expanded card displays both session volume breakdown and saved note/tags | `ADB-UIAutomator` |
| T3-PW-21 | `F1.1 x F6.2` | Goals card -> `GoalsScreen` -> active workout reflects new goal live | On `HomePanelScreen` | Tap Goals card, create exercise goal, return Home, start workout | Live goal chip appears inside `WorkoutScreen` and increments on set completion | `ADB-UIAutomator` |
| T3-PW-22 | `F1.4 x F1.5` | Card access + Spanish onboarding state persist across cold restart | Onboarding completed in Spanish | Visit Settings/History, force-stop app, relaunch | App opens straight to Spanish `HomePanelScreen` with all cards functional | `ADB-UIAutomator` |
| T3-PW-23 | `F3.1 x F7.1` | All 32 exercises & 32 GIFs load offline from assets | Airplane Mode / offline | Audit assets & scroll compendium + open GIF detail on Motorola | 32/32 GIFs verified locally and render smoothly offline without network access | `Static-Audit`, `ADB-UIAutomator` |
| T3-PW-24 | `F1.2 x F8.1` | M3 main panel passes automated UI-Automator bounds & zero-crash audit | Debug APK installed | Run `adb_e2e_verify.py --flow panel` + logcat check | Zero overlapping bounds, top button in top 25%, zero bottom nav bar, zero crashes | `ADB-UIAutomator` |

---

## Tier 4 — Real-World Application Scenarios (12 Cases)

| Test ID | Scenario # | Features Exercised | Complexity | Preconditions | Multi-Step Workflow | End-to-End Expected Assertions | Channels |
|---|---|---|---|---|---|---|---|
| T4-SC-01 | 1 | `F1.1, F1.3, F1.5, F2.2, F7.1` | Medium | Fresh install (`pm clear`), offline | 1. Launch app to `OnboardingScreen`. 2. Select `Español` and configure Mon–Fri open days. 3. Confirm onboarding to land on `HomePanelScreen`. 4. Verify no bottom `NavigationBar`, top `Ejercicios` button, and start today's workout from Hero card. | Onboarding never reappears on relaunch; active UI copy is Spanish; zero permissions/network calls used; `WorkoutScreen` opens with scheduled routine. | `ADB-UIAutomator` |
| T4-SC-02 | 2 | `F2.1, F2.2, F2.3, F2.4, F2.5` | High | 3-day PPL group + 2-day fallback group; Mon–Fri open | 1. Complete Monday session. 2. Advance `AppClock` to Wednesday (Tuesday missed, Fri+Thu open). 3. Assert `RECOVERABLE_WITHOUT_REST` suggesting Tuesday routine. 4. Mark Thu `GYM_CLOSED` leaving 1 open day for 2 pending sessions. 5. Assert `IMPOSSIBLE_NO_OPEN_DAYS` + `suggestedFallbackGroupId` = 2-day group, then switch group. | Every scheduler state transition, open-day count, missed slot list, and fallback group ID matches calendar math accurately. | `JVM-Domain`, `ADB-UIAutomator` |
| T4-SC-03 | 3 | `F3.1, F4.1, F4.2` | Medium | Seeded 32 exercises | 1. Open Guided Routine Builder. 2. Select `Pecho` (`bench_press`, `cable_fly`) -> `Tríceps` (`tricep_pushdown`) -> `Hombros` (`overhead_press`, `lateral_raise`). 3. Run `BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST` preset. 4. Manually move one exercise and save routine `"Push Secuencial"`. | Compounds precede isolations within each sequential muscle block; manual reorder persists into `RoutineExerciseEntity` and launches in exact saved order. | `JVM-Domain`, `ADB-UIAutomator` |
| T4-SC-04 | 4 | `F3.2, F3.3, F5.1, F5.2, F5.3, F6.1, F6.3` | High | Prior `bench_press` baseline `70x8` | 1. Start Push workout. 2. Log `WARMUP 40x10`, `FEEDER 60x5`, and `WORKING 80x8` with `Fallo` + `manualRmKg=95.0`. 3. Verify PR banner/badge and live volume (`640 kg`). 4. Tap occupied-machine swap on next exercise and pick ranked alternative. 5. Add rich note (`Dormí mal` + `"Hombro cargado"`). 6. Finish workout and inspect summary. | Warmup/feeder excluded from PR & working kg; PR triggered on `80x8`; `replacedFromExerciseId` preserved; live & end-of-session muscle volume match exact calculations; note persists in History. | `JVM-Domain`, `ADB-UIAutomator` |
| T4-SC-05 | 5 | `F5.2, F5.4, F6.2` | Medium | Clean exercise history | 1. Create exercise-scoped `RIR_BASED` goal (`3 x 8..10 @ RIR<=2`) and `REP_BASED` goal (`3 x 10..12`). 2. Log Session 1 (`70x8 @ RIR=2`), Session 2 (`75x9 @ RIR=1`), Session 3 (`80x10 @ Fallo`). 3. Evaluate goals and inspect progression charts (`Peso máx`, `1RM est.`, `Volumen`). | Goals transition from unmet to met accurately; chart points monotonically reflect `70 -> 75 -> 80 kg`, rising e1RM, and session volumes with zero NaN. | `JVM-Domain`, `ADB-UIAutomator` |
| T4-SC-06 | 6 | `F2.4, F2.5, F6.1, F7.1` | Medium | Offset `0`, Mon–Sat open | 1. Advance `AppClock` `+1` day, mark `REST_MANUAL`, and log standalone daily note `"Movilidad y descanso"`. 2. Advance `+3` days, complete a workout. 3. Advance `+7` days (next week) and verify weekly reset. 4. Reset clock to `0`. | `REST_MANUAL` suppresses today's routine suggestion; standalone note saves to `+1` `logicalEpochDay`; week boundary cleanly resets weekly slots. | `JVM-Domain`, `ADB-UIAutomator` |
| T4-SC-07 | 7 | `F1.1, F1.5, F3.1, F7.1, F8.1` | High | Built debug APK + Motorola offline | 1. Run `verify_static_and_assets.py --mode full --require-apk`. 2. Verify Airplane Mode / offline operation on Motorola. 3. Navigate Main Panel -> Compendium -> open animated GIF details -> return without bottom nav. | Zero manifest permissions (only `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` in merged), zero network/telemetry libs, 32/32 GIFs valid, zero ANRs/crashes offline. | `Static-Audit`, `ADB-UIAutomator` |
| T4-SC-08 | 8 | `F3.1, F3.2, F3.3, F4.1, F5.4` | Medium | Compendium open | 1. Create custom exercise `"Press Landmine"` (`CHEST` primary, `SHOULDERS` secondary). 2. Include it in a new guided routine. 3. Complete 3 working sets (`50x10` each) across 2 sessions. 4. Inspect muscle volume summary and progression chart. | Custom exercise resolves target muscles in `VolumeCalculator` (`CHEST=3.0`, `SHOULDERS=1.5` eff sets per session, `1500 kg`) and plots on progression chart. | `JVM-Domain`, `ADB-UIAutomator` |
| T4-SC-09 | 9 | `F2.1, F2.3, F2.4, F2.5` | High | 3-day Full Body & 4-day Upper/Lower groups | 1. Start week on 4-day group; advance `+3` days missing 2 sessions. 2. Switch active group mid-week to 3-day Full Body. 3. Apply `FORCED_ROUTINE` for today and complete workout. | Active group switch updates `AdaptiveScheduler` immediately; `FORCED_ROUTINE` overrides today's slot; completed forced session persists under new group. | `JVM-Domain`, `ADB-UIAutomator` |
| T4-SC-10 | 10 | `F3.2, F3.3, F5.1, F5.3, F6.2` | Medium | Prior working PR `100x5`; active `REP_BASED` goal `3x8` | 1. Run full deload session logging only `WARMUP` (`60x8`) and `FEEDER` (`110x3`) sets. 2. Finish session and run `VolumeCalculator`, `PrDetector`, `GoalEvaluator`. | `totalWorkingSets == 0`, `totalVolumeKg == 0.0`, `PrDetector` returns `null` despite `110 > 100`, `GoalEvaluator.completedTargetSets == 0`. | `JVM-Domain` |
| T4-SC-11 | 11 | `F5.2, F6.2, F6.3` | High | Routine `RIR_BASED` goal + Exercise `REP_BASED` goal | 1. Start routine with `bench_press` (exercise rep goal) and routine RIR goal. 2. Complete 1 `bench_press` set (`80x10 @ RIR=1`). 3. Swap `bench_press` -> `incline_db_press` (machine occupied) and complete 2 more sets (`32x10 @ RIR=0`). | Routine-level RIR goal reaches `3/3` met via substitute sets; exercise-specific goal on `bench_press` only counts `bench_press` set (`1/3`), preserving accurate `replacedFromExerciseId`. | `JVM-Domain` |
| T4-SC-12 | 12 | `F1.1–F8.1` | High | Complete M1–M5 implementation + Motorola connected | 1. Run `verify_static_and_assets.py --mode full --require-apk`. 2. Run `./gradlew.bat testDebugUnitTest assembleDebug`. 3. Run `adb_e2e_verify.py --target 192.168.1.98:44053 --apk app/build/outputs/apk/debug/app-debug.apk --fresh`. 4. Audit logcat. | Static/asset audit exits `0`; all unit + JVM E2E tests exit `0`; APK installs and passes all 6 ADB UI-Automator flows with zero crashes. | `Static-Audit`, `JVM-Domain`, `ADB-UIAutomator` |


---

## Iteración 2026-11-28 — Sesión enfocada, orden real y gráficos

Casos nuevos sobre la vista de sesión activa y los gráficos. Canal: ADB-UIAutomator + inspección de `workout_sets.completedAt`.

| Test ID | Título | Precondiciones | Pasos | Assertions |
|---|---|---|---|---|
| T5-01 | Card enfocada de una serie | Rutina iniciada | Observar card grande | Pills de ancho completo: SERIE 1 de N + check, DESCANSO. Pills a media caja: PESO y REPS (con serie/sesión ant) y x-1/x+1. Cuatro pills de acciones |
| T5-02 | PREV doble | Historial con ≥2 sesiones del mismo ejercicio | Abrir sesión | Se muestran "Ant." (última sesión que hizo el ejercicio) y "Serie ant." (serie anterior de esta sesión) |
| T5-03 | Aviso "No estaba en la sesión anterior" | Última sesión de la rutina sin el ejercicio | Enfocar el ejercicio ausente | Banner ámbar con el texto; icono de warning en su card del carrusel |
| T5-04 | Aviso "Distinto orden" | Última sesión con el ejercicio en posición 1 | Completar antes otro ejercicio | Banner "Distinto orden (antes #1)" |
| T5-05 | Sustitución | Ejercicio con series sin completar | Swap → elegir alternativa | Banner "Reemplaza a <original>"; pesos/reps se precargan del historial de la alternativa |
| T5-06 | Reordenamiento automático | ≥2 ejercicios pendientes | Completar todas las series del actual | El ejercicio pasa al grupo izquierdo con check, el foco avanza al siguiente pendiente y el carrusel se recentra |
| T5-07 | Orden real persistido | Sesión finalizada con orden alterado | Cerrar y reabrir la app; abrir Historial | El detalle de la sesión lista los ejercicios en el orden de `completedAt`, no en el de la rutina |
| T5-08 | Volumen + equivalencia | Sesión con series de trabajo completadas | Finalizar entreno | Diálogo y resumen muestran volumen kg y "Levantaste el equivalente a ..." |
| T5-09 | Gráficos visibles y seleccionables | ≥2 ejercicios con peso | Historial | Trazo y puntos visibles (no solo borde); multi-selección de chips; un gráfico por ejercicio |
| T5-10 | Gráfico desde rutina y desde ejercicio | Datos de peso | Abrir diálogo de gráficos de una rutina / detalle de un ejercicio | Se renderiza el gráfico del ejercicio elegido |
| T5-11 | Timer de descanso de la rutina | `routine_exercises.restSeconds` distinto de 90 | Completar serie de trabajo | El descanso arranca con el valor de la rutina |
| T5-12 | Migración 3→4 | Base v3 con datos | Instalar build nuevo y abrir | La app abre sin crash, conserva datos y agrega la columna `completedAt` |
| T5-13 | Navegación de series | Serie 2 de 3 | Tocar x-1 y x+1 | Cambia la serie mostrada y actualiza "serie ant" / "sesión ant" |
| T5-14 | Agregar serie al final | Última serie enfocada | Tocar x+1 | Se agrega una serie y el contador "de N" aumenta |
| T5-15 | Completar y avanzar | Serie 1 pendiente | Tocar el check | La serie queda verde, arranca el descanso y avanza a la serie 2 |
| T5-16 | Pills del cuerpo | Serie con datos | Observar toda la card | SERIE, DESCANSO, PESO, REPS, x-1/x+1 y acciones rellenan el ancho con 6 dp entre pills; sin espacios muertos |


---

## W8 - Regresiones issues #26-#34 y pedido 5b (2026-12-06)

Casos de regresión del lote W8. La fuente ejecutable es `tools/e2e/cases/`; se corren con
`python tools/e2e/adb_e2e_verify.py --flow <base> --cases` y se descubren por archivo
`issue*.py` / función `flow_issue*`. El caso #34 hoy sólo tiene cobertura `JVM-Domain`.

| Test ID | Issue | Título | Precondiciones | Pasos / caso | Assertions concretas | Caso E2E | Canal |
|---|---|---|---|---|---|---|---|
| W8-26 | #26 | Card de la serie actual entra completa sin scroll vertical | Sesión activa con card enfocada | Anclar límites con `Alternativa`/`Quitar`, recorrer nodos de la card | 0 contenedores `scrollable` con alto >= 120 px dentro de los límites de la card | `issue_26_29.py` | `ADB-UIAutomator` |
| W8-27 | #27 | Reordenar carrusel con long-press drag y persistir | Sesión activa con >= 2 ejercicios | Long-press drag de la primera card a la posición de la segunda; force-stop + relanzar | Orden invertido en el dump; mismo orden tras reabrir; gap entre cards >= 0 y <= 12 % del ancho | `issue_27.py` | `ADB-UIAutomator` |
| W8-28 | #28 | Preferencia "Anotar calentamientos" y campos limpios al agregar/completar | Acceso a Ajustes; sesión iniciada | Apagar `logWarmupSets`, iniciar rutina, agregar ejercicio, completar serie y avanzar | Sin pill/aviso/Saltear de calentamiento con la preferencia apagada; inputs del ejercicio agregado vacíos; set siguiente vacío y guía "ant. N" visible | `issue_28_5b.py` | `ADB-UIAutomator`, `JVM-Domain` (default `logWarmupSets`, `Migration10To11Test`) |
| W8-29 | #29 | Teclado no tapa peso/reps; scrim y acciones siguen visibles | Sesión activa; foco en PESO | Tocar el campo de peso y leer `mImeSourceFrame` (o fallback 60 %) | Campo enfocado termina sobre el IME; scrim suave presente; `Quitar` y chips RIR (o pill `Fallo` si auto-fallo) visibles y tapeables | `issue_26_29.py` | `ADB-UIAutomator` |
| W8-30 | #30 | Sugerencia anclada a la serie hecha en la sesión | Sesión activa con banner de sugerencia | Hacer serie desviada (peso +10, 11 reps) y completarla | Banner de la serie siguiente muestra el peso/reps ejecutados, no el target viejo; no repite el valor previo | `issue_30_32.py` | `ADB-UIAutomator`, `JVM-Domain` (`ProgressionEngineTest.inSessionTarget_*`) |
| W8-31 | #31 | Checkbox "Enviar como idea" en ejercicio propio del builder | Build con `FEEDBACK_KEY`; builder abierto | Crear ejercicio propio, verificar y marcar el check, confirmar | Check presente y marcable; el diálogo se cierra y el ejercicio queda creado (envío corre en background) | `issue_31.py` | `ADB-UIAutomator` |
| W8-32 | #32 | Unidades y target de la sugerencia en sesión | Misma precondición que #30 | Leer el banner antes y después de la serie desviada | Peso del banner en unidad de display; reps iguales a las hechas; si el target viejo difiere, el banner ya no lo muestra | `issue_30_32.py` | `ADB-UIAutomator`, `JVM-Domain` (`ProgressionEngineTest.inSessionTarget_*`) |
| W8-33 | #33 | Foco vuelve al primer ejercicio al cerrar ronda de superserie | Sesión activa con >= 2 ejercicios; superserie creada | Completar A→B con OK, saltar descanso; repetir con OK+plus | Sin descanso a mitad de ronda; foco B tras A; al saltar descanso el foco vuelve a A en ambos caminos | `issue_33.py` | `ADB-UIAutomator`, `JVM-Domain` (`SupersetEngineTest` issue #33) |
| W8-34 | #34 | Dropset desde la card, sin descanso ni serie efectiva extra | Sesión activa desde rutina de hoy | Serie padre 40×10; `Drop` → diálogo precargado < peso padre, cambiar a 30; completar Drop 1 (reps vacío); Drop 2 a 20; finalizar y abrir Historial | Drop 1/2 enfocados; completar drop no abre descanso; header 760 kg (1520 en por mancuerna) y 1 serie efectiva; historial muestra `Drop` | `issue_34.py` | `ADB-UIAutomator`, `JVM-Domain` (`VolumeCalculator`/`WorkoutMath`/`PrDetector`/`GoalEvaluator`/`SessionComparison`/`SupersetEngine` issue #34) |
| W8-5B | 5b | Desactivar la anotación de calentamientos | Ajustes accesibles | Apagar "Anotar calentamientos", reiniciar rutina; volver a prender y reiniciar | Apagado: sin pill "Calent.", sin "Calentamientos pendientes" ni "Saltear"; prendido: vuelven los controles; la preferencia se restaura al terminar | `issue_28_5b.py` | `ADB-UIAutomator`, `JVM-Domain` (`Migration10To11Test.userPreferences_defaultLogWarmupSetsIsTrue`) |

---

## W9 - P0 2026-12-10: aire externo de la card, auditoría de mutación y gate de release

Ciclo `535739b..06e5ef3`. Los casos de esta tanda viven en `tools/e2e/cases/` y corren con `--flow workout --cases`. Todas las mutaciones de la tabla de abajo se probaron reintroduciendo el bug a mano en el código final y verificando RED por el motivo esperado.

| Test ID | Caso | Qué cubre | Verificación negativa (mutación) |
|---|---|---|---|
| `issue_26_29` | Card de la serie activa | Cero contenedores scrollable (alto >= 120 px) dentro de la card; con el teclado abierto el campo de peso queda sobre el IME y Quitar/RIR siguen visibles y tapeables. | Si la card vuelve a tener scroll interno (#26) o el teclado tapa peso/reps (#29), los asserts fallan. |
| `issue_27` | Reordenar carrusel | Long-press drag de la primera card a la segunda; orden invertido y persistido tras force-stop/relanzar; gap entre cards 0..12 % del ancho de la card. | Nombres vacíos o iguales fallaban en silencio (corregido: el caso ahora los rechaza); si el orden no persiste, falla el assert de persistencia. |
| `issue_28_5b` | Preferencia Anotar calentamientos | Apagada no muestra pills/avisos/Saltear; prendida sí. Inputs del ejercicio agregado y del set siguiente vacíos; guía "ant. ..." visible. Además agrega un ejercicio ausente de la sesión (press de banca como primera opción), cierra overlays, sólo toca la fila del carrusel (`y >= 0.75`) y no enmascara el error original. | Con la preferencia apagada y UI de calentamiento presente, o con un prefill real en los inputs, falla. La mutación de prefill sólido deja los campos del calentamiento con texto real y el caso se pone rojo. |
| `issue_30_32` | Sugerencia anclada a la serie hecha | El banner de la serie siguiente muestra el peso/reps realmente hechos (unidad de display), no el target viejo. Resetea y, si no hay sugerencia, siembra una sesión completada y rearranca la MISMA rutina desde la lista. | Sin la siembra no hay sugerencia (falso verde de DB sucia); con el target viejo o unidades cruzadas, los asserts de peso/reps fallan. |
| `issue_31` | Feedback de ideas | Marca el checkbox real y exige `checked`. | Tocar el texto "Enviar como idea" (no clickable) nunca marca el checkbox: el caso falla si no queda `checked`. |
| `issue_33` | Foco y descanso en superserie | Sin descanso a mitad de ronda (A->B); foco en B tras A; al cerrar la ronda el descanso aparece y al saltarlo el foco vuelve a A, tanto con OK como con OK+plus. | Si aparece el timer de descanso a mitad de ronda, `assert not _rest_visible` falla; si el foco no vuelve a A, falla `_wait_focused`. |
| `issue_34` | Dropset | Serie padre 40x10; Drop 1 a 30 y Drop 2 a 20; completar un drop NO abre descanso ni suma serie efectiva extra; header 760 kg (1520 por mancuerna) con 1 serie efectiva; el historial muestra Drop. | Si completar un drop abre descanso, `_assert_no_rest` falla; si el volumen o las series efectivas se inflan, `_wait_header` falla; el historial sin Drop falla `_find_by_small_scroll`. |
| `issue_35_card` | Aire externo de la card | Gaps externos e interno con densidad real de `wm density`; falla con el layout centrado. | Mutación 1 (aire externo, `WorkoutScreen.kt` de `535739b`): top 141.3 / bottom 136.0 dp. |
| `issue_35_warmup` | Calentamiento autoritativo | Prefill vacío, descanso tras calentamiento, toggle "Anotar calentamientos" autoritativo y notificación del canal `rest_timer_v2`. | Mutación 2 (prefill sólido): "el calentamiento debe abrir con el campo de PESO vacío, pero trae texto real precargado: '40'". Mutación 3 (descanso sólo en efectivas): timeout esperando Saltar descanso tras completar el calentamiento. Mutación 4 (toggle no autoritativo): "con 'Anotar calentamientos' apagado la serie actual sigue siendo calentamiento: Calent. 2 de 2". |
| `issue_home_19` | Déficit de sesiones previas | El scheduler no arrastra slots previos al tracking; Home muestra el hero. | Mutación 7 (sacar el filtro de slots previos en `AdaptiveScheduler`): el reset falla porque Home muestra "Sesión salteada / Te quedó pendiente: Push, Pull" en lugar del hero. |
| `issue_rest_alarm` | Alarma de fin de descanso | El aviso de fin de descanso usa alarma exacta/fallback y postea el canal `rest_finished_v1` con pantalla bloqueada. | Mutación 5 (`RestFinishedAlarm.schedule` no-op): "no hay alarma pendiente de RestFinishedReceiver tras programar el descanso". Mutación 6 (`RestFinishedReceiver` no-op): "no apareció la notificación del canal rest_finished_v1 al terminar el descanso con la pantalla bloqueada". |

Aclaración: `issue_home_19` (antes `issue_19_home`) corre después de los casos que usan historial porque resetea la app; `issue_rest_alarm` cierra la suite y también resetea.

### Gate

| Prueba | Resultado |
|---|---|
| Sin emulador | exit 1 "Sin emulador/dispositivo ADB" (13.9 s), sin tag/release/APK |
| Caso rojo intencional `issue_00_red` (commit temporal, revertido) | exit 1 en el caso (162.7 s), sin tag/release |
| Sin casos (dir movido) | exit 1 "No hay casos E2E" |
| `gate.ps1 -SkipE2E` | imprime warning explícito (publish nunca lo usa) |

Publicación 0.3.9: gate OK (unit + build debug + E2E), 11/11 casos PASS (el gate valida `passCount == 11`), wall 1343 s.

Desde 2026-12-10 el gate imprime los dumps por caso (con topes en `adb_e2e_verify.py`) y corre 3 shards cuando hay 3 dispositivos; con 1 cae al modo secuencial. El wall de 3 shards no se midió en esta máquina (los clones `-read-only` del mismo AVD no arrancaron); ver `docs/PROYECTO.md` §19.
