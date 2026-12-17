# SAFEX GUARD Android App (Startech Systems)

One-tap SMS remote control for the SAFEX GUARD GSM alarm panel. Kotlin + Jetpack Compose + Material 3, no internet permission, no analytics, no ads.

## Build
1. Open this folder in Android Studio (Ladybug or newer, JDK 17). Let Gradle sync (it downloads the wrapper/dependencies).
2. Run on a phone with a SIM (SMS does not work on emulators without telephony).
3. Release: Build > Generate Signed Bundle / APK. Create a keystore and keep it safe.

## Flow
Splash (2 s) -> Setup (first launch only: panel SIM number) -> Control screen. Settings: change number, choose SIM (dual-SIM), reset setup (clears number + log, returns to Setup).
The SMS must be sent from a phone whose number is registered in panel Slots 1-5.

## Commands (Commands.kt - single list)
| Button | SMS |
|---|---|
| Disarm | DARMABCD |
| Test | TEST |
| Status / Signal | STATUS / SIGNAL |
| Siren time | STL_XX (00-99, zero padded; 00 = silent) |
| Zone 2 delay | ZT2_XX (00-99; 00 = instant) |
| Call on Disarm on/off | CLDARM / NCLDARM |

**Adding a command = one line in `COMMANDS`** plus a label in `strings.xml`.
NOT included (not in the supplied manual pages, must be confirmed with Startech): ARM command, number registration/removal commands, any others.

## Permissions
SEND_SMS (runtime, with explanation dialog), RECEIVE_SMS (panel replies only, sender must match saved number by last 10 digits), READ_PHONE_STATE (only for SIM chooser).
If permission is denied the app offers to open the default SMS app with the command pre-filled.
**Play Store:** SMS permissions need a Permissions Declaration and may be rejected. For a Play build, delete SmsReceiver + RECEIVE_SMS and rely on the SMS-app fallback; otherwise distribute as a direct APK.

## Branding
Replace the placeholder logo `res/drawable/ic_logo.xml` (used for splash and launcher icon) with the client's logo; colours are in `MainActivity.kt` (SafexTheme) and `themes.xml`.

## Safety
The app only confirms that an SMS was sent (and delivery report if given). The panel's SMS reply is the real confirmation.
