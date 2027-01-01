# Conjugate-Android Changelog

> [!NOTE]
> This repository contains the code for two different applications: Scribe-Android and Conjugate-Android (Scribe-Conjugate for Android). This is the changelog for Conjugate-Android. See [CHANGELOG.md](./CHANGELOG.md) for the Scribe-Android changelog.

See the [releases for this repository](https://github.com/scribe-org/Scribe-Android/releases) for an up to date list of versions and their release dates. Versions that are marked as released may not yet be on Google Play and other stores if it's within the submission review period.

Conjugate-Android tries to follow [semantic versioning](https://semver.org/), a MAJOR.MINOR.PATCH version where increments are made of the:

- MAJOR version when we make incompatible API changes
- MINOR version when we add functionality in a backwards compatible manner
- PATCH version when we make backwards compatible bug fixes

Emojis for the following are chosen based on [gitmoji](https://gitmoji.dev/).

## [Upcoming] Conjugate-Android v1.X.Y

### 🐛 Bug Fixes

- The verb search now finds English and Swedish verbs whose base form is stored in the `simplePresent` or `activeInfinitive` column, so it is no longer limited to a handful of English and Swedish verbs ([#969](https://github.com/scribe-org/Scribe-Android/issues/969)).
- The verb search now shows the shortest matching verbs first, so an exact match such as `go` or `ver` is always shown even when more than ten longer verbs start with the same letters ([#964](https://github.com/scribe-org/Scribe-Android/issues/964)).
- Unified the Conjugate tab hint preference key with `hint_shown_main` (removing `hint_shown_conjugate`) so tapping **Reset app hints** in Conjugate-Android persists across app restarts ([#972](https://github.com/scribe-org/Scribe-Android/issues/972)).

### ♻️ Code Refactoring

- Unified `DataDownloadViewModel` and `ConjugateDataDownloadViewModel` under a shared `BaseDataDownloadViewModel` and `DownloadViewModelConfig` to eliminate duplicated download, update-check, and deletion logic without changing app behavior ([#851](https://github.com/scribe-org/Scribe-Android/issues/851)).

## Conjugate-Android v1.4.0

### ✨ New Features

- Added a delete button to the left of each entry in the Recently conjugated list so individual verbs can be removed immediately without a confirmation dialog ([#932](https://github.com/scribe-org/Scribe-Android/issues/932)).
- Added a Capitalize Conjugations Button to the conjugation screen: a single press switches the verb and its conjugations between lower case and capitalized, and a double press switches them to upper case. Searching with a capitalized or upper case query shows the results, and opens the conjugations, in that case ([#940](https://github.com/scribe-org/Scribe-Android/issues/940)).

### 🎨 Design

- Show the initial no-data Conjugate screen ("Download data to start conjugating!") without the verb search or recently conjugated sections until at least one language pack is downloaded ([#929](https://github.com/scribe-org/Scribe-Android/issues/929)).
- Removed the play button icon from the Conjugate verb search bar and styled the clear button as an orange circular CTA button ([#930](https://github.com/scribe-org/Scribe-Android/issues/930)).
- The tense dropdown and the Capitalize Conjugations Button on the conjugation screen now use the same orange as the other buttons, and the button uses the design colors when it is active. In dark mode the tense dropdown and its options use the same CTA style as the other buttons, with a see-through orange, orange text and an orange border. The tense dropdown now uses an up and down chevron icon, and its options open a little below the selector with the same color, width and rounded corners, in the same text style as the table headers. The first conjugation table sits closer to the dropdown, and the tables no longer have an orange outline ([#937](https://github.com/scribe-org/Scribe-Android/issues/937)).
- Styled the Conjugate `Clear all` button in red with a trashcan icon matching the download screen's delete button, and added a confirmation dialog before clearing recently conjugated verbs ([#931](https://github.com/scribe-org/Scribe-Android/issues/931)).

### 🐛 Bug Fixes

- Capitalized and uppercase Cyrillic and accented verbs (such as Russian `Быть` or French `Être`) now match stored verbs during Conjugate search and lookup ([#950](https://github.com/scribe-org/Scribe-Android/issues/950)).
- A language update now downloads and checks the new data contract before replacing any installed data, so a failed contract download no longer leaves new data paired with an outdated contract ([#866](https://github.com/scribe-org/Scribe-Android/issues/866)).
- The Conjugate app no longer ships the keyboard translation database and dictionaries, making it about 124 MB smaller before compression ([#864](https://github.com/scribe-org/Scribe-Android/issues/864)).
- Backups and device transfers now copy only your settings, leaving out downloaded verb data, so they stay within the Auto Backup size limit ([#863](https://github.com/scribe-org/Scribe-Android/issues/863)).
- A download that would leave language tables empty or unchanged now fails and keeps your existing data, instead of being reported as completed ([#871](https://github.com/scribe-org/Scribe-Android/issues/871)).
- Downloading a language now checks the data version first, so the full dataset is no longer downloaded and then discarded when you are already up to date ([#868](https://github.com/scribe-org/Scribe-Android/issues/868)).
- Long verb search results and the recently conjugated list now scroll all the way to the tab bar instead of being cut off by padding above it ([#933](https://github.com/scribe-org/Scribe-Android/issues/933)).
- You are told to update the app when a newer version of the language data API is available, while your downloads keep working ([#867](https://github.com/scribe-org/Scribe-Android/issues/867)).
- A language update saves the new data contract before replacing data and restores the old one if the update fails, so data and contract stay matched ([#867](https://github.com/scribe-org/Scribe-Android/issues/867)).
- Language data downloads are no longer cut off after five minutes while data is still arriving, and failed requests are retried with a short backoff ([#873](https://github.com/scribe-org/Scribe-Android/issues/873)).
- The app hint call to action button was adjusted to have appropriate width on tablets ([#956](https://github.com/scribe-org/Scribe-Android/issues/956)).
- An incomplete or mismatched response from Scribe-Server is now reported as an invalid response instead of crashing the app ([#872](https://github.com/scribe-org/Scribe-Android/issues/872)).

### ✅ Tests

- CI caches Gradle with the official `setup-gradle` action so that each job keeps its own dependencies, which avoids the 429 responses from Maven Central ([#939](https://github.com/scribe-org/Scribe-Android/issues/939)).

### ♻️ Code Refactoring

- Standardized Kotlin log tags and preserved stack traces in error and warning logs where appropriate ([#906](https://github.com/scribe-org/Scribe-Android/issues/906)).

## Conjugate-Android v1.3.0

### 🎨 Design

- Grouped downloaded conjugate packs above the `Update all` action and remaining non-downloaded packs below, and scoped `Update all` to only update packs with available updates ([#773](https://github.com/scribe-org/Scribe-Android/issues/773)).
- The `Update all` action below the downloaded conjugate packs on the data download screen is now an orange CTA button instead of light blue text, for better accessibility ([#891](https://github.com/scribe-org/Scribe-Android/issues/891)).
- Added named shape values to the theme: corner sizes, a pill shape, border widths and elevations in `Shapes.kt` and matching `shape_*` dimens. Nothing uses them yet, so the app looks the same ([#828](https://github.com/scribe-org/Scribe-Android/issues/828)).
- App cards, CTA buttons and list rows now use the named shape values from `ScribeShapes` instead of hardcoded 4dp, 8dp and 12dp corners. The language and currency list cards go from 10dp to 12dp to match the other cards, and everything else looks the same ([#849](https://github.com/scribe-org/Scribe-Android/issues/849)).

### 🐛 Bug Fixes

- Fixed language downloads getting stuck after a failed retry and update checks losing their progress indicator when the language list refreshed.
- Update checks now compare only the verbs table's version, so changes to other tables no longer show an update that downloads nothing new ([#870](https://github.com/scribe-org/Scribe-Android/issues/870)).
- Data update detection now compares full timestamps instead of calendar days, so a second verb data publish on the same day is no longer missed ([#869](https://github.com/scribe-org/Scribe-Android/issues/869)).

### 🌐 Localization

- Enabled Greek (`el`), Japanese (`ja`), Kannada (`kn`), Nepali (`ne`), and Tamil (`ta`) app localizations in `locales_config.xml`.

## Conjugate-Android v1.2.0

### ✨ New Features

- The "Regularly update data" switch is saved and defaults to off. When it is on, the app checks Scribe-Server for newer verb data immediately and once during the second week of each month, then posts a quiet local notification, once for each new data version. Turning the switch back on reports a pending update right away. If notifications are not allowed, the switch stays off and opens the notification settings. It does not download the data ([#768](https://github.com/scribe-org/Scribe-Android/issues/768)).

### 🎨 Design

- The "Choose a conjugation below" section was removed from the Conjugate landing page ([#823](https://github.com/scribe-org/Scribe-Android/issues/823)).
- Bundled Roboto fonts (regular, medium and bold) in `res/font` and pointed `Typography.kt` and XML `fontFamily` at them ([#785](https://github.com/scribe-org/Scribe-Android/issues/785)).
- Compose screens use the shared `scribe_*` colors where the hex is identical in light and dark: the hint and confirmation dialog blue, the confirmation dialog and tutorial button text, the tutorial correct-answer green, the download button label and the bottom bar grey. Small intentional changes agreed on the pull request: the hint dialog icon uses `scribe_button` like the confirmation dialog (darker orange in dark mode), the "Update all" and "Keyboard settings" links use `scribe_accent_blue` (lighter blue in light mode), and the tutorial's wrong-answer text uses `scribe_delete` instead of `#E53935` ([#784](https://github.com/scribe-org/Scribe-Android/issues/784)).

### ♻️ Code Refactoring

- The unused Material color swatches (`md_*`), the `AppTheme` swatch styles and the unused `arrays.xml` color lists were removed. The few greys that are still used keep the same hex, so no pixel changes ([#786](https://github.com/scribe-org/Scribe-Android/issues/786)).

## Conjugate-Android v1.1.0

### 🗃️ Data

- Downloaded conjugate data can be deleted via a trashcan icon in the download UI ([#769](https://github.com/scribe-org/Scribe-Android/issues/769)).

### 🎨 Design

- Compose theme colors now come from the shared `scribe_*` resources. Dark mode button text stays orange on orange. The dark caption uses the named token `#CAC4D0`, the same grey this slot already used ([#782](https://github.com/scribe-org/Scribe-Android/issues/782)).
- Notification toasts now match the CTA buttons: black text on orange in light mode, and orange text on a translucent orange background with an orange border in dark mode, improving contrast ([#778](https://github.com/scribe-org/Scribe-Android/issues/778)).

### 🔒 Security

- The unused `WRITE_EXTERNAL_STORAGE` permission was removed so the app requests only network access ([#791](https://github.com/scribe-org/Scribe-Android/issues/791)).
- The unused `USE_FINGERPRINT` permission was removed as it's unneeded for the application ([#791](https://github.com/scribe-org/Scribe-Android/issues/791)).

### ♻️ Code Refactoring

- The unused `androidx.biometric` and `androidx.documentfile` dependencies were removed ([#791](https://github.com/scribe-org/Scribe-Android/issues/791)).

## Conjugate-Android v1.0.0

### MVP release of Scribe - Verb Conjugation on Android

### 🚀 Deployment

- Releasing to the Google Play Store.

### ✨ New Features

- A verb Conjugation tab was added to the application ([#563](https://github.com/scribe-org/Scribe-Android/issues/563)).
- Users can search for verbs across languages ([#566](https://github.com/scribe-org/Scribe-Android/issues/566)).
- A reactive conjugation selection UI was developed to easily copy desired conjugations ([#567](https://github.com/scribe-org/Scribe-Android/issues/567), [#570](https://github.com/scribe-org/Scribe-Android/issues/570)).
- Verb data populates generated conjugation tables from the database based on language data contracts ([#571](https://github.com/scribe-org/Scribe-Android/issues/571)).
- Users are able to filter verb conjugations by tense ([#572](https://github.com/scribe-org/Scribe-Android/issues/572)).
- Recently conjugated verbs are displayed to the user in the Conjugation tab ([#568](https://github.com/scribe-org/Scribe-Android/issues/568), [#569](https://github.com/scribe-org/Scribe-Android/issues/569)).
- The Settings tab for the Scribe keyboard application was migrated to allow base settings for the app interface ([#562](https://github.com/scribe-org/Scribe-Android/issues/562)).
- The About tab for the Scribe keyboard application was migrated to provide information on the application and community ([#561](https://github.com/scribe-org/Scribe-Android/issues/561)).
- The application and community's relationship to the Wikimedia movement is explained in app ([#52](https://github.com/scribe-org/Scribe-Android/issues/52)).
- The user is able to easily rate the application, with installer-aware routing to the appropriate store ([#165](https://github.com/scribe-org/Scribe-Android/issues/165), [#640](https://github.com/scribe-org/Scribe-Android/issues/640)).

### 🗃️ Data

- SQLite databases have been set up for all data needed for the conjugate UI ([#87](https://github.com/scribe-org/Scribe-Android/issues/87), [#571](https://github.com/scribe-org/Scribe-Android/issues/571)).
- Calls are made to the [Scribe-Server API](https://scribe-server.toolforge.org/) hosted on Toolforge to download language data and insert it into SQLite tables ([#547](https://github.com/scribe-org/Scribe-Android/issues/547), [#565](https://github.com/scribe-org/Scribe-Android/issues/565), [#626](github.com/scribe-org/Scribe-Android/issues/626)).
- The data download UI was created to download data for any keyboards that have been installed ([#437](https://github.com/scribe-org/Scribe-Android/issues/437), [#439](https://github.com/scribe-org/Scribe-Android/issues/439), [#513](https://github.com/scribe-org/Scribe-Android/issues/513), [#554](https://github.com/scribe-org/Scribe-Android/issues/554), [#564](https://github.com/scribe-org/Scribe-Android/issues/564)).
- Network indicators for data request have been added to the application and are shown via toasts ([#651](https://github.com/scribe-org/Scribe-Android/issues/651)).

### 🎨 Design

- Dark mode compatibility through a responsive color scheme ([#25](https://github.com/scribe-org/Scribe-Android/issues/25), [#51](https://github.com/scribe-org/Scribe-Android/issues/51), [#116](https://github.com/scribe-org/Scribe-Android/issues/116), [#121](https://github.com/scribe-org/Scribe-Android/issues/121), [#155](https://github.com/scribe-org/Scribe-Android/issues/155), [#161](https://github.com/scribe-org/Scribe-Android/issues/161), [#543](https://github.com/scribe-org/Scribe-Android/issues/543)).
- The application menu follows modern Android styling ([#114](https://github.com/scribe-org/Scribe-Android/issues/114), [#150](https://github.com/scribe-org/Scribe-Android/issues/150), [#217](https://github.com/scribe-org/Scribe-Android/issues/217), [#246](https://github.com/scribe-org/Scribe-Android/issues/246), [#247](https://github.com/scribe-org/Scribe-Android/issues/247), [248](https://github.com/scribe-org/Scribe-Android/issues/248), [#256](https://github.com/scribe-org/Scribe-Android/issues/256)).

### 🌐 Localization

- The application has been localized into many languages using [Weblate](https://weblate.org/en/) and the [Scribe-i18n](https://github.com/scribe-org/Scribe-i18n) project as a central Git submodule of localizations ([#44](https://github.com/scribe-org/Scribe-Android/issues/44), [#95](https://github.com/scribe-org/Scribe-Android/issues/95), [#214](https://github.com/scribe-org/Scribe-Android/issues/214), [#527](https://github.com/scribe-org/Scribe-Android/issues/527)).

### ✅ Tests

- [ktlint](https://github.com/ktlint/ktlint) and [detekt](https://github.com/detekt/detekt) linting was added to the project to validate code quality and standards ([#70](https://github.com/scribe-org/Scribe-Android/issues/70), [#354](https://github.com/scribe-org/Scribe-Android/issues/354)).
- Unit tests and code coverage were written for the project ([#181](https://github.com/scribe-org/Scribe-Android/issues/181), [#196](https://github.com/scribe-org/Scribe-Android/issues/196)).
- GitHub Actions based CI was set up with unit and instrumentation tests ([#195](https://github.com/scribe-org/Scribe-Android/issues/195), [#212](https://github.com/scribe-org/Scribe-Android/issues/212), [#422](https://github.com/scribe-org/Scribe-Android/issues/422), [#580](https://github.com/scribe-org/Scribe-Android/issues/580)).
- prek based pre-commit hooks were added to the repo to catch common mistakes on commit ([#215](https://github.com/scribe-org/Scribe-Android/issues/215)).

### 📝 Documentation

- Functions in the application have been documented ([#18](https://github.com/scribe-org/Scribe-Android/issues/18), [#354](https://github.com/scribe-org/Scribe-Android/issues/354)).

### ⚖️ Legal

- All code has been developed under the GNU General Public License (GPL-3.0) ([#301](https://github.com/scribe-org/Scribe-Android/issues/301)).
- The legal policies of the application are displayed to the user in the About tab ([#58](https://github.com/scribe-org/Scribe-Android/issues/58), [#561](https://github.com/scribe-org/Scribe-Android/issues/561)).
- A privacy policy was provided to make clear that policies around user data and their security ([#59](https://github.com/scribe-org/Scribe-Android/issues/59)).
- Third party licensed code used in the development of the project were detailed ([#60](https://github.com/scribe-org/Scribe-Android/issues/60)).

### ♻️ Code Refactoring

- Code quality improvements were continuously done to assure that the application is easy to maintain and meets Kotlin standards ([#426](https://github.com/scribe-org/Scribe-Android/issues/426)).
