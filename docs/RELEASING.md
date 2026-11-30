# Maintaining and releasing Dhyan

## First GitHub upload

The workspace root is the repository. The original `dhyan/` handover bundle,
APKs, SDK paths, build output, and signing keys are ignored.

1. Review the MIT license and ensure you can publish the source and assets.
2. Create an empty GitHub repository. Do not initialize it with a second README.
3. Review `git status --short` and `git diff --cached` before committing.
4. Commit and connect your own repository URL:

```sh
git add .
git update-index --chmod=+x gradlew
git commit -m "Prepare Dhyan for open-source development"
git remote add origin https://github.com/YOUR-USERNAME/dhyan.git
git push -u origin main
```

Enable Actions and private vulnerability reporting. Protect `main` with pull
requests and the `Build, test and lint` status check after its first successful run.

## Signing setup (once)

Create and securely back up your release keystore outside the repository:

```sh
keytool -genkeypair -v -keystore /secure/path/dhyan-release.jks -alias dhyan -keyalg RSA -keysize 4096 -validity 10000
```

Use interactive prompts for passwords. Keep encrypted backups of the keystore,
alias, and passwords: future updates need the same signing identity. Never
commit them. Debug-signed installations cannot update in place to a differently
signed release. Uninstalling to switch keys deletes local data; explain this
in the first release notes. Existing same-key installs must retain their data.

Create a GitHub environment named `release`, restrict it to version tags, and
configure required reviewers if your repository plan supports them. Add these
environment secrets:

| Secret | Value |
| --- | --- |
| `DHYAN_KEYSTORE_BASE64` | Base64 encoding of the keystore file |
| `DHYAN_KEYSTORE_PASSWORD` | Keystore password |
| `DHYAN_KEY_ALIAS` | Key alias, e.g. `dhyan` |
| `DHYAN_KEY_PASSWORD` | Key password |

For local signed builds, set `DHYAN_KEYSTORE_PATH` to the absolute keystore
path and set the other three `DHYAN_*` signing variables in your environment.
Then run `./gradlew :app:assembleRelease`. With no signing variables, Gradle
builds an unsigned release for validation; partial configuration fails early.
CI pull requests do not receive signing secrets.

## Each release

1. Merge tested features into `main` through pull requests.
2. Update `version.properties`: use `MAJOR.MINOR.PATCH` for `versionName` and
   increase `versionCode` above every previously distributed build. The supplied
   snapshot used code 2; use at least 3 for the first new public build.
3. Move Unreleased changelog entries into a dated version section.
4. Run unit tests, debug/release lint, and both builds. Smoke-test the signed
   release on a device, including upgrades and the checklist in `INSTALL.md`.
5. Commit the release preparation and wait for green CI on that commit.
6. Tag that commit with the matching version, for example:

```sh
git tag -a v1.1.1 -m "Dhyan 1.1.1"
git push origin v1.1.1
```

The tag workflow verifies the version, runs checks, signs and verifies the APK,
and creates a **draft** GitHub Release containing the APK and `SHA256SUMS.txt`.
Review the notes, download and test the attached APK, then publish the draft.
Source archives are provided by GitHub. Debug APKs are CI artifacts only.

If a workflow fails before creating a draft, fix the cause and rerun the failed
job. If a draft already exists, review it before rerunning; `gh release create`
intentionally fails rather than replacing an existing release. Never move a
published tag to another commit. Ship a new patch version for corrections.

Play Store submission, signing-key management, and GitHub repository settings
are separate maintainer steps; this workflow does not configure them.
