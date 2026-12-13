#!/usr/bin/env bash
# Run once, inside the extracted project directory in Termux home.
set -euo pipefail
cd "$(dirname "$0")"
test -f app/build.gradle && test -f .github/workflows/build-android.yml
for command in git gh keytool base64 od tr; do
  command -v "$command" >/dev/null || { echo "Missing $command. Install the packages in CLOUD-BUILD.md."; exit 1; }
done
if [ -d .git ]; then echo 'This directory already has Git history. Do not repeat initial setup.'; exit 1; fi
if ! gh auth status --hostname github.com; then gh auth login --hostname github.com --git-protocol https --web; fi
gh auth refresh --hostname github.com --scopes workflow
gh auth setup-git --hostname github.com
owner=$(gh api user --jq .login)
repo="$owner/lingua-android"
if gh repo view "$repo" >/dev/null 2>&1; then echo "Repository $repo already exists; stop to avoid overwriting it."; exit 1; fi
keydir="$HOME/.lingua-signing"
if [ -e "$keydir" ]; then echo "Signing directory already exists at $keydir. Stop and retain the original key."; exit 1; fi
umask 077
mkdir "$keydir"
od -An -N24 -tx1 /dev/urandom | tr -d ' \n' > "$keydir/password"
export LINGUA_KEYSTORE_PASSWORD=$(cat "$keydir/password")
keytool -genkeypair -keystore "$keydir/lingua.p12" -storetype PKCS12 -storepass:env LINGUA_KEYSTORE_PASSWORD -alias lingua -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Lingua Android'
gh repo create "$repo" --private
base64 -w0 "$keydir/lingua.p12" | gh secret set LINGUA_KEYSTORE_BASE64 --repo "$repo"
gh secret set LINGUA_KEYSTORE_PASSWORD --repo "$repo" < "$keydir/password"
unset LINGUA_KEYSTORE_PASSWORD
umask 022
git init -b main
git add .
git -c user.name="$owner" -c user.email="$owner@users.noreply.github.com" commit -m 'Initial Lingua signed release project'
git remote add origin "https://github.com/$repo.git"
git push -u origin main
printf '\nLatest APK page: https://github.com/%s/releases/latest\n' "$repo"
printf 'Keep a secure backup of BOTH files in %s. Never upload them to the repository or share them in chat.\n' "$keydir"
