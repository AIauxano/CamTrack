# CamTrack — Google Play Automated Release Guide

This repository includes a GitHub Actions pipeline (`.github/workflows/play-store-release.yml`) that builds a signed Android App Bundle (`.aab`) and uploads it directly to Google Play Console whenever you push a version tag (`v1.0.0`, `v1.0.1`, etc.) or trigger it manually from the **Actions** tab.

---

## One-Time Setup Checklist

### 1. Push This Project to GitHub
1. Use AI Studio's **Settings → Push to GitHub** (or export ZIP and push to a GitHub repository).
2. Enable **GitHub Pages** on the repository (`Settings → Pages → Source: Deploy from a branch → main / /docs`) to host your Privacy Policy automatically at:
   `https://<your-github-username>.github.io/<your-repo-name>/privacy-policy.html`

### 2. Generate Your Upload Keystore (Run Locally Once)
Run this command on your computer (keep the `.jks` file and passwords safely backed up — never commit the `.jks` file to Git):

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias upload
```

> **Important:** Keep `-alias upload` because `app/build.gradle.kts` is pre-configured to use `keyAlias = "upload"`.

Convert the keystore to base64 for GitHub Secrets:

```bash
# macOS / Linux
base64 -w 0 my-upload-key.jks > keystore_base64.txt

# macOS (if -w is not supported)
base64 -i my-upload-key.jks | tr -d '\n' > keystore_base64.txt
```

### 3. Create the App in Google Play Console & Do the Very First Upload
Google Play requires the **first** `.aab` for a brand-new app to be uploaded manually through the Play Console web UI before the Play Developer API can upload future releases automatically:
1. Open [Google Play Console](https://play.google.com/console) → **Create app** → Name: `CamTrack`.
2. In AI Studio, generate an `.aab` (or run the GitHub Actions workflow once without `PLAY_SERVICE_ACCOUNT_JSON` and download `camtrack-release-aab` from the workflow Artifacts).
3. Upload that first `.aab` under **Test and release → Testing → Internal testing → Create new release**.
4. Copy the store text and Data Safety answers from `play-store/STORE_LISTING.md` and upload the feature graphic from `play-store/assets/feature_graphic_1024x500.png`.

### 4. Add Play App Signing SHA-1 & SHA-256 to Firebase (Required for Google Sign-In)
1. In Google Play Console, go to **Test and release → Setup → App signing**.
2. Copy the **SHA-1** and **SHA-256** fingerprints under **App signing key certificate** (and also under **Upload key certificate** for testing local release builds).
3. Open [Firebase Console](https://console.firebase.google.com/) → your project → **Project Settings → Your apps → Android (`com.aistudio.camtrack.krmxvp`) → Add fingerprint**, and paste both fingerprints.

### 5. Create a Google Play API Service Account for GitHub Actions
1. In Google Cloud Console (linked to your Play Console), enable the **Google Play Android Developer API**.
2. Create a **Service Account** (e.g., `github-play-deployer`) and download its JSON key file.
3. In Google Play Console → **Users and permissions → Invite new users**, add the service account's email address and grant **App permissions** for **CamTrack**:
   - View app information and download bulk reports
   - Create, edit, and delete draft apps
   - Release to testing tracks
   - Release apps to production, exclude devices, and use Play App Signing (if promoting to production)

### 6. Add GitHub Repository Secrets
In your GitHub repository, go to **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret Name | Value |
| :--- | :--- |
| `ANDROID_KEYSTORE_BASE64` | Full contents of `keystore_base64.txt` |
| `STORE_PASSWORD` | Your keystore store password |
| `KEY_PASSWORD` | Your `upload` key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Full JSON contents of your Google Play Service Account key |
| `GOOGLE_SERVICES_JSON_BASE64` | *(Optional)* Base64 of `app/google-services.json` if not committed to Git |

---

## Publishing Future Updates Automatically

1. Bump `versionCode` (e.g., `2`) and `versionName` (e.g., `"1.1"`) in `app/build.gradle.kts`.
2. Commit and push a release tag:
   ```bash
   git tag v1.1.0
   git push origin v1.1.0
   ```
   Or open **GitHub → Actions → Build and Upload to Google Play → Run workflow** to choose the track (`internal`, `alpha`, `beta`, or `production`) and status (`draft` or `completed`).
