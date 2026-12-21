# Changelog

## Unreleased

- Limit GitHub release notes to the published version's changelog section, excluding Unreleased and older versions while retaining the signing-certificate fingerprint (#29). Fail before signing if that section is missing or empty; leave the full changelog, Fastlane notes and F-Droid metadata unchanged.
- Refresh all nine previous documentation screenshots and add an open filter dialog, running timer and expanded decimal-field configuration (twelve documentation images, ten matching Fastlane images). Capture the running Android-16 app, including overview filters/counts, required-field hints, current settings previews, transfer limits and version information; crop Android status/gesture bars without changing app UI. Include reusable fake demo data and capture/check instructions; the full device/accessibility smoke matrix remains open.

## 1.0.13

- Auto-scroll long tracker-field and manual overview lists while a dragged handle is held near the visible top/bottom edge. Keep the row aligned with the pointer and reuse adjacent-swap/save callbacks; stop on release, cancel, an additional pointer or screen detach.
- Insert duplicated tracker fields directly after their current original in both the editor model and visible list, including repeated copies after reorder/deletion. Preserve fresh copy IDs and existing session records, values and timestamps.

## 1.0.12

- Retry publication of the app changes documented under 1.0.11 as version 1.0.12 (code 13), after the 1.0.11 release was blocked before any jobs started. No additional app behavior changes.

- Document the required scoped GitHub Actions policy for `pull_request_target`, including recovery from a startup failure with no rerunnable jobs. Signing, trusted-merge and publication guards are unchanged.

## 1.0.11

- Reject field type changes that conflict with any saved session value, using the same validation as backup import. Roll back the entire tracker edit, preserve record values/identity/timestamps and allow editor correction/retry with a de/en/es error. Compatible changes, including key renames, keep backups importable; no automatic value conversion or schema change.

- Centralize repeated UI font sizes as nominal semantic SP roles in AppUi and reuse them across overview/filter, editor, session controls and settings previews. Preserve existing sizes, colors, weights and single app/system scaling; test all app font sizes with normal/large system text on API 23/34.

- Scroll overview headings, filter cards/chips and entries together so large text/IME cannot collapse the list viewport. Let navigation labels, editor Add/type controls and the FAB grow for text; keep action/delete dialogs scrollable and filter actions in their separate footer. Preserve editor/session state and record identities across API-36 recreation.
- Catch oversized legacy SQLite-row read failures in overview, tracker selection/editor and sessions; show localized Retry/Back instead of crashing, keep menu/tab navigation available and leave data untouched. Give worker exports the same safe error without writing the destination.
- Apply the existing inclusive 16-MiB import-file limit to worker exports before opening/writing the destination; show transfer-size guidance and reject oversized files instead of creating backups the app cannot re-import. Test exact UTF-8/emoji boundary, import and retry with smaller scope; document JVM heap sampling limits. No automatic backup splitting or streaming redesign.

- Batch previous-value prefill only for missing enabled fields and export session records in existing 500-ID chunks, preserving null/missing/default precedence and transaction snapshots. Add query budgets and JVM-only timing/allocation diagnostics; no cache, new index or schema change.
- Reject new/updated SQLite rows exceeding 1 MiB of combined UTF-8 text, including serialized JSON escapes, before writes. Keep failed inputs editable for retry and roll back complete saves/imports/key migrations; never truncate or automatically alter oversized legacy data. Reproduce native CursorWindow read failures and test boundaries, emoji, roundtrips and rollback on API 23/34.

- Batch tracker/field list reads and visible-session preview records instead of per-row queries; preserve metadata, values, identities and manual order without caches, new indexes or a schema change. Use 500-ID record batches compatible with API 23; add deterministic large-fixture query budgets and JVM-only read/layout diagnostics.
- Cancel transient filter/calendar drafts on activity recreation instead of restoring an orphaned native datepicker without its owner. Preserve applied filters/sort, release old dialogs and guard stale confirmation callbacks; test fresh picker/Apply in de/en/es, light/dark and across DST on API 23/34.
- Document measured overview query reductions and keep real-device checks/screenshots pending. Defer F-Droid-stand verification at the user's request; leave existing release guards and metadata unchanged.

