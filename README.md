# Qoodle — Android 15 (Pixel 6a) · Material 3

Native Android app for **Android 15 (API 35)** on **Pixel 6a (arm64-v8a)**, written in **Kotlin + Jetpack Compose**, **Material 3 / Material You**. It is a full Moodle client built on **Moodle Web Services** and it ports the logic of `moodle.py` to Android.

## Build

```console
# JDK 17 + Android SDK (platform android-35/36/37, build-tools); see local.properties
./gradlew :app:assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`
(build it locally; no prebuilt APK is bundled).

## Screenshots

| Home | Courses | Analysis |
| --- | --- | --- |
| ![Home](screenshots/home.jpg) | ![Courses](screenshots/courses.jpg) | ![Analysis](screenshots/analyzer.jpg) |

| Appearance | Grades and AI |
| --- | --- |
| ![Appearance](screenshots/appearance.jpg) | ![Grades and AI](screenshots/grades-ai.jpg) |

Create `local.properties` with `sdk.dir` pointing at the Android SDK (Android Studio does this). `targetSdk = 35` (Android 15); `compileSdk = 37`; `minSdk = 26`; `applicationId = com.qoodle.android`; NDK ABIs `arm64-v8a`, `armeabi-v7a`, `x86_64` (Pixel 6a = arm64).

## Login

- **Site URL** (default `https://ucasaslms.org`, same as `moodle.py` `DEFAULT_SITE`).
- **Login + password** → `POST {site}/login/token.php` with `service=moodle_mobile_app`; **password is never stored**; only the returned web-service **token** is saved in app-private `SharedPreferences`. **Password never leaves the app except in the single login request.**
- **Token** tab → paste an existing web-service token.
- The Moodle site must have Web Services + mobile service enabled. Anything `core_webservice_get_site_info.functions` doesn't authorize falls back to **Raw API** or embedded **WebView** with `tool_mobile_get_autologin_key`.
- `invalidtoken` is surfaced (mirrors `moodle.py` relogin-on-invalidtoken logic, adapted for mobile).

## `moodle.py` logic ported (faithful)

**Transport** (`data/MoodleApi.kt`)
- `POST {site}/webservice/rest/server.php`, `wstoken`, `moodlewsrestformat=json`, `wsfunction`, `key=value`, `key[i]=value`, `key[subkey]=value`.
- `norm()`, `POST {site}/login/token.php`, `SERVICE=moodle_mobile_app`, `User-Agent`, `{"exception","errorcode","message"}` → `MoodleException`, `invalidtoken`.
- `download_file_bytes` → `downloadFile()`: strip existing `token`, append `token=…`, `webservice/pluginfile.php`.
- `raw <wsfunction> [k=v...]` → in-app **Raw API** screen; `call()` is public.

**Courses** (`data/CourseAnalysis.kt`)
- `core_course_get_enrolled_courses_by_timeline_classification` for `inprogress`/`all`/`past`/`future`, merged; `core_enrol_get_users_courses`.
- `course_priority_tag`: **Calculus** rank 0 / **Physics** rank 1 (regexes incl. Russian `калкулус/калькулус/матан/математ`, `физик`), in-progress 2, other 3; sort; `_inprogress`.
- `filter_courses` + aliases `calc`,`phys`,`калкулус`,`калькулус`,`матан`,`физика`,`физ`,`phys`.
- `core_course_get_contents`, `mod_page_get_pages_by_courses`, `mod_resource_get_resources_by_courses`, `core_course_get_categories`, `core_course_search_courses`.

