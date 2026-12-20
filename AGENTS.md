# Repository Guidelines

## Non-Negotiable Completion Checklist
Before reporting a code change as done:

1. Decide whether docs changed.
   - If behavior, commands, schema, project structure, release flow, or user-facing features changed, update the relevant docs in the same change (`README.md`, `CHANGELOG.md`, `AGENTS.md`, or feature docs).
   - If docs are not needed, mention why in the final response.
2. Run `./gradlew testDebugUnitTest` unless the user explicitly asks not to.
3. For UI, resource, manifest, Gradle, or build-impacting changes, also run `./gradlew assembleDebug`.
4. Inspect command output for real failures, warnings, skipped tests, or build issues; do not rely only on the final success line.
5. Do not create commits unless the user explicitly asks.

## Project Structure & Module Ownership
This is a single-module Android app without Google Play Services.

- `app/src/main/java/com/zaelio/app/` contains app code.
- `MainActivity.java` extends `FragmentActivity` for Material date-picker dialogs and owns routing through `OnBackPressedDispatcher`, lifecycle (session flush before database cleanup), top app bar actions, bottom navigation, and data-transfer screens/document results. Keep Activity Result launchers registered consistently before creation and restore transfer mode/navigation before results are delivered.
- `TrackingDatabase.java` handles SQLite schema, preserving upgrades, seed data, and data access. List reads load trackers/fields in two queries, with shared row mapping; visible session records use 500-ID batches, not one query per preview. Current schema version is 9; the verified v8→v9 migration only adds `fields.decimals` with default 1. Unsupported older schemas fail without resetting data; `MainActivity` shows a database error screen.
- `theme/ThemeStore.java` stores theme mode, accent color, font scale, field size, session field collapse defaults, derived palette values and native Context/theme configuration. `res/values/accent_colors.xml` supplies contrast-safe text/Material-primary tones shared by Java and XML styles. Language/night changes recreate the Activity; restore Settings scroll/tab, while accent/font changes may crossfade. Language splits are disabled for offline app-bundle language changes without Play Core. Lint 9.3.1 still reports `AppBundleLocaleChanges` despite verified `android.bundle.language.enableSplit == false`; keep the warning documented, do not add Play Core or suppress it just to silence the source-DSL detector.
- `ui/AppUi.java` builds shared Material-style widgets, dialogs, spacing, touch-size constants, list rows, action icons, input/error helpers and root WindowInsets handling. Apply it to every new Activity root, including settings crossfades. Root padding consumes system bars/cutout/IME using their maximum union, not additive bottom heights; FAB list clearance is not a system-inset substitute.
- `ui/SettingsUi.java` renders settings/about screens and session field collapse defaults; data transfer belongs to `MainActivity.java`.
- `I18n.java` contains the app's de/en/es UI translation table. `ThemeStore` also configures the Activity locale/night Context and native palette; `MainActivity` sets Material's process-format locale before restoring fragments. Resolve System from Application resource configuration, never from the app-overridden `Locale.getDefault()`.
- `HomeUi.java` renders session/tracker overviews, filter/sort controls, active chips, delete gestures, overflow-menu delete, and overview drag ordering.
- `OverviewOptions.java` stores separate overview filter/sort preferences per tab, reconciles them against current tracker/session data, and selects/sorts entries with inclusive local-day date boundaries.
- `OverviewFilterUi.java` owns the centered, scrollable Material filter/sorting popup (reusing `AppUi.showCardDialog()`) and Material date-picker dialogs. Popup changes are drafts until Apply; keep its action footer visible on small screens. Drafts are transient: Activity destruction cancels the popup/calendar, and a restored native calendar without its owner is dismissed on new helper creation. Own picker callbacks must be cleared/guarded against stale dialogs; do not silently apply abandoned drafts or add a draft-state layer just to retain a modal.
- `ReorderHelper.java` contains shared constrained drag-reorder touch logic.
- `TrackerFlowUi.java` owns tracker editor, session flow, tracker selection, saved flow navigation, 700-ms editor/session autosave debounce and active-screen flush/cancel lifecycle. Flush dirty editor changes successfully before exit; adopt new field IDs only after persistence succeeds.
- `FieldInputUi.java` renders editable session field controls, collapsible field cards, timers, numeric controls, multiline text and non-blocking required-field completion hints; there is currently no read-only or completed-session mode.
- `DeleteGestureHelper.java` owns shared long-press/left-swipe delete behavior and delete dialog guarding.
- `TrackerJsonRepository.java`, `BackupJsonRepository.java`, `JsonUtil.java`, `FormatUtil.java`, and `Models.java` cover JSON persistence, backup import/export, formatting, and models.
- `DataTransferViewModel.java` owns one background executor, fixed per-job transfer mode, 16-MiB input reads, its own SQLite helper, busy/result state and lifecycle-safe results. It retains only Application context, not Activity/views/UI helpers. Use an Application-bound ViewModel factory; shut down gracefully after any active transaction/file write. Jobs are not durable across process death.
- `app/src/main/res/` contains resources and styles.
- `app/src/main/AndroidManifest.xml` defines the entry point and the `VIBRATE` permission used for delete-selection feedback. Automatic backup is disabled; `res/xml/data_extraction_rules.xml` explicitly excludes app data from Android-12+ cloud backup and device transfer.

