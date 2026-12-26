# One-time setup, then direct APK updates

This edition publishes a signed, non-debuggable Android APK to GitHub Releases on each successful build of main. The application ID stays org.lingua.reader. Build numbers increase with the workflow run number. The latest release page is stable; the APK is a direct download, not an artifact ZIP. The repo is private by default, so sign in to GitHub in your browser to download. In-app update checking is not included yet.

## One-time setup on Android (Termux)

Create your GitHub account first. Save Lingua_Android_easy_update.zip to Downloads. Use a current Termux installation. Run these commands in Termux (use a new empty directory):

```sh
pkg update
pkg install git gh unzip openjdk-21
termux-setup-storage
mkdir -p ~/lingua-release
unzip ~/storage/downloads/Lingua_Android_easy_update.zip -d ~/lingua-release
cd ~/lingua-release
bash setup-termux.sh
```

The script opens GitHub authentication, requests workflow permission, creates a private repository named lingua-android, creates a signing key on your phone, uploads the key and password as encrypted GitHub Actions repository secrets, and pushes the source. No Android SDK is needed on your phone. Keep a secure backup of both files in ~/.lingua-signing (keystore and password); never commit, paste or send the files or password in chat. If the script stops partway through, do not delete the key or run it again blindly: check the error and resume safely. Do not install earlier debug APKs before the signed release; they may use a different signing certificate.

## Install and update

In your phone browser, sign in to GitHub and open your repository's Releases page. Bookmark https://github.com/YOUR-USERNAME/lingua-android/releases/latest (replace YOUR-USERNAME). Open the Lingua.apk asset and accept Android's installation prompt. Allow installation from your browser/file manager only if needed. Open Lingua from the home screen. For every future release, download Lingua.apk from that same page and accept Update; do not uninstall. Existing local data should survive normal compatible updates. No app data migration or backup feature has been tested yet.

## Future development

Every push to main triggers the build and release workflow. If a build fails, no new release is published; inspect Actions logs. Keep the same repository, workflow file, signing secrets, and application ID. Do not reset the workflow version counter. Do not store API keys in source. Translation API keys are configured in the installed app. A private repository requires a signed-in browser; a future in-app checker will need an appropriate authenticated distribution approach or a deliberately public release feed. The Android OS normally requires confirmation to install sideloaded updates.

## Limitations

The reader code is unchanged. The workflow and setup script have been statically checked, but neither has been run against GitHub nor has the APK been compiled or tested in this environment. The GitHub account owner must authorize any connection or source uploads. GitHub Actions usage is plan-dependent.

## Current public distribution

The Lingua GitHub repository and signed releases are public. This supersedes the private browser and token instructions above. Never include local credentials in the repository. Settings → Advanced → Automatic update checks defaults on. Launching or resuming checks the latest GitHub release if the last successful check was at least 12 hours ago. Checks repeat while in use. No background wakeups. A newer run adds a dot to Settings and an update note to Advanced. Manual checks work independently. Android still asks before installation. The file must match the advertised size within a 128 MiB ceiling and pass the existing package, signature and version checks. Existing optional tokens may be removed under Advanced.

Automatic checks schedule a persisted network job at approximately 12-hour intervals, subject to Android battery and network limits. Turning the setting off cancels the job. Enable update notifications in Settings or Advanced. A version is notified at most once when permission is available. The Settings indicator also works without notifications. The notification opens the existing release check and verified installer flow. Installation always requires user action.

### Updates on Android

Automatic checks run on Android’s job scheduler, approximately every 12 hours when connected. Settings → Advanced controls checks and automatic downloads separately. With both enabled, a newer release queues an unmetered download when storage permits. Lingua checks the release version, package identity, signing certificates and supplied SHA-256 digest before replacing the cached APK. The system may defer background work. Users can check manually, use the browser fallback and choose when to install. Android installation always requires user action.

The optional Pāli pack is separate from the APK and normal builds. To prepare a new snapshot, run `python3 app/tools/pali_dictionary.py /path/to/work` with 3 GB free and compress the generated dpd.bin with `gzip -n -6 -c`. See UNIVERSAL-DICTIONARIES.md for credit and terms. Publish a versioned dictionary asset separately with the attribution and change notice and mark it non-latest. Pin the URL, digest, byte length and entry count in PaliDictionary before shipping. Never replace an existing pack in place.

Before publishing each update, refresh app/src/main/assets/whats-new.txt with one to four short heading/body line pairs (60/200 characters maximum). GitHub and Android use the same file. Lingua reads release notes from a verified downloaded package before installation and shows the installed version’s highlights once after upgrade. Settings → Advanced → What’s new reopens the notice. Fresh installs skip the automatic upgrade sheet.