**Grades** (`data/GradeEngine.kt`, `data/GradeFetcher.kt`, `data/Category.kt`)
- `gradereport_user_get_grade_items`, `gradereport_user_get_grades_table`, `gradereport_overview_get_course_grades`, `core_grades_get_grades`, `mod_assign_get_assignments`, `gradereport_grader_get_grade_items`.
- `parse_percent_value` (`graderaw/grademax/grademin`, `percentageformatted`, `gradeformatted`, clamp 0..150), `weightraw`/`weightformatted`.
- `CATEGORY_ORDER`, `CATEGORY_TITLES`, `CAT_PATTERNS` (English + Russian), `classify_item_category` + `itemmodule`, `final` exclusion regex.
- `fetch_course_grade_data` + augment un-graded `mod_assign` items + `moodle_course_total`, skip `category`, `graded`.
- **`compute_course_estimation` full port**: per-category `weight×scale`, `drop_lowest`, `expected_count`, `n_total/n_rem`, `played/earned/remaining`, `remaining_cw/final`, `future_convertible`, `earned_total`, `played_weight_total`, `max_possible_overall`, `current_weighted_standing`, `projected_at_current_pace`, `needed_for_target`, **scenarios** for `target` (default **51**, `--target`; hw 100/90/80/70/60/50/0, `min_hw_if_final_100`, infeasible, "already achieved", "math max < target", `future_convertible` sim 90/75, remaining-cw-only), **thresholds** 51/60/70/80/90, `f_at_90`.
- weights chain: **AI** → **`parse_syllabus_weights_heuristic`** → **`build_moodle_gradebook_weights`** → **`build_default_weights`** (Calc/Phys variants, normalize 100, +10 unknown) with `weights_source`.
- `parse_syllabus_weights_heuristic` full port incl. `extract_Grading_section_window`, `LETTER_SCALE_OR_POLICY_RE`, count/each/`drop lowest`, multi-midterm, 70..115 + `len>=2`.
- `category short` labels; `surface`; `report_cat_short`.

**Syllabus** (`data/Syllabus.kt`, `data/HtmlText.kt`, `data/PdfText.kt`, `data/DocxText.kt`, `data/TextExtract.kt`)
- `find_and_read_syllabus`: `core_course_get_contents`, `SYLLABUS_HIGH_RE`, `SYLLABUS_EXCLUDE_RE`, `GRADING_TEXT_HINT_RE`, scoring (+100/+60/+25/+10, +10 pdf/+8 docx, −80), top-4 download, inline `%` sections + `mod_page`, `PDF/DOCX/HTML/TXT`, cache.
- `html_to_text`, `extract_pdf_text` (zlib + `Tj/TJ`, no external libs), `extract_docx_text` (zip XML), `extract_bytes_to_text`, PDF/DOCX magic, ascii fallback.
- `extract_Grading_section_window`, `parse_syllabus_weights_heuristic`, `cmd_syllabus` view, candidates.

**Deadlines** `core_calendar_get_action_events_by_timesort(limitnum=30,timesortfrom=0)`; **`core_calendar_get_calendar_events`**, `core_calendar_get_calendar_monthly_view`, `core_calendar_create_calendar_events`, `core_calendar_delete_calendar_events`, `core_calendar_get_action_events_by_courses`.

**Raw** `cmd_raw`. **probe** `cmd_probe` (`login/token.php` probe). **whoami** `cmd_whoami`. **courses** `cmd_courses`. **grades=analyze** `cmd_grades`→`cmd_analyze`. **analyze** `--target --priority --no-ai --refresh --json` equivalents. 

**AI** (`data/Ai.kt`) `call_ai_llm`: **gemini**, **openrouter**, **openai**, **ollama**, **lmstudio**, **custom**, **off**; `api_key`, `model`, `base_url`, temperature 0.1, `ai_extract_syllabus_weights` (strict JSON, categories, ≥70, `summary_ru`, `passing_grade`, `min_final_score`), `ai_generate_course_advice` (RU 4-6 sentences, exact numbers, syllabus excerpt `extract_Grading_section_window`, `scenarios_for_target`, `remaining_items`), `ai setup/status/off`, key not displayed; `detect_local_llm` (Ollama `:11434`, LM Studio `:1234`) noted.

## "All features regular Moodle can do"

`data/MoodleWs.kt` exposes a comprehensive web-service surface + native UI + WebView fallback:

- **Site**: `core_webservice_get_site_info`, `tool_mobile_get_config`, `tool_mobile_get_autologin_key`, `tool_mobile_get_public_key`, `core_course_check_updates`, `core_webservice_get_site_info.functions`.
- **Courses**: list/search/categories/fields/timeline/past/future/in-progress/favourite, contents, view, completion (`core_completion_*`, `core_completion_update_activity_completion_status`), `core_course_get_course_module`.
- **Activities**: assign (`mod_assign_*`, online-text + file submission, submit-for-grading, `mod_assign_get_submission_status`, `mod_assign_save_grade`, `mod_assign_remove_submission`, `mod_assign_list_participants`), quiz (`mod_quiz_*`, `mod_quiz_start_attempt`, `mod_quiz_get_attempt_data`, `mod_quiz_save_attempt`, `mod_quiz_process_attempt`, `mod_quiz_get_attempt_review`, `mod_quiz_get_attempt_summary`, `mod_quiz_get_user_attempts`, `mod_quiz_get_user_best_grade`, `mod_quiz_get_quiz_access_information`, `mod_quiz_get_quiz_review_options`; native view + web attempt fallback), forum (`mod_forum_*`, discussions/posts/reply/new, subscribe), page, resource/file, folder, url, label, book, lesson, wiki, glossary, chat, choice, feedback, survey, workshop, data, SCORM, LTI, H5P, BigBlueButton (WebView for client-required).
- **Grades**: user report, grader report, overall, totals, category stats, syllabus-weighted estimation, target-51 planner.
- **Calendar**, **Messaging** (`core_message_*`, conversations, send, read, contacts, block), **Notifications** (`core_notification_*`), **Profile/Preferences** (`core_user_*`), **Badges**, **Competencies/learning plans**, **Search** (`core_search_get_results`), **Enrolment** (`enrol_self_enrol_user`, `enrol_guest_enrol_user`, enrolled users), **Notes**, **Comments**, **Tags**, **Ratings**, **Groups**.
- **Everything else**: any `wsfunction` via `call()` / `raw` + embedded Moodle web (`tool_mobile_get_autologin_key` autologin) for activities/settings pages not exposed natively.

Exact feature availability depends on the Moodle server version + which functions are authorized for `moodle_mobile_app` (`core_webservice_get_site_info.functions`).

## Material 3

`ui/theme/Theme.kt`: Material 3, **Material You dynamic color** (Android 12+, toggle), System/Light/Dark, brand fallback scheme, edge-to-edge, splash, `material-icons-extended`, `material3`, adaptive app icon, `targetSdk=35` Android 15, Pixel 6a-friendly 411dp phone layout, `Scaffold` + `NavigationBar`, `TopAppBar`, `Card`, `AssistChip/FilterChip`, `Slider`, `Checkbox`, `OutlinedTextField`, `Button/FilledTonalButton/OutlinedButton/TextButton`, `LinearProgressIndicator/CircularProgressIndicator`, `Badge`, `Surface`, `HorizontalDivider`, **Russian** strings. Locale `ru` for dates.

## Screens

Login · Dashboard (site info, unread, upcoming, priority, quick actions, `functions` count) · Courses (search/priority/filter + priority tags) · Course detail (sections, every `modname`, completion, dates, contents, actions, open in Moodle, grades/analyzer/syllabus) · Grades · **Analyzer (moodle.py `analyze`)** · Syllabus · Deadlines · Calendar · Messaging + Chat · Notifications · Profile + badges · Settings (theme, Material You, target, AI provider/model/key/url, logout) · **Raw API** · WebView · Assign · Quiz · Forum.

## Notes / honesty

- Faithful **logic port**; **not yet validated end-to-end against a live Moodle server** in this environment (no test server/credentials used). Build + `assembleDebug` succeed.
- `moodle.py`'s optional **pypdf** isn't available on Android; `PdfText` is a stdlib-equivalent fallback (scanned PDFs won't yield text). 
- Native **quiz-taking** is shown + `mod_quiz_*` wrappers; full interactive attempt UI falls back to embedded Moodle web to match server question types.
- SSO sites: token/autologin or embedded web.