## Build, Test, and Development Commands
Use the Gradle wrapper from the repository root.

- `./gradlew assembleDebug` builds a debug APK at `app/build/outputs/apk/debug/zaelio-debug.apk`.
- `./gradlew testDebugUnitTest` runs local JVM/Robolectric tests.
- `./gradlew lintDebug` checks Android compatibility/accessibility; inspect warnings as well as errors. Core-library desugaring keeps `java.util.function` available on API 23; JVM/Robolectric tests alone do not verify device desugaring.
- `./gradlew assembleRelease` builds a release APK if signing env vars are configured; otherwise it writes an unsigned APK at `app/build/outputs/apk/release/zaelio.apk`.
- `./gradlew clean` removes build outputs.

Release signing env vars:

- `ANDROID_KEYSTORE_PATH`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Keep Gradle wrapper files committed: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle/wrapper/gradle-wrapper.properties`.

## Coding Style
Follow the existing Java style:

- 4-space indentation.
- Package names lowercase; app code uses `com.zaelio.app`.
- Keep package declarations aligned with file paths.
- `PascalCase` for classes; `camelCase` for methods, fields, and variables.
- Prefer descriptive UI helpers such as `primaryButton()`, `showHome()`, and `navItem()`.
- Keep changes small and localized; reuse existing helpers before adding new ones.

## UI Guidelines
Keep UI changes consistent with the current Material 3 direction:

- Top app bar with app title and overflow menu; back actions use the footer or Android navigation, not an unused app-bar back branch.
- Bottom navigation with two equal-width tabs.
- Icon and label color indicate the selected tab only.
- Footer touch areas stay rectangular and extend to the edges.
- Settings, data transfer, and about screens stay compact and scrollable on small screens.
- Load toolbar/navigation/filter drawables with the existing `AppCompatResources.getDrawable()` and keep explicit theme tints/mutation; verify API 23/34, do not suppress compat lint.
- Shared screen/dialog helpers and input color state lists belong in `ui/AppUi.java`; reuse `backFooter()`, `inputHintStateList()`, and `inputBorderStateList()` instead of duplicating them in screens.
- Repeated font sizes use AppUi's nominal, unscaled SP roles: body 14, title/input 16, section/session input 18, screen/dialog title 20, filter title 22, overview title/action glyph 24. `text()`/`tv()` apply `sp()` internally; direct `setTextSize()` calls must use `ui.sp(ui.text…Sp())` exactly once. Keep title versus input and overview versus action roles separate even when their values match. Preserve existing 16-SP filter selections, 13-SP meta, 11-SP nav, 12-SP count badge, 15-SP About label and 26-SP FAB exceptions; do not normalize sizes or style/translate user text during role refactors.
- Generic `AppUi` text/title/body/meta, app-bar, input hint and chip renderers preserve text verbatim. Translate UI labels explicitly with `ui.t()` at their callers; never translate tracker/field names, descriptions or values. Semantic screen/section/button/action/dialog-title helpers still translate their UI labels; dialog messages accept already-composed text.
- Filled app accent controls use `ThemeStore.onAccentColor()` (higher black/white contrast), destructive/Stop text uses `dangerTextColor()`. Accent text/icons on neutral/soft surfaces and native Material primary use `accentTextColor()` (Light/Dark tones from `accent_colors.xml`); native on-primary is white/light or black/dark. Keep Java/XML palette bindings and at least 4.5:1 contrast tests over all accents/surfaces; retain non-color delete cues.
- Navigation labels allow up to two lines and their footer grows with text. Editor Add/type controls use WRAP_CONTENT/minima; FAB uses native FontMetrics top/bottom for its text minimum and an 8-dp bottom gap to avoid clipping in tested short frames. Action/delete dialogs use the shared scrollable-card helper; keep the filter popup's separate footer unchanged.
- Session numeric/timer inputs and buttons share `AppUi.sessionFieldHeight()` as a 48/56/64-dp minimum, not a fixed height. Settings previews reuse real outlined inputs; multiline session text uses `sessionTextMaxLines()` (3/6/10). Allow wrap-content growth for large app/system fonts; do not apply the session-size setting to editor fields.
- Screen-specific settings logic belongs in `ui/SettingsUi.java`.
- Overview lists, delete gestures, and drag ordering belong in `HomeUi.java`. Header/filter card/chips/listbox share one ScrollView so short/IME-constrained screens keep a usable viewport; appbar/navigation/FAB remain outside it. Keep the listbox itself as the reorder container. Native large-font tests must inspect the real visible subtree/scroll ancestors, not hidden AlertDialog internals.
- Shared delete gesture mechanics belong in `DeleteGestureHelper.java`.
- Shared reorder mechanics belong in `ReorderHelper.java`; persistence stays with the owning screen/database code. Native `accessibility_move_up/down` actions and the tap/keyboard menu use the same adjacent swap/afterSwap/onChange callbacks as drag; bounds are checked independently of measured heights. Expose overview handles/actions only in unfiltered manual mode. Edge auto-scroll uses the actual clipped ScrollView viewport, one removable animation-frame callback and scroll-compensated pointer travel; it must work with a stationary pointer and stop on Up/Cancel/additional pointer/screen detach. Keep swaps and persistence in the existing callbacks, not on every scroll tick.
- Require contextual content descriptions for glyph-only actions and update expansion/timer state descriptions with their controls. Use `AppUi.describeExpansion()` and labelled `listIcon()`/`floatingActionButton()` helpers. List actions/handles have 48-dp widths and row-filling heights; checkbox heights wrap with a 48-dp minimum. Avoid overlapping touch delegates now that handles have real-sized targets.
- Tracker editing and session routing belong in `TrackerFlowUi.java`.
- Session input widgets and collapse UI belong in `FieldInputUi.java`.
- Avoid scattering repeated `ui.px(...)` literals through screen code; add/reuse `AppUi` spacing/touch helpers.
- Use subtle, short animations for expand/collapse; avoid animating initial screen render.

## Persistence and Performance Notes
Be careful before changing database, editor, autosave, or import/export flows.

- Keep logic-only fixes on schema v9. Never restore destructive upgrade fallbacks or reseed existing databases. The supported migration is v8→v9 via ALTER TABLE; older/unrecognized upgrades and downgrades must fail without changing user data/version. Add preserving migrations plus actual historical schema/data fixtures before supporting another path.
- Keep overview list reads batched and readonly: preserve `overviewOrder,id` / `sortOrder,id`, all field metadata and record IDs/timestamps/nulls. `records(List<Session>)` loads only the visible selection, uses at most 500 binds per query (API-23 limit 999), and returns empty maps for sessions without records. No retained cache; existing UNIQUE(sessionId,fieldId) index supports these reads, no new index/schema change without evidence.
- Prefill loads only enabled fields without a current-session record in 500-ID batches (plus one tracker bind), using SQLite's single-MAX bare-column rule to select valuesJson at MAX(updatedAt) per field. Equal timestamps retain unspecified ties; latest missing keys fall back to defaults, explicit null stays null, and existing records (including empty objects) suppress prefill/defaults. Export reuses record batches with only the current batch map retained inside the full JSON transaction snapshot. See `docs/data-read-limits.md` for query/time/allocation evidence; cumulative JVM allocations are not peak/device memory.
- All new/updated tracker/field/record rows must pass `JsonUtil.validateRowText()` before writes: at most 1 MiB of combined persisted UTF-8 text per row, including JSON escapes/fieldKey, with CursorWindow headroom. Validate record-key migrations too; transactions roll back earlier writes on rejection. Do not use truncating input filters or alter oversized legacy values automatically. Existing oversized rows can still fail DB reads; MainActivity overview and TrackerFlowUi read entry points catch only SQLiteBlobTooBigException and render AppUi.readErrorCard with Retry/Back, preserving failed flow navigation across recreation with no active form/save/timer. Worker exports map this exception to the same localized safe explanation. Never swallow unrelated failures or automatically trim/delete old data; native Robolectric evidence is not an API-23 device guarantee.
- Close SQLite cursors with try-with-resources. Keep transaction `endTransaction()` calls in `finally`; cursor cleanup does not replace transaction rollback.
- `TrackerJsonRepository.updateTracker()` updates fields in place by stable field ID, migrates `field_records.fieldKey` and `valuesJson` on key changes, and deletes records only for removed fields. Keep this entire operation transactional; do not rebuild all fields or delete all tracker records on edits. Before accepting a field type change, validate every existing record value under its old key against the new type with `JsonUtil.validateValue()` (the backup-import rules); incompatibility rolls back the complete edit. Preserve null/missing/empty values, record identity/timestamps and compatible key changes without automatic value conversion.
- `TrackerFlowUi` must serialize existing field IDs and adopt newly persisted IDs after each autosave. New/copied fields use `id: 0`; tracker duplication/import creates fresh IDs. Update JSON requires an explicit ID for every field; missing, unknown/foreign or repeated field IDs and empty/duplicate keys must fail without changing data. Derive editor field existence from `fieldId > 0`, not a separate flag.
- Overview ordering is persisted through `overviewOrder`; new rows should remain visible near the top and migrations should preserve the old newest-first default order.
- Overview filtering/sorting is view-only and must not write `overviewOrder`. Reconcile choices and active preferences on every overview render: session filters include only trackers with sessions; tracker filters retain all templates. Recompute date bounds/preset availability from selected trackers' sessions, clear obsolete filters, and constrain Material calendars to valid bounds. Keep Filter/Sort buttons baseline-independent with matching heights inside a separate card matching session/tracker backgrounds, with accent-colored button text/icons; use equal card padding and button-to-chip spacing. Allow drag only in unfiltered manual mode to avoid overwriting hidden entries' order. Tracker date filters use associated sessions' `createdAt`, not tracker dates. Material picker dates are UTC day labels; convert their calendar components to local midnight and use an exclusive next-day upper boundary (not a fixed 24-hour addition).
- The tracker editor's field list must match its visible rows and order. Insert field copies immediately after the current original in both the view container and editor list, with `id: 0`; repeated copies/reorder/deletion must preserve other field and record identities. Remove deleted editors from the list rather than keeping tombstone flags; drag-reorder swaps adjacent active entries.
- Serialize explicit null values as `JSONObject.NULL`, not Java `null` passed to `JSONObject.put()` (which removes the key). Missing keys and cleared values have different prefill semantics.
- Backup imports must use `insertOrThrow()` so SQLite failures roll back the entire transaction rather than silently committing a partial import. Require `zaelio-backup` version 1 with tracker/session arrays, or explicitly recognized headerless single-tracker JSON. Reject duplicate source IDs, invalid field definitions/values and known cross-tracker field references; unknown references continue to be skipped. Session-only imports match existing local IDs, not names. Keep shared field validation in `JsonUtil`, numbers in `FormatUtil`, imports capped at 16 MiB and all file/JSON/database transfer work on `DataTransferViewModel`'s worker. Export within a transaction snapshot before opening/writing the destination, so concurrent UI edits cannot produce mismatched fields/records. Worker export must also reject serialized UTF-8 over the existing 16-MiB import limit before openOutputStream; exactly 16 MiB is allowed. Keep the scope hint and source data intact, reuse the encoded byte array for writing. Repository snapshot generation still holds full JSON/bytes in memory; a scope cap is not streaming or complete backup splitting.
- Update existing field records in place to preserve their ID/`createdAt`; use throwing inserts only for absent rows. All tracker/session creation paths must assign `nextOverviewOrder()`.
- Editor/session input autosave must stay debounced (700 ms) and session writes batched; avoid per-keystroke or per-timer-tick database writes. Lifecycle state capture must flush editor changes before serializing the persisted navigation ID. Flush confirmed field removals before editor exit/save even when their delete animation is still pending. Delete/close must cancel owning save callbacks and consume/invalidate pending logical removals; late decorView callbacks must not dirty a different screen.
- Decimal commas and points are decimal separators, not grouping separators. `FormatUtil` rejects malformed/non-finite values; numeric empty inputs map to null. Use exact Long arithmetic for integer adjustments and visible field errors; never reinterpret invalid input as 0 or overwrite saved values.
- Flush active session inputs on pause and before destruction, before cancelling callbacks/closing the database. Do not rewrite clean stored fields during lifecycle flushes. Retain dirty fields on save failure and block ordinary back navigation until retry succeeds. Cancel the deleted session's pending save without flushing it after deletion.
- Timer state is in-memory and uses `SystemClock.elapsedRealtime()`. `FieldInputUi` owns one removable tick per timer; Stop/Reset/exit/destruction must cancel ticks and clear retained displays. Refresh elapsed displays before lifecycle flush.
- Timer UI ticks should update display/completion hint only; persistence should happen on user changes, debounce flush, lifecycle pause, or exit. Required-field hints must never block missing-value saves/exit or replace numeric errors: empty/whitespace text, empty numbers and timer 0 are incomplete; numeric 0 is valid and positive timer duration is complete. Show status outside collapsed content. Change the live-region text only when completion changes, not every tick.
- Delete candidate feedback must remain clear even when the accent color is red; keep non-color cues such as strikethrough/scale/alpha alongside vibration.
- Delete dialogs should not stack; interactive inputs/dropdowns should not accidentally trigger delayed delete gestures. `ACTION_CANCEL` must clean up the gesture without initiating swipe-delete selection. Dispatch touch taps via `performClick()` exactly once, consuming that ACTION_UP; swipes/long-press/cancel must not click. Do not retain a skip-next-click flag after a consumed gesture.

## Testing Guidelines
Unit tests live under `app/src/test/` and use JUnit 4 plus Robolectric for Android SQLite coverage. Instrumented tests, if needed, belong under `app/src/androidTest/`.

Name tests after the behavior being verified, such as `TrackingDatabaseTest`.

Prioritize tests for:

- SQLite v9 schema shape, preserving v8 migration (IDs, values, timestamps, overview order and sequences), unsupported-version rollback and default/roundtrip decimal places. Keep removed item tables/columns out of fresh supported schemas.
- Tracker/session JSON import/export and editor autosave behavior.
- Session record preservation (including IDs, values, and timestamps) across tracker field reorder/rename, repeated editor autosave, additions/deletions, duplication, backup import, and database reopening; rollback of invalid updates.
- Activity pause/destruction/editor-state flush, document-picker results/mode/navigation after recreation, import size limits, worker mode/duplicate guards/UI responsiveness/results after recreation or destruction, editor debounce/migration count/failure/retry, session save failure/retry, record identity and timestamps, import format/source-ID/ownership validation. Use native Robolectric SQLite for multi-helper/worker integration tests; bind the ViewModel factory to the current Application to avoid cached cross-test Applications.
- Root insets on API 35/36 across all screens, status/navigation bars, display cutout, IME, hide/show/repeat and gesture/three-button changes without double padding. Simulated insets do not replace real-device smoke checks.
- Numeric, duration, and string field parsing, field-size behavior, autosave batching, session field collapse behavior, and monotonic timer stop/restart with one callback chain. Use native Robolectric graphics for actual input/button/preview sizes across all field/app-font sizes and large system text; verify multiline growth/scrolling and uncut text.
- Contrast and palette bindings for filled buttons/FAB/chips and timer Start/Stop/Reset across all accents and light/dark themes, plus accent text on neutral/soft surfaces and native-primary/on-primary colors. Test actual native datepicker labels/month names/palette on API 23/34 in de/en/es, System after an app-locale override, Settings scroll/tab across locale/night recreation and accent/font crossfade. Save/restore process Locale and TimeZone in tests that mutate them; never change device language settings. Recreate with an open selected Von/Bis calendar: old popup and restored orphan must close, applied per-tab filters/sort must remain unchanged, stale confirmation must not affect a reopened draft, and a fresh picker/Apply must work across de/en/es, light/dark and DST.
- Unchanged user text in de/en/es across overview, filters, selection, editor and sessions; required-field completion hints on collapsed cards, numeric 0/empty/invalid input, timer 0/positive duration, normal autosave/exit for drafts, record identity and no extra tick writes/repeated announcements.
- `OverviewPerformanceTest` uses native SQLite and a test-only `rawQueryWithFactory` shadow to assert query budgets at 10/100 and 100/1000 tracker/session sizes. Timings are warmed JVM view construction/measure/layout diagnostics, not device performance; no timing thresholds. See `docs/overview-performance.md`. Test two-query trackers against single reads and record batches on API 23/34 at 501 IDs, including long IDs, empty/hidden sessions, null values, stable identities and existing query-plan index use.
- Overview filter/sort persistence per tab, draft Apply/cancel/reset, live counts/chip removal, deletion of last sessions/date boundaries, disabled empty periods/limited calendar dates, actual session-based date ranges (including local-day boundaries/DST), and preserving manual order when displaying filtered/sorted subsets. Use native Robolectric graphics for multiline toolbar alignment across languages/font sizes; legacy text measurement may not wrap.
- Delete gesture edge cases that could trigger accidental or stacked dialogs: cancelled swipes/long presses, excluded input subtrees, confirmation/cancellation, delete delay, and non-color feedback with a red accent. Check touch and Accessibility ACTION_CLICK dispatch, no duplicate clicks/no next-tap suppression, and reorder-menu tap versus drag/cancel.
- Accessibility reorder boundaries/actions/labels on API 23/34, overview persistence in both tabs/languages and no handles in filtered/sorted views, plus editor visible/model order and record IDs/timestamps after deletion/reorder. Use native graphics for real 48-dp targets and growing checkbox text at large app/system font sizes.
- Partial-write rollback during new tracker creation, record-key migration with malformed stored JSON, and backup import; successful retry must remain possible. `LargeTextPersistenceTest` covers 1-MiB combined UTF-8 row boundaries, +1 byte, emoji/JSON escapes, permitted read/export/import/reopen, metadata/record/key-migration rollback, identities/timestamps and untouched oversized legacy rows on API 23/34. Session UI must retain oversized inputs, show failure, block ordinary exit and allow correction/retry.
- Session debounce restart/dirty-field isolation, exit flush/timer cleanup, and prefill precedence for stored values, explicit null, and missing keys.

## Documentation Rules
Update docs in the same change when any of these change:

- User-facing features or behavior.
- Settings, gestures, navigation, import/export, persistence, or backup behavior.
- Commands, build tooling, release flow, CI, or environment setup.
- Database schema version, migrations, project structure, or module ownership.
- Known risks or maintenance guidance.

Common targets:

- `README.md` for user-visible features, build instructions, project structure, and testing notes.
- `CHANGELOG.md` for user-visible changes under `Unreleased` unless doing a release.
- `AGENTS.md` for contributor/agent workflow, ownership, risks, and required checks.
- `docs/` or Fastlane metadata for release/F-Droid/package-specific changes.
- `docs/device-smoke.md` owns the real API-23/35/36/TalkBack/keyboard/inset/native-locale smoke matrix and result template. It is preparation, not a passed device check; update actual evidence only with a device. `plan.md` is archived history, not current requirements.

If docs are not updated, final response must include: `Docs unchanged: <reason>`.

## Release & F-Droid Guidelines
The standard public release path is current `main` → matching `vX.Y.Z` branch → same-repository PR into `main` → verified merge → signed release. Use `scripts/release.sh` only from clean `main` (including staged/untracked files), exactly matching freshly fetched `origin/main`. It fetches tags, prepares a new version branch, version/Fastlane changelogs, optional tests/debug build and preparation commit, and pushes only the branch. Reject nonincreasing/out-of-range codes and oversized notes before creating a branch or changing version files; stage only the specific new Fastlane file. Include app/workflow changes in commits before pushing; the script automatically stages only version files and does not open/merge the PR. It must not create/push a release tag or write a speculative F-Droid commit hash before merge.

Public repositories block `pull_request_target` by default through GitHub Actions event policies. Before merging a version PR, require an active, narrowly scoped policy for `.github/workflows/release.yml`, allowing this event only for trusted release actors; do not allow it globally or weaken the `release` environment's main-only protection. This is server-side configuration, not a YAML switch; do not claim it was verified without access. A policy-blocked run may end with `startup_failure`, zero jobs and no rerun option. Correct the policy first; if no retry is available, use a fresh version-fix PR with an increased code/name and wait for green PR checks before merging. A policy change, branch push or manual tag does not replay a missed merge event.

Release flow:

1. Increase `versionCode` above the pre-release main/base, canonical `vX.Y.Z` tags and F-Droid current code (including trusted base metadata); require one positive Android-int code/name definition. Read historical pre-1.0.2 method syntax for tag comparisons. `release_ci.py` requires either `--base-ref` for release validation or `--metadata-commit` for post-release updates. Increase `versionName` in `app/build.gradle` on a matching branch such as `v1.1.0` (optional `-suffix` or `/suffix`). Keep Fastlane notes at most 500 characters and move `Unreleased` details into that version's changelog.
2. Run `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. For release-tooling changes also run `python3 -m unittest discover -s scripts -p 'test_*.py'` and validate both workflows with actionlint when available.
3. Push the version branch and open a same-repository PR into `main`. `.github/workflows/tests.yml` runs one read-only build job with script tests, `testDebugUnitTest lintDebug assembleDebug` for every PR to `main`, including normal/fork PRs, on `opened`, `reopened`, and `synchronize`; standalone branch pushes must not build duplicate previews. Only same-repository `vX.Y.Z` branches (optional `-`/`/` suffix) are release-validated against the exact PR base SHA, using a full read-only checkout including tags, and upload an APK/get the separate write-capable comment job. Checkout must not persist credentials; no build environment/signing secrets. Newer runs cancel older runs of the same PR. GitHub branch rules must separately require the build check; YAML does not configure that requirement. The preview comment includes the full matching version section from `CHANGELOG.md`, using the validated build-version output and the exact build SHA. Missing/empty notes must fail the comment job. The build job is read-only and the comment job reads changelog text through the GitHub API, never checking out or executing PR code.
4. Merge the PR. `.github/workflows/release.yml` uses `pull_request_target: closed` in the default `main` context, gated on merged=true, base `main`, same repository and a version branch. It checks out the exact merge/squash commit and verifies it is an ancestor of `origin/main` before executing project code, validates branch/version/Fastlane data and code increase against the merge/squash commit's first parent with `scripts/release_ci.py`, tests, signs and verifies the APK, then creates/reuses a matching tag and publishes directly in the same job. Only a matching tag at this exact HEAD may be excluded from the version floor on retry. All eligible release jobs share a repository-wide concurrency group with `cancel-in-progress: false`; put it at job level so skipped jobs do not occupy it. This is not a FIFO queue: finish one release before merging the next. GITHUB_TOKEN-created tags do not trigger another workflow. Reject conflicting tags instead of moving them. Never `--clobber` a published APK: download/compare bytes on retry and retain an identical asset; fail on differences or query/download errors. Upload only an absent asset. Regression tests execute the real publish shell block with temp Git repos/mocked `gh`, never publish to the live repository.
5. The merge workflow updates `docs/fdroiddata/com.zaelio.app.yml` to the full tagged merge hash in a follow-up commit on `main` and uploads the metadata as an artifact. Branch rules must permit this bot push; otherwise apply the artifact through a separate PR. Never overwrite a newer version's metadata or a same-code entry with another version/hash; identical metadata updates are no-ops. Finish one version's release before merging the next.
6. Keep `LICENSE`, README/Fastlane metadata, screenshots and signing secrets current. After publication update submitted `fdroiddata` metadata and run the reproducibility check. Preserve `Binaries` and `AllowedAPKSigningKeys`.

