# Android preview release

This repository publishes a signed, nondebuggable APK as a GitHub prerelease. It is an offline-first product preview, not a production SaaS deployment or Play Store release. Cloud AI, retailer feeds, and billing remain disabled.

## Build and signing

The release key is kept in `../.release/tapovya-release.jks` relative to `android/`. Its `signing.properties` is in the same directory. Both files are ignored by Git. **Back up both files securely.** Losing the key prevents Android from accepting an in-place update under the same package name. Never publish the key or passwords.

On the signing workstation:

```bash
cd android
./gradlew testDebugUnitTest assembleRelease lintRelease
```

The output is `android/app/build/outputs/apk/release/app-release.apk`. Verify the APK certificate and file SHA-256 before attaching it to a release. The local signing setup is intentionally optional so contributors can build and test debug variants without access to the private key.

## Install and limits

The release APK has a different signing certificate from local debug builds. Android will not update a debug install in place; uninstalling a debug app clears its local data. Preview users should start with the signed release and keep the same key for subsequent releases.

The release is tagged as a prerelease because competing cross-device edits, photo recovery, registration abuse controls, production infrastructure, and physical camera accuracy are not complete. See [the deep audit](17-deep-audit-2026-11-08.md).