- Require release preparation from clean main matching freshly fetched origin/main; reject nonincreasing/out-of-range version codes against exact PR/merge bases, known version tags and F-Droid metadata before signing. Support historical Groovy version syntax and require explicit release-validation or metadata-update mode.
- Serialize eligible release jobs repository-wide without cancelling active releases. Never replace a published APK on retry: retain byte-identical assets, upload missing assets only and fail on differing binaries or query/download errors. Reject F-Droid downgrades and same-code version/hash conflicts; add executed shell/Git regression checks.
- Load toolbar, navigation, filter and sorting icons through the existing AppCompat resource loader; preserve API-23/34 light/dark icons and tints while removing four compat lint warnings.
- Archive the obsolete plan as nonbinding history and document the real API-23/35/36, TalkBack/keyboard and native-theme smoke matrix/result template. Device checks and refreshed screenshots remain pending.

- Synchronize native Material resources, datepicker month names/date formats and light/dark/accent colors with app settings. Preserve settings scroll/tab when language/night changes recreate the activity; retain accent/font crossfades. Resolve System from device resources rather than the app's process-locale override.
- Use shared contrast-safe accent text/native-primary tones on neutral and soft surfaces across all eight colors in light/dark themes; remove separate hard-coded datepicker palettes. Keep app button fills and their black/white foregrounds unchanged.
- Show required-field completion hints even on collapsed cards without blocking draft autosave, lifecycle flush or exit. Empty/whitespace text, empty numbers and zero timers are incomplete; numeric zero is valid. Invalid numbers retain their existing error/data-preservation behavior; timer ticks do not trigger extra saves or repeat unchanged completion announcements.
- Keep all language resources in app bundles without Play Core language downloads; add API-23/34 native locale/palette, settings recreation and required-field regression tests.

- Add contextual accessibility labels for opening, menus, creation, field expansion, numeric adjustments and timer actions; announce selected navigation and expansion state. Increase list action/drag-handle targets and checkbox minimum heights to 48 dp, allowing large-text growth.
- Offer native Move up/Move down accessibility actions and a tap/keyboard reorder menu using the same swap/persistence path as drag. Keep overview reordering restricted to unfiltered manual mode; preserve editor field/record identity after deletion and reordering.
- Dispatch ordinary gesture taps through performClick exactly once, never click on drag/cancel/delete-long-press, and remove stale click-suppression state that could swallow the next tap. Make tracker-selection arrows activate their row.
- Run read-only tests, Android Lint and debug builds for every PR to main, including forks, without duplicate branch builds. Restrict APK artifacts and the API-only preview comment to validated same-repository version PRs; keep signing and release protections unchanged.

- Choose the higher-contrast black/white foreground for filled accent buttons, FAB and selected chips; use theme-aware danger/Stop text, with at least 4.5:1 contrast across all accent colors in light/dark themes.
- Apply shared 48/56/64-dp minimum heights to session numeric/timer inputs and buttons, use real inputs in the settings preview and allow controls to grow for large text instead of clipping. Keep multiline text growing/scrollable up to 3/6/10 visible lines.
- Render tracker/field names, descriptions and values verbatim across languages, including overview previews, filter chips, tracker selection, editor summaries, session hints and app-bar titles; translate UI labels explicitly at generic rendering call sites.