Closed-but-unmerged PRs, non-version PRs, fork PRs, and tag pushes must not publish releases. Keep signing secrets away from preview jobs; those use `pull_request`, never `pull_request_target`. The only `pull_request_target` build allowed is the already merged, verified `main` commit in the guarded release job, never an untrusted head. Environment rules for `pull_request` match `refs/pull/N/merge` even after merge; do not loosen the signing environment to allow these refs. A trigger fix needs a fresh version-fix PR, not a rerun of the old event/workflow. The release job must bind to the `release` environment; configure its server-side deployment branch policy for `main` only, with optional approval, and move signing secrets out of repository/organization scope accessible to branch workflows. YAML alone does not configure protection rules. Pin third-party actions to verified full upstream commit SHAs.

Before F-Droid submission or dependency/toolchain upgrades, verify F-Droid buildserver support for the current Android Gradle Plugin and `compileSdk`.

Keep the app free of proprietary services, trackers, ads, Firebase, and Google Play Services.

## Commit & Pull Request Guidelines
Do not create git commits unless the user explicitly asks for a commit. The only routine exception is an explicitly requested release/tagging flow.

Recent history uses short, imperative commit messages. Keep commits focused and descriptive.

Pull requests should include:

- Short summary of the user-visible change.
- Build/runtime impact.
- Screenshots or recordings for UI changes.
- Linked issues when applicable.

## Security & Configuration
- `todo.md` section 3.4 (moving/protecting the local release key and external signing-secret/environment review) is explicitly deferred at the user's request. Do not modify that setup as routine backlog work unless the user reopens it. Deferral does not waive the no-secrets-in-git rule or existing release workflow protections.
- `todo.md` section 9 F-Droid-stand verification is also explicitly deferred at the user's request. Do not verify/update external F-Droid release/buildserver/reproducibility state or metadata hashes as routine backlog work until reopened; keep existing release guards intact. No dependency/toolchain upgrades while their required buildserver check is deferred.
- Do not commit `local.properties`, keystores, passwords, API keys, or other machine-specific files.
- GitHub release signing must use secrets in the protected `release` environment; do not keep signing credentials in repository/organization scope accessible to version-branch workflows.
- The app is Android-only, SQLite-backed, and should not gain hidden Google service dependencies.
- For F-Droid/OSS builds, only use free/open dependencies.
