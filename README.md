# KISS Tab experimental build · 14 December 2026

An independent GPL-3.0 modification of the supplied KISS launcher 3.30.1 (231), upstream Neamar/KISS 890b9da18d01ff63d6d1fa562916d5f24f217e1c. The original source archive and license are included. Modification sources are Overview.java and the build and transformation scripts in this directory. Uses a local signing key and fr.neamar.kiss.tab, with separate settings and history. No Samsung software is removed.

## Reproduce the changes

Use a clean directory containing kit/ and place the F-Droid input fr.neamar.kiss_231.apk beside it as original.apk (SHA-256 930fe27152be8a102f4695c7ec93d1892808a3fff5f5d35910daee0ff3705de8). The input can also be obtained from the F-Droid archive. Use Apktool 2.12.1 as apktool.jar, Android 36 platform android.jar, SDK build tools 36 (set BT to their absolute directory), JDK 21 and Python 3. Set TAB_PASS to a private keystore password of at least 12 characters. Run bash kit/build.sh. Keep the generated tab.jks private to sign subsequent updates. The binary patch targets this exact APK, not arbitrary Gradle builds. To build original KISS from source see the included upstream archive.

hooks.py adds two menu entries via the Java class and connects the existing lock accessibility service to the system Recents action. manifest.py assigns the new identity and a resizable activity and declares optional usage access. assemble.py preserves the original resources and secondary dex, substitutes the patched primary dex and manifest, removes stale profiles and signatures, then includes the Java code as classes3.dex.

## Tablet check

Keep One UI Home enabled. Open KISS Tab Recents before changing your default home. Test All apps, More, Add to Focus and reopening the list. Recent uses this launcher's visible app history, or last-day foreground usage when you grant usage access. Only the current profile is listed. Focus is a saved list, with no automatic process changes. The RAM reading is Android's estimate at menu resume.

Choose More then Open beside this menu. If the menu remains in the other pane, choose a second app there. Android chooses placement and may ignore the request. Try Samsung Edge panel as a fallback. Swipe cards in Samsung Recents to dismiss tasks. Close tasks can open that screen if the existing optional accessibility service is active, otherwise it shows directions. The service requests no screen content. You can leave accessibility disabled. For an actual force stop, save work first and use More then App info and confirm in Settings. Force stopping can interrupt notifications and unsaved work.

This APK passed local signing, alignment and structural checks only. No device testing. To switch back select One UI Home in Android Settings, Apps, Choose default apps, Home app.