- Flush pending session inputs on backgrounding and before activity destruction; retain failed changes for retry, prevent leaving a session after a failed save, and cancel saves/timer callbacks when deleting or leaving it.
- Preserve the document-picker import/export mode, overview tab and persisted navigation state across activity recreation using AndroidX Activity Result.
- Enable core-library desugaring for supported Android 6 devices instead of raising the minimum SDK.
- Validate backup format/version, duplicate source IDs, field definitions, numeric values and session/tracker/field relationships. Reject conflicting known references atomically while continuing to skip unknown references and support recognized single-tracker JSON.
- Preserve record IDs and creation timestamps on updates, keep new/duplicated/imported trackers at the top of manual ordering, and use monotonic timer timing with one tick chain per running timer.
- Limit JSON imports to 16 MiB, warn that exports are unencrypted, and explicitly exclude cloud backup and device transfer on Android 12+.
- Mark destructive menu actions explicitly instead of inferring them from German labels; remove unused editor/menu code and track implemented/deferred recommendations in `todo.md`.
- Upgrade schema v8 to v9 without resetting data and persist/export/import numeric decimal places. Unsupported older schemas now show an error without deleting data; legacy JSON without decimal places keeps the default of 1.
- Accept decimal commas and points, reject invalid/non-finite values with field errors, preserve existing records on invalid input, and use exact 64-bit integer adjustments with overflow checks.
- Debounce tracker-editor saves for 700 ms, flush before exit/backgrounding/recreation (including confirmed deletions still animating), retain stable new field IDs and keep the editor open on failed saves. Old-screen callbacks cannot save a new editor.
- Move JSON import/export to a recreation-safe worker with its own database helper, fixed per-job mode, duplicate-start prevention, progress and lifecycle-observed results; export a consistent database snapshot.
- Apply shared system-bar/cutout/keyboard WindowInsets to every activity screen and test API 35/36 navigation/IME inset changes. Added regression tests for migrations, decimal roundtrips, numeric boundaries, editor debounce/retry and background transfer lifecycle.
- Defer signing-key storage/configuration work from `todo.md` section 3.4 at the user's request; no local keystore or external signing configuration was changed.

## 1.0.10

- Clarified the standard release path through a matching version branch and same-repository PR into main, with explicit push/PR commands; tags and signed publication remain merge-only.

