# Scribe-Android Changelog

> [!NOTE]
> This repository contains the code for two different applications: Scribe-Android and Conjugate-Android (Scribe-Conjugate for Android). This is the changelog for Scribe-Android. See [CHANGELOG_CONJUGATE.md](./CHANGELOG_CONJUGATE.md) for the Conjugate-Android changelog.

See the [releases for this repository](https://github.com/scribe-org/Scribe-Android/releases) for an up to date list of versions and their release dates. Versions that are marked as released may not yet be on Google Play and other stores if it's within the submission review period.

Scribe-Android tries to follow [semantic versioning](https://semver.org/), a MAJOR.MINOR.PATCH version where increments are made of the:

- MAJOR version when we make incompatible API changes
- MINOR version when we add functionality in a backwards compatible manner
- PATCH version when we make backwards compatible bug fixes

Emojis for the following are chosen based on [gitmoji](https://gitmoji.dev/).

## [Upcoming] Scribe-Android v1.X.Y

### 🐛 Bug Fixes

- Currency key now inserts into the active command bar during Translate, Conjugate, and Plural instead of the host text field ([#962](https://github.com/scribe-org/Scribe-Android/issues/962)).
- Empty email address, web address and password fields no longer start with Shift on, so their first letter is no longer typed as a capital, also after deleting all text with Backspace ([#978](https://github.com/scribe-org/Scribe-Android/issues/978)).

### ♻️ Code Refactoring

- Unified `DataDownloadViewModel` and `ConjugateDataDownloadViewModel` under a shared `BaseDataDownloadViewModel` and `DownloadViewModelConfig` to eliminate duplicated download, update-check, and deletion logic without changing app behavior ([#851](https://github.com/scribe-org/Scribe-Android/issues/851)).

## Scribe-Android v1.4.0

### ✨ New Features

- Added a per-language **Show number row** toggle under Language Settings → Layout to display a dedicated `1–0` row above letter keys, hiding the redundant superscript hints beneath it and scaling row heights slightly ([#968](https://github.com/scribe-org/Scribe-Android/issues/968)).
- Copied images appear as a thumbnail in the keyboard's suggestion bar and can be inserted into apps that support the image format ([#876](https://github.com/scribe-org/Scribe-Android/issues/876)).

### 🐛 Bug Fixes

- Replaced the duplicate `*` on row 2 with `_` and fixed key `7`'s popup characters (`⅚⅝` → `⅞`) in the `?123` symbols layouts, centered key labels using the visible key pill and font metrics, capped label text size on compact rows, and kept the number row visible when switching between `?123` and `ABC` ([#968](https://github.com/scribe-org/Scribe-Android/issues/968)).
- Fixed an issue where pressing Enter in an empty keyboard command could submit the hint as input ([#954](https://github.com/scribe-org/Scribe-Android/issues/954)).
- Email subject, long message, postal address and "Email address" fields are no longer treated as search bars, so they get the normal period and comma keys ([#896](https://github.com/scribe-org/Scribe-Android/issues/896)).
- Matched the conjugation and declension grid container height to the active keyboard height so the keyboard no longer jumps upward when opening those views, and tightened vertical padding inside option buttons so 3-row grids stay readable without clipping ([#923](https://github.com/scribe-org/Scribe-Android/issues/923)).
- Scribe no longer adds or removes spaces around punctuation or turns double-space into a period in password fields ([#945](https://github.com/scribe-org/Scribe-Android/issues/945)).
- The currency key uses each keyboard's own currency until the user picks one, instead of `$` for every language (e.g. `€` for German, `₽` for Russian, `kr` for Swedish, `R$` for Portuguese), and Swedish krona and Brazilian real were added to the default currency options. Long-pressing the currency key shows the other common symbols, including `$` ([#895](https://github.com/scribe-org/Scribe-Android/issues/895)).
- The keyboard stops suggesting a copied image after you paste or dismiss it. Copying the image again brings the suggestion back ([#909](https://github.com/scribe-org/Scribe-Android/pull/909)).
- Fixed a keyboard crash caused by incomplete local language databases. The keyboard remains usable and prompts users to download language data when the database contains no language data tables ([#899](https://github.com/scribe-org/Scribe-Android/issues/899)).
- Fixed key press popup background and Wikidata info icon tint in dark mode ([#767](https://github.com/scribe-org/Scribe-Android/issues/767)).
- Fixed a `NullPointerException` crash when pressing Space on the symbols or numeric keyboard in editors where `getExtractedText()` returns `null` ([#902](https://github.com/scribe-org/Scribe-Android/issues/902)).
- Unified the active `KeyboardBase` instance across `GeneralKeyboardIME` and `KeyboardUIManager` so shift and Caps Lock state stay in sync, and preserved Caps Lock across idle reinitialization within the same input session ([#897](https://github.com/scribe-org/Scribe-Android/issues/897)).
- A language update now downloads and checks the new data contract before replacing any installed data, so a failed contract download no longer leaves new data paired with an outdated contract ([#866](https://github.com/scribe-org/Scribe-Android/issues/866)).
- The clipboard scrollbar sits next to the clips instead of drawing over them ([#886](https://github.com/scribe-org/Scribe-Android/issues/886)).
- Backups and device transfers now copy only your settings, leaving out downloaded language data, dictionaries and clipboard history, so they stay within the Auto Backup size limit ([#863](https://github.com/scribe-org/Scribe-Android/issues/863)).
- A download that would leave language tables empty or unchanged now fails and keeps your existing data, instead of being reported as completed ([#871](https://github.com/scribe-org/Scribe-Android/issues/871)).
- Downloading a language now checks the data version first, so the full dataset is no longer downloaded and then discarded when you are already up to date ([#868](https://github.com/scribe-org/Scribe-Android/issues/868)).
- The bundled translation database is now copied safely, so an interrupted copy can no longer leave translations broken, and it is refreshed when the app is updated ([#865](https://github.com/scribe-org/Scribe-Android/issues/865)).
- You are told to update the app when a newer version of the language data API is available, while your downloads keep working ([#867](https://github.com/scribe-org/Scribe-Android/issues/867)).
- A language update saves the new data contract before replacing data and restores the old one if the update fails, so data and contract stay matched ([#867](https://github.com/scribe-org/Scribe-Android/issues/867)).
- Language data downloads are no longer cut off after five minutes while data is still arriving, and failed requests are retried with a short backoff ([#873](https://github.com/scribe-org/Scribe-Android/issues/873)).
- The app hint call to action button was adjusted to have appropriate width on tablets ([#956](https://github.com/scribe-org/Scribe-Android/issues/956)).
- An incomplete or mismatched response from Scribe-Server is now reported as an invalid response instead of crashing the app ([#872](https://github.com/scribe-org/Scribe-Android/issues/872)).

### 🎨 Design

- The clipboard long-press menu shows pin and delete icons next to its options, and the Pin and Unpin labels are now localized through `Scribe-i18n` ([#885](https://github.com/scribe-org/Scribe-Android/issues/885)).

### ♻️ Code Refactoring

- Standardized Kotlin log tags and preserved stack traces in error and warning logs where appropriate ([#906](https://github.com/scribe-org/Scribe-Android/issues/906)).

### ✅ Tests

- CI caches Gradle with the official `setup-gradle` action so that each job keeps its own dependencies, which avoids the 429 responses from Maven Central ([#939](https://github.com/scribe-org/Scribe-Android/issues/939)).

### ♻️ Code Refactoring

- Data managers now quote dynamic table and column names with `SqlIdentifier` for consistency, and `PluralFormsManager` and `GenderDataManager` have unit tests ([#811](https://github.com/scribe-org/Scribe-Android/issues/811)).

## Scribe-Android v1.3.0

### ✨ New Features

- Autocompletions are highlighted if they are the word the user has typed ([#410](https://github.com/scribe-org/Scribe-Android/issues/410)).
- Noun-gender annotations appear as small colored lines under autocompletions and autosuggestions ([#407](https://github.com/scribe-org/Scribe-Android/issues/407)).
- Declension of words within an interactive UI for Russian and German keyboards. ([#276](https://github.com/scribe-org/Scribe-Android/issues/276))

### 🎨 Design

- Grouped downloaded language packs above the `Update all` action and remaining non-downloaded packs below, and scoped `Update all` to only update packs with available updates ([#773](https://github.com/scribe-org/Scribe-Android/issues/773)).
- The `Update all` action below the downloaded language packs on the data download screen is now an orange CTA button instead of light blue text, for better accessibility ([#891](https://github.com/scribe-org/Scribe-Android/issues/891)).
- Updated the installation and tutorial screens to display the globe, keyboard, and microphone keyboard-switcher icons inline with the updated `i18n` strings ([#815](https://github.com/scribe-org/Scribe-Android/issues/815)) and transitioned the temporary clipboard and Roboto license fallback strings to `Scribe-i18n` ([#822](https://github.com/scribe-org/Scribe-Android/issues/822)).
- Keyboard rows are 52dp instead of 58dp on phones in portrait, the extra space under the keyboard is 4dp instead of 10dp so the bottom row lines up with other keyboards, and the small number hints on the top row are smaller and sit in the top right corner of the key ([#792](https://github.com/scribe-org/Scribe-Android/issues/792)).
- Added named shape values to the theme: corner sizes, a pill shape, border widths and elevations in `Shapes.kt` and matching `shape_*` dimens. Nothing uses them yet, so the app looks the same ([#828](https://github.com/scribe-org/Scribe-Android/issues/828)).
- Improved the clipboard UI (icons, spacing, top bar alignment, rounded long-press popup) and kept pinned entries on clear ([#780](https://github.com/scribe-org/Scribe-Android/issues/780)).
- App cards, CTA buttons and list rows now use the named shape values from `ScribeShapes` instead of hardcoded 4dp, 8dp and 12dp corners. The language and currency list cards go from 10dp to 12dp to match the other cards, and everything else looks the same ([#849](https://github.com/scribe-org/Scribe-Android/issues/849)).

### 🐛 Bug Fixes

- Synced auto-capitalization and autocompletion/suggestion state when the cursor or selection moves inside a text field ([#848](https://github.com/scribe-org/Scribe-Android/issues/848)).
- Each Scribe keyboard now shows its language in the system keyboard list, like "Scribe - English", so the keyboards can be told apart on Samsung ([#890](https://github.com/scribe-org/Scribe-Android/issues/890)).
- Stabilized IME window insets and navigation bar updates when switching from floating mode back to normal (docked) mode to prevent transient layout jumps ([#857](https://github.com/scribe-org/Scribe-Android/issues/857)).
- The keyboard reloads language data only when the language or its data files change, instead of every time a text field is focused `AutoSuggestionDataManager` now closes its database, and the unused placeholder conjugation lookups on load were removed ([#840](https://github.com/scribe-org/Scribe-Android/issues/840)).
- Updated inline keyboard-switcher icon stand-in text to use localized `Scribe-i18n` accessibility labels so screen readers announce readable names instead of internal placeholder IDs.
- Keyboard rows are 58dp instead of 24dp on screens 600–719dp wide in portrait, so keys are no longer squashed on foldables and small tablets ([#832](https://github.com/scribe-org/Scribe-Android/issues/832)).
- Fixed language downloads getting stuck after a failed retry and update checks losing their progress indicator when the language list refreshed ([#847](https://github.com/scribe-org/Scribe-Android/issues/847)).
- Fixed a bug where choosing an emoji from the picker could delete the word before the cursor if it matched an emoji keyword ([#861](https://github.com/scribe-org/Scribe-Android/issues/861)).
- Added the emojis from Unicode 16.0, 17.0 and 18.0 that were missing from the emoji keyboard ([#874](https://github.com/scribe-org/Scribe-Android/issues/874)).
- Data update detection now compares full timestamps instead of calendar days, so a second data publish on the same day is no longer missed ([#869](https://github.com/scribe-org/Scribe-Android/issues/869)).

### 🔒 Security

- The keyboard no longer shows the typed word, autocompletions or suggestions in password and no-suggestions fields, and no longer looks up what is typed there ([#839](https://github.com/scribe-org/Scribe-Android/issues/839)).
- Various unneeded logs were removed from the codebase to improve privacy and noise ([#741](https://github.com/scribe-org/Scribe-Android/issues/741)).

### 🌐 Localization

- Enabled Greek (`el`), Japanese (`ja`), Kannada (`kn`), Nepali (`ne`), and Tamil (`ta`) app localizations in `locales_config.xml`.

## Scribe-Android v1.2.0

### ✨ New Features

- The "Regularly update data" switch is saved and defaults to off. When it is on, the app checks Scribe-Server for newer language data immediately and once during the second week of each month, then posts a quiet local notification, once for each new data version. Turning the switch back on reports a pending update right away. If notifications are not allowed, the switch stays off and opens the notification settings. It does not download the data ([#768](https://github.com/scribe-org/Scribe-Android/issues/768)).
- Pre-populated the keyboard clipboard with pinned onboarding tip clips on first open ([#802](https://github.com/scribe-org/Scribe-Android/issues/802)).

### 🎨 Design

- Bundled Roboto fonts (regular, medium and bold) in `res/font` and pointed `Typography.kt` and XML `fontFamily` at them ([#785](https://github.com/scribe-org/Scribe-Android/issues/785)).
- Compose screens use the shared `scribe_*` colors where the hex is identical in light and dark: the hint and confirmation dialog blue, the confirmation dialog and tutorial button text, the tutorial correct-answer green, the download button label and the bottom bar grey. Small intentional changes agreed on the pull request: the hint dialog icon uses `scribe_button` like the confirmation dialog (darker orange in dark mode), the "Update all" and "Keyboard settings" links use `scribe_accent_blue` (lighter blue in light mode), and the tutorial's wrong-answer text uses `scribe_delete` instead of `#E53935` ([#784](https://github.com/scribe-org/Scribe-Android/issues/784)).
- The tutorial's success and error colors, and the step button (container, label and border), follow Scribe's own dark mode setting instead of the phone's night mode. The step button uses the same dark CTA styling as "Start full tutorial", and its label is Next on every stage except the last step of Noun plurals, which is Finish tutorial ([#818](https://github.com/scribe-org/Scribe-Android/issues/818)).

### ♻️ Code Refactoring

- Punctuation character sets were centralized in `Constants.kt` to avoid duplication and ensure consistent usage across `KeyHandler` and `SpaceKeyProcessor` ([#776](https://github.com/scribe-org/Scribe-Android/issues/776)).
- The unused Material color swatches (`md_*`), the `AppTheme` swatch styles and the unused `arrays.xml` color lists were removed. The few greys that are still used keep the same hex, so no pixel changes ([#786](https://github.com/scribe-org/Scribe-Android/issues/786)).

## Scribe-Android v1.1.0

### ✨ New Features

- Added a setting to enable or disable the keyboard clipboard feature, including an in-panel toggle and an off-state view ([#801](https://github.com/scribe-org/Scribe-Android/issues/801)).

### 🗃️ Data

- Downloaded language data can be deleted via a trashcan icon in the download UI ([#769](https://github.com/scribe-org/Scribe-Android/issues/769)).
- A monthly workflow now can checks Unicode emoji emoji-test.txt and opens a pull request adding any emojis that are missing from emoji_spec.txt. ([#882](https://github.com/scribe-org/Scribe-Android/issues/882))

### 🎨 Design

- Compose theme colors now come from the shared `scribe_*` resources. Dark mode button text stays orange on orange. The dark caption uses the named token `#CAC4D0`, the same grey this slot already used ([#782](https://github.com/scribe-org/Scribe-Android/issues/782)).
- The keyboard reads the shared `scribe_*` colors instead of hex literals. Small intentional changes: the light invalid and already-plural bar matches the keyboard background, dark letter keys use `scribe_key`, suggestions match the key labels, Enter, delete, shift and the mode key use the Figma special-key colors, and the clipboard clear-all icon uses the new `scribe_delete` red, and the Wikidata info-panel page dots use the key text color when active and `scribe_caption` when not ([#783](https://github.com/scribe-org/Scribe-Android/issues/783)).
- Notification toasts now match the CTA buttons: black text on orange in light mode, and orange text on a translucent orange background with an orange border in dark mode, improving contrast ([#778](https://github.com/scribe-org/Scribe-Android/issues/778)).

### 🐛 Bug Fixes

- ProGuard keep rules and defensive fallbacks in NativeSuggestionEngine were added for JNI-bound classes and methods, preventing crashes in release builds ([#796](https://github.com/scribe-org/Scribe-Android/issues/796)).
- Word-by-word deletion now works properly on long backspace press when enabled in settings ([#774](https://github.com/scribe-org/Scribe-Android/issues/774)).
- Auto-capitalization now activates after sentence-ending punctuation (`.`, `!`, `?`) when typing a space manually ([#776](https://github.com/scribe-org/Scribe-Android/issues/776)).
- Inconsistencies in BackspaceHandler were resolved so emojis delete as complete grapheme clusters without corrupting surrogate pairs, contractions with curly apostrophes delete as single words, and the shift state updates the keyboard view when backspace is pressed ([#807](https://github.com/scribe-org/Scribe-Android/issues/807)).
- Tapping `?123` on the secondary symbols layout (`=\<`) now returns to the primary symbols layout instead of switching back to letters ([#830](https://github.com/scribe-org/Scribe-Android/pull/830)).

### 🔒 Security

- The unused `WRITE_EXTERNAL_STORAGE` permission was removed so the app requests only network access ([#791](https://github.com/scribe-org/Scribe-Android/issues/791)).
- The unused `USE_FINGERPRINT` permission was removed as it's unneeded for the application ([#791](https://github.com/scribe-org/Scribe-Android/issues/791)).

### ♻️ Code Refactoring

- The unused `androidx.biometric` and `androidx.documentfile` dependencies were removed ([#791](https://github.com/scribe-org/Scribe-Android/issues/791)).

### ✅ Tests

- A CI smoke test workflow and R8 minification verification were added to test minified builds on emulators and prevent crash regressions ([#799](https://github.com/scribe-org/Scribe-Android/issues/799)).

## Scribe-Android v1.0.0

### MVP release of Scribe - Language Keyboards on Android

### 🚀 Deployment

- Releasing to the Google Play Store.

### ⌨️ Keyboards

- Keyboards for English, French, German, Italian, Portuguese, Russian, Spanish and Swedish.
- Keyboards can easily be individually installed based on the language the user speaks ([#15](https://github.com/scribe-org/Scribe-Android/issues/15)).

### ✨ New Features

- Keyboard extensions that can be used in any app.
- Annotation of words in the command bar including the genders of nouns and cases that follow prepositions ([#135](https://github.com/scribe-org/Scribe-Android/issues/135), [#136](https://github.com/scribe-org/Scribe-Android/issues/136), [#275](https://github.com/scribe-org/Scribe-Android/issues/275)).
- The Scribe command UI can be displayed by pressing the Scribe Key ([#16](https://github.com/scribe-org/Scribe-Android/issues/16), [#89](https://github.com/scribe-org/Scribe-Android/issues/89), [#137](https://github.com/scribe-org/Scribe-Android/issues/137)).
- Basic translations from any keyboard language into any other keyboard language ([#265](https://github.com/scribe-org/Scribe-Android/issues/265), [#266](https://github.com/scribe-org/Scribe-Android/issues/266)).
- Querying the plurals of nouns ([#272](https://github.com/scribe-org/Scribe-Android/issues/272), [#421](https://github.com/scribe-org/Scribe-Android/issues/421), [#466](https://github.com/scribe-org/Scribe-Android/issues/466), [#467](https://github.com/scribe-org/Scribe-Android/issues/467)).
- Conjugations of verbs within an interactive UI ([#268](https://github.com/scribe-org/Scribe-Android/issues/268), [#270](https://github.com/scribe-org/Scribe-Android/issues/270), [#598](https://github.com/scribe-org/Scribe-Android/issues/598), [#744](https://github.com/scribe-org/Scribe-Android/issues/744)).
- Instructions for how to install keyboards are provided to the user on the Installation tab ([#113](https://github.com/scribe-org/Scribe-Android/issues/113)).
- Autosuggestions and autocompletions are displayed as the user types ([#408](https://github.com/scribe-org/Scribe-Android/issues/408), [#409](https://github.com/scribe-org/Scribe-Android/issues/409), [#551](https://github.com/scribe-org/Scribe-Android/issues/551)).
- Profanity is removed from autosuggestions and autocompletions ([#665](https://github.com/scribe-org/Scribe-Android/issues/665)).
- Emojis can be selected as autosuggestions and autocompletions ([#66](https://github.com/scribe-org/Scribe-Android/issues/66), [#138](https://github.com/scribe-org/Scribe-Android/issues/138), [#313](https://github.com/scribe-org/Scribe-Android/issues/313), [#428](https://github.com/scribe-org/Scribe-Android/issues/428), [#637](https://github.com/scribe-org/Scribe-Android/issues/637)).
- An integrated emoji keyboard is included in the keyboard ([#425](https://github.com/scribe-org/Scribe-Android/issues/425), [#654](https://github.com/scribe-org/Scribe-Android/issues/654)).
- An integrated numeric keyboard is included when the user is typing in numeric form fields ([#607](https://github.com/scribe-org/Scribe-Android/issues/607)).
- A clipboard can be accessed for copying and pasting texts by long holding the emoji key ([#459](https://github.com/scribe-org/Scribe-Android/issues/459), [#642](https://github.com/scribe-org/Scribe-Android/issues/642), [#663](https://github.com/scribe-org/Scribe-Android/issues/663)).
- The keyboard can float via a key that is pressed when long holding the emoji key ([#261](https://github.com/scribe-org/Scribe-Android/issues/261)).
- Text proxy labels guide the user through Scribe commands ([#271](https://github.com/scribe-org/Scribe-Android/issues/271)).
- Invalid state labels explain to the user why a command hasn't worked ([#273](https://github.com/scribe-org/Scribe-Android/issues/273), [#274](https://github.com/scribe-org/Scribe-Android/issues/274), [#421](https://github.com/scribe-org/Scribe-Android/issues/421), [#553](https://github.com/scribe-org/Scribe-Android/issues/553)).
- Base keyboard functionality like double space periods, auto capitalization auto spacing have been included ([#20](https://github.com/scribe-org/Scribe-Android/issues/20), [#447](https://github.com/scribe-org/Scribe-Android/issues/447), [#669](https://github.com/scribe-org/Scribe-Android/issues/669)).
- Menu items have been provided to enable or disable keyboard functionalities ([#64](https://github.com/scribe-org/Scribe-Android/issues/64), [#65](https://github.com/scribe-org/Scribe-Android/issues/65)).
- Menu items have been provided to customize the keyboard UI ([#148](https://github.com/scribe-org/Scribe-Android/issues/148)).
- The application and community's relationship to the Wikimedia movement is explained in app ([#52](https://github.com/scribe-org/Scribe-Android/issues/52)).
- The Wikimedia and Scribe screen was updated to reference Wiktionary rather than Wikipedia with updated text and Wiktionary logo, reflecting Scribe's use of Wiktionary translation data ([#754](https://github.com/scribe-org/Scribe-Android/issues/754)).
- Vibrate on keypress and key click functionalities are included ([#405](https://github.com/scribe-org/Scribe-Android/issues/405), [#406](https://github.com/scribe-org/Scribe-Android/issues/406)).
- An in-app tutorial is provided to detail functionalities of the application ([#602](https://github.com/scribe-org/Scribe-Android/issues/602), [#615](https://github.com/scribe-org/Scribe-Android/issues/615), [#616](https://github.com/scribe-org/Scribe-Android/issues/616)).
- The user is able to easily rate the application, with installer-aware routing to the appropriate store ([#165](https://github.com/scribe-org/Scribe-Android/issues/165), [#640](https://github.com/scribe-org/Scribe-Android/issues/640)).

### 🗃️ Data

- SQLite databases have been set up for all data needed for the keyboards ([#87](https://github.com/scribe-org/Scribe-Android/issues/87)).
- Calls are made to the [Scribe-Server API](https://scribe-server.toolforge.org/) hosted on Toolforge to download language data and insert it into SQLite tables ([#547](https://github.com/scribe-org/Scribe-Android/issues/547), [#626](github.com/scribe-org/Scribe-Android/issues/626)).
- The user is directed to download data in the keyboard UI if they access it with empty databases ([#581](https://github.com/scribe-org/Scribe-Android/issues/581), [#650](https://github.com/scribe-org/Scribe-Android/issues/650)).
- The data download UI was created to download data for any keyboards that have been installed ([#437](https://github.com/scribe-org/Scribe-Android/issues/437), [#439](https://github.com/scribe-org/Scribe-Android/issues/439), [#513](https://github.com/scribe-org/Scribe-Android/issues/513), [#520](https://github.com/scribe-org/Scribe-Android/issues/520), [#554](https://github.com/scribe-org/Scribe-Android/issues/554)).
- Network indicators for data request have been added to the application and are shown via toasts ([#651](https://github.com/scribe-org/Scribe-Android/issues/651)).
- Language data contracts were updated to use nested nouns and verbs structures, bundled contract assets were removed, and dynamic contract downloads from Scribe-Server were connected to local storage ([#714](https://github.com/scribe-org/Scribe-Android/issues/714)).

### 🎨 Design

- Named `scribe_*` color tokens record the light and dark hexes the app already uses. No screen color changes ([#781](https://github.com/scribe-org/Scribe-Android/issues/781)).
- The Scribe key and command bar where Scribe commands are triggered ([#16](https://github.com/scribe-org/Scribe-Android/issues/16)).
- 3x2 and other conjugation tables from which conjugations can be selected in the Conjugate command ([#267](https://github.com/scribe-org/Scribe-Android/issues/267), [#270](https://github.com/scribe-org/Scribe-Android/issues/270), [#496](https://github.com/scribe-org/Scribe-Android/issues/496), [#523](https://github.com/scribe-org/Scribe-Android/issues/523)).
- The return key is colored Scribe blue when commands are being triggered to let the user know that that is what they need to press to finish the command ([#160](https://github.com/scribe-org/Scribe-Android/issues/160)).
- Dark mode compatibility through a responsive color scheme ([#25](https://github.com/scribe-org/Scribe-Android/issues/25), [#51](https://github.com/scribe-org/Scribe-Android/issues/51), [#116](https://github.com/scribe-org/Scribe-Android/issues/116), [#121](https://github.com/scribe-org/Scribe-Android/issues/121), [#155](https://github.com/scribe-org/Scribe-Android/issues/155), [#161](https://github.com/scribe-org/Scribe-Android/issues/161), [#543](https://github.com/scribe-org/Scribe-Android/issues/543)).
- The application menu follows modern Android styling ([#114](https://github.com/scribe-org/Scribe-Android/issues/114), [#150](https://github.com/scribe-org/Scribe-Android/issues/150), [#217](https://github.com/scribe-org/Scribe-Android/issues/217), [#246](https://github.com/scribe-org/Scribe-Android/issues/246), [#247](https://github.com/scribe-org/Scribe-Android/issues/247), [248](https://github.com/scribe-org/Scribe-Android/issues/248), [#256](https://github.com/scribe-org/Scribe-Android/issues/256)).
- Clear directions and an install button are displayed in the keyboard settings sub menu when no keyboard is installed ([#753](https://github.com/scribe-org/Scribe-Android/issues/753)).
- Sub-menu settings options for translation source language, default keyboard layout, and default currency symbol now display their current values next to the navigation chevron ([#751](https://github.com/scribe-org/Scribe-Android/issues/751)).

### 🌐 Localization

- The application has been localized into many languages using [Weblate](https://weblate.org/en/) and the [Scribe-i18n](https://github.com/scribe-org/Scribe-i18n) project as a central Git submodule of localizations ([#44](https://github.com/scribe-org/Scribe-Android/issues/44), [#95](https://github.com/scribe-org/Scribe-Android/issues/95), [#214](https://github.com/scribe-org/Scribe-Android/issues/214), [#527](https://github.com/scribe-org/Scribe-Android/issues/527)).

### ✅ Tests

- [ktlint](https://github.com/ktlint/ktlint) and [detekt](https://github.com/detekt/detekt) linting was added to the project to validate code quality and standards ([#70](https://github.com/scribe-org/Scribe-Android/issues/70), [#354](https://github.com/scribe-org/Scribe-Android/issues/354)).
- Unit tests and code coverage were written for the project ([#181](https://github.com/scribe-org/Scribe-Android/issues/181), [#196](https://github.com/scribe-org/Scribe-Android/issues/196)).
- GitHub Actions based CI was set up with unit and instrumentation tests ([#195](https://github.com/scribe-org/Scribe-Android/issues/195), [#212](https://github.com/scribe-org/Scribe-Android/issues/212), [#422](https://github.com/scribe-org/Scribe-Android/issues/422), [#580](https://github.com/scribe-org/Scribe-Android/issues/580)).
- prek based pre-commit hooks were added to the repo to catch common mistakes on commit ([#215](https://github.com/scribe-org/Scribe-Android/issues/215)).
- A CI workflow to enforces `CHANGELOG.md` or `CHANGELOG_CONJUGATE.md` updates on all PRs targeting `main`, with support for a `no-changelog` label to skip the check when appropriate.

### 📝 Documentation

- Functions in the application have been documented ([#18](https://github.com/scribe-org/Scribe-Android/issues/18), [#354](https://github.com/scribe-org/Scribe-Android/issues/354)).

### 🐛 Bug Fixes

- The keyboard service no longer crashes when an editor starts input with no `EditorInfo` ([#699](https://github.com/scribe-org/Scribe-Android/issues/699)).
- Downloading or checking for language data updates no longer crashes the app when the server returns a malformed timestamp ([#700](https://github.com/scribe-org/Scribe-Android/issues/700)).
- Native dictionaries are re-extracted after an app update so autosuggestions no longer use dictionaries from a previous install ([#701](https://github.com/scribe-org/Scribe-Android/issues/701)).
- Tutorial practice text is now preserved across configuration changes such as device rotation ([#736](https://github.com/scribe-org/Scribe-Android/issues/736)).
- Verb conjugation lookups in the keyboard now support case-insensitive matching, inflected forms, and fallback to downloaded language databases, resolving "Not in Wikidata" errors ([#598](https://github.com/scribe-org/Scribe-Android/issues/598), [#738](https://github.com/scribe-org/Scribe-Android/issues/738)).
- Active command bar is now properly hidden when opening the clipboard panel, emoji palette, or Wikidata info explanation, preventing toolbar doubling on return to normal keyboard UI ([#749](https://github.com/scribe-org/Scribe-Android/issues/749)).
- Spell check error underlines no longer appear on command bar placeholder text and foreign language words ([#748](https://github.com/scribe-org/Scribe-Android/issues/748)).
- The clipboard panel and Wikidata information panels now properly follow dark mode styling when dark mode is enabled ([#761](https://github.com/scribe-org/Scribe-Android/issues/761)).
- The IME layout no longer expands past the bottom of the screen and clips the bottom key row when language data has not been downloaded: the empty state banner uses `match_parent` width inside its vertical `LinearLayout` parent instead of `0dp`, which wrapped its text one character per line ([#770](https://github.com/scribe-org/Scribe-Android/issues/770)).
- The keyboard view no longer forms a circular vertical constraint with the floating keyboard drag bar. The drag bar now hangs below the keyboard in one direction, so the `wrap_content` IME root is not stretched to the full window height and floating mode still has room for the drag handle ([#770](https://github.com/scribe-org/Scribe-Android/issues/770)).

### 🔒 Security

- Clipboard history is excluded from Android Auto Backup and device-to-device transfer so that copied text never leaves the device ([#695](https://github.com/scribe-org/Scribe-Android/issues/695)).

### ⚖️ Legal

- All code has been developed under the GNU General Public License (GPL-3.0) ([#301](https://github.com/scribe-org/Scribe-Android/issues/301)).
- The legal policies of the application are displayed to the user in the About tab ([#58](https://github.com/scribe-org/Scribe-Android/issues/58)).
- A privacy policy was provided to make clear that policies around user data and their security ([#59](https://github.com/scribe-org/Scribe-Android/issues/59)).
- Third party licensed code used in the development of the project were detailed ([#60](https://github.com/scribe-org/Scribe-Android/issues/60)).

### ♻️ Code Refactoring

- Code quality improvements were continuously done to assure that the application is easy to maintain and meets Kotlin standards ([#426](https://github.com/scribe-org/Scribe-Android/issues/426)).
- `KeyboardLayoutHandler` was extracted from `GeneralKeyboardIME` to encapsulate layout XML resolution, symbol keyboard mapping, and width calculations ([#426](https://github.com/scribe-org/Scribe-Android/issues/426)).
- `ShiftHandler` was extracted from `GeneralKeyboardIME` to encapsulate shift state machine toggling, double-tap caps lock lock timing, and keyboard layout mode switching ([#426](https://github.com/scribe-org/Scribe-Android/issues/426)).
- Non-null assertions (!!) were removed from the codebase ([#705](https://github.com/scribe-org/Scribe-Android/issues/705)).
