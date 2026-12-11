# Dominant Booster 1.7 — APK download (split parts)

The installable APK is stored here as **3 split parts** so it fits comfortably
under GitHub's web-upload limit (25 MB per file). The parts are raw bytes — each
file on its own is **not** a valid APK until you join them.

| File | Size |
|---|---|
| `DominantBoosterApp-1.7.apk.part01` | 5.00 MB |
| `DominantBoosterApp-1.7.apk.part02` | 5.00 MB |
| `DominantBoosterApp-1.7.apk.part03` | 3.07 MB |
| **Joined result** | **13.07 MB** |

- Package: `com.gameboost`
- Version: 1.7 (versionCode 8)
- Build type: debug (signed with the Android debug key)

## 1. Download all three parts

Download every `DominantBoosterApp-1.7.apk.part*` file into the **same folder**.
On GitHub use **Download raw file** for each part (do not open them in the
browser viewer).

## 2. Join the parts

### Windows (PowerShell — recommended)

```powershell
powershell -ExecutionPolicy Bypass -File .\join-apk.ps1
```

### Windows (Command Prompt)

```bat
join-apk.cmd
```

Or manually: `copy /b DominantBoosterApp-1.7.apk.part* DominantBoosterApp-1.7.apk`

### macOS / Linux

```sh
cat DominantBoosterApp-1.7.apk.part* > DominantBoosterApp-1.7.apk
```

### Android (Termux)

```sh
cat DominantBoosterApp-1.7.apk.part* > DominantBoosterApp-1.7.apk
```

## 3. Verify the result

The joined APK must have this SHA-256:

```
89d9475116de26b3f0958e908f6833b7cb859ad894c79d952a8bc8a1c4c734cb
```

Check it with:

- Windows: `certutil -hashfile DominantBoosterApp-1.7.apk SHA256`
- macOS: `shasum -a 256 DominantBoosterApp-1.7.apk`
- Linux: `sha256sum DominantBoosterApp-1.7.apk`

Per-part hashes are in [`SHA256SUMS.txt`](SHA256SUMS.txt).

## 4. Install

1. Copy `DominantBoosterApp-1.7.apk` to the phone.
2. Tap it and allow **Install unknown apps** for the file manager/browser you use.
3. If a previous build is installed with a different signing key, uninstall it
   first.

> This is a debug build. It is signed with the standard Android debug key, not a
> release key, so it is fine for sideloading and testing but not for Play Store.