- Kept overview Filter/Sort buttons aligned and equally tall for multiline labels, and separated their controls/chips from the header and list in a card matching session/tracker backgrounds with accent-colored button text/icons, equal padding and button-to-chip spacing.
- Made filter choices follow current tracker/session data: sessionless trackers disappear from session filters, date ranges/presets follow selected trackers' sessions, and deleted sessions remove obsolete filters and update date bounds. Material calendars enforce these bounds; tracker templates without sessions remain available in the tracker tab.
- Added overview counts, removable filter chips and a centered, scrollable Material filter/sorting popup in the same card style as sorting menus (#21). Select existing trackers and inclusive session date ranges with Material date pickers; sort manually, newest/oldest first or by tracker name.
- Kept filter/sort preferences separate per tab and saved them only on Apply. Date filters use session creation dates, including in the tracker overview; filtering/sorting never overwrites manual ordering or saved values.
- Improved dark-theme contrast for filter chips and unfocused input hints, and closed the activity's database connection during destruction.
- Added the matching version's full changelog to the debug APK PR comment, read from the exact built commit; repeated builds update the existing comment (#25).
- Styled session Plus buttons with the selected accent color and Minus buttons with the same theme-aware gray style as Reset (#22).
- Completed font-size setting support for tracker-editor inputs, type dropdown entries, checkboxes and settings chips from the checklist in #23; existing features remain unchanged.

## 1.0.9

- Added debug APK artifacts and an updated download comment in version-branch PRs. Preview builds run only when PRs are opened, reopened or updated, avoiding duplicate push/PR builds.
- Merging a version PR into main now tests, signs, verifies and publishes the final release, tagging the exact merge commit and updating F-Droid metadata afterwards. Tag pushes no longer publish releases.
- Changed the release script to prepare and push only the version branch, without prematurely creating tags or F-Droid hashes; added release-tooling regression tests.
- Bound the release job to the release environment and pinned workflow actions to verified upstream commit SHAs; environment protection rules and signing secrets must be configured on GitHub before publication.
- Fixed release environment rejection after PR merge by using the trusted main context and verifying the merged commit belongs to main before running project code; signing remains unavailable to unmerged PR heads.
- Fixed release-script tag checks and push references when a version branch and tag have the same name.
- Added GitHub Actions unit tests for PRs from version-prefixed branches (e.g. `v1.2.3` or `v1.2.3-fix`), without requiring release signing secrets.
- Fixed field drag ordering after deleting another field; removed stale editor state and reused the shared back footer and icon helpers.
- Preserved explicit JSON null values when clearing session inputs so previous-value prefill no longer falls back to defaults.
- Made SQLite write failures roll back backup imports instead of silently committing partial data; added regression tests for duplicate records, cleared values, and reorder-after-delete.
- Fixed tracker edits deleting all saved session values, including when only reordering a field.
- Preserved field IDs across editor autosaves and migrated saved value keys when renaming fields. Deleting a field now removes only that field's values.
- Added regression tests for editor drag/autosave, renames, field additions/deletions, duplicates, backup imports, database reopening, and transactional rollback, including updates missing field IDs. Database schema remains v8.
- Simplified UI/database helpers and removed unused paths without changing session editing or persistence; added a regression test for editable controls and debounced autosave.
- Fixed cancelled left-swipe gestures incorrectly initiating delete selection.
- Expanded regression tests for partial-write rollback, editor copy/delete and blank names, autosave timing/exit, prefill, timer cleanup, and delete-gesture/dialog safeguards.

## 1.0.8

- Improved F-Droid metadata, changelogs, and screenshots.
- Release script now creates Fastlane changelogs automatically.

## 1.0.7

- Improved session input performance with debounced, batched field saves.
- Added animated collapse/expand controls for live session fields and a setting for their default start state.
- Aligned live session field cards with the app's shared Material-style card and expand icon design.
- Reworked settings selection controls to keep scroll position on global refreshes and avoid unnecessary local flicker.
- Restored accent color options as colored controls.
- Smoothed settings refreshes with a crossfade after global setting changes.
- Added tests for session batch-save replacement, numeric formatting/parsing, and session field collapse settings.
- Made live session text fields start compact and grow with multiline content, including prefilled values.
- Colored app bar titles and back buttons with the selected accent color.
- Fixed tracker-editor delete gestures so dropdown/input interactions do not trigger delayed or stacked delete dialogs.

## 1.0.6

- Added language selection and multilingual UI support.
- Added F-Droid Fastlane icon metadata.

## 1.0.5

- Removed Android Gradle dependency metadata from release APKs so F-Droid accepts reproducible-build binaries.

## 1.0.4

- Release builds now use JDK 21 to match the F-Droid build server. 
- Added signing-key verification to the GitHub release workflow and release script.
- Added a local helper script to check F-Droid reproducible builds.   

## 1.0.3

- - F-Droid-Metadaten für reproduzierbare Builds ergänzt.
- - Release-Script aktualisiert, damit F-Droid volle Commit-Hashes statt Tags verwendet.
- - F-Droid- und Release-Dokumentation präzisiert.

## 1.0.2

- Gradle-Konfiguration auf die neue Property-Assignment-Syntax mit `=` aktualisiert.

## 1.0.1

- F-Droid/Fastlane-Metadaten und Screenshot für die Paketierung ergänzt.
- Quellcode-Links in README und About-Screen auf `github.com/braunbearded/zaelio` aktualisiert.
- Gradle-Wrapper-Prüfsumme ergänzt, damit der Build reproduzierbarer und prüfbarer ist.
- Release- und Tagging-Dokumentation präzisiert.

## 1.0.0

- Erste öffentliche Version von Zaelio.
- Eigene Tracker, Sessions und lokale SQLite-Speicherung.
- JSON Import/Export für Tracker, Sessions und Backups.
- Helles/dunkles Design, Akzentfarbe, Schriftgröße und Feldgröße.
