# SafeStitch: 50% milestone submission

This repository is the 50% milestone of the SafeStitch project. It contains two Android apps that share
one Gradle build:

| App | Folder | What it is |
|---|---|---|
| **SafeStitch** | [`app/`](app) | An offline app for safety inspections and hazard reporting in garment factories. All data stays in a database on the phone. |
| **Campus Navigator** | [`navigator/`](navigator) | An app for campus floor plans and safety equipment. A small web service ([`navigator/service/`](navigator/service)) stores the approved floor plans, the equipment register and incident reports. |

- Work left for the final submission: [ROADMAP.md](ROADMAP.md)
- Script for the YouTube demonstration: [docs/YOUTUBE-DEMO-SCRIPT.md](docs/YOUTUBE-DEMO-SCRIPT.md)
- How AI tools were used: [AI-USE.md](AI-USE.md)
- Campus Navigator details and the web service: [navigator/README.md](navigator/README.md)

---

## How this snapshot was made

The project is developed in a separate repository,
[SafeStitch-project](https://github.com/arafathaquebiswas/SafeStitch-project), which keeps the full commit
history. No commit in that history matches the 50% scope of both apps:

- The commits from 9 to 30 November 2026 contain SafeStitch only.
- Campus Navigator first appears on 1 December 2026 (commit `10156aa`). It already had features beyond the
  milestone: walking routes, indoor positioning and AI features that were removed later.

This repository is therefore a **prepared snapshot, not a historical commit**. On 5 December 2026 the full
project at commit `ae408a7` was copied without its Git history. Features outside the milestone were then
removed, and the milestone tests, documents and demo data were added. The removed features remain in the
full project and are listed in [ROADMAP.md](ROADMAP.md). The original repository and its history were not
changed.

The milestone apps have their own application IDs, so they install next to the full apps without replacing
them:

| | SafeStitch | Campus Navigator |
|---|---|---|
| Name on the phone | SafeStitch 50% | Campus Nav 50% |
| Application ID | `com.safestitch.inspection.milestone` (debug build: `.debug` added) | `com.safestitch.navigator.milestone` |
| Version | 1.0.0 | 0.2-milestone |
| Android | 9 (API 28) or newer | 9 (API 28) or newer |

---

## What the milestone includes

### SafeStitch (garment-factory safety)

| Feature | In this milestone |
|---|---|
| Sign-in and roles | Username and password sign-in, sign-out and password change. The first person to open the app creates the Admin account. An Admin adds users and chooses each user's role. Passwords are stored only as salted hashes. |
| Roles | Admin, Inspector, Security officer and Garment employee. Each screen checks the role (see the table below). |
| Basic dashboard | The Home screen shows the signed-in user's role, a **Report a hazard** button, **Scan** and **Find** for equipment, the user's hazard reports and inspection pass rates. |
| Equipment registration | **Admin tools › Equipment** adds and edits equipment with its type, location and QR or barcode code. **Admin tools › Locations** sets up factory › building › floor › area. An Inspector who scans an unknown code can register it as new equipment. |
| QR and barcode scanning | Scan with the camera, read a code from a picture, or type the code. Supported formats: QR, Data Matrix, Aztec, PDF417, Code 128, Code 39, Code 93, EAN-13, EAN-8, UPC-A, UPC-E, ITF and Codabar. |
| Basic safety inspection | Each equipment type has its own checklist. Each item is Pass, Fail or N/A. A failed item needs a note. Photos can be added per item. A failed critical item, or a score below 80%, fails the inspection. Drafts are saved as you go. Results are listed on the **History** tab. |
| Hazard reporting with photo | Every role can report a hazard with a camera photo, a description, the exact spot and the equipment or area. A report can be anonymous. |
| Local database | Room (SQLite) on the phone. The app has no internet permission and works in airplane mode. |

### Campus Navigator (campus floor plans and safety)

| Feature | In this milestone |
|---|---|
| Roles | Normal user (no account), Institution Administrator and Platform Admin. One Platform Admin is the Head Admin. |
| Basic staff authentication | Staff sign in with a username and password and sign out. Platform Admins invite staff with one-time codes and can reset or revoke their access. Five wrong passwords lock an account for 15 minutes. |
| Institution and floor selection | The app downloads approved floors from the service and lets the user choose the building and floor. |
| Floor plan viewing | Zoom and pan the floor drawing. Tap a marker (fire exit, assembly point, shelter or safety equipment) to see what it is. A built-in sample floor works without the service. |
| Equipment QR scanning | Staff register equipment and print its QR label. Scanning the label in the app opens the equipment record. |
| Basic incident reporting | Anyone can report a problem with a photo, a pin on the floor and an urgency. They follow it later with a private reference. Staff see the incidents of their institution and update the status: Reported, Under review, Repair in progress, Resolved. |
| Backend and database | A Python Flask service with an SQLite database. It stores institutions, staff, floor plans, equipment and incidents. Institution Administrators submit floor plans; a Platform Admin approves or rejects them. |

---

## Roles and permissions

### SafeStitch

| Role | Can do | Cannot do |
|---|---|---|
| **Admin** | Manage users, locations and equipment (**Admin tools**). Inspect all equipment. Report hazards and see every hazard report. | |
| **Inspector** | Inspect all equipment. Register a scanned code as new equipment. Report hazards and see every hazard report. | Open **Admin tools**. |
| **Security officer** | Inspect fire-safety equipment only: extinguishers, fire alarms, detectors, call points, sounders, emergency exits, emergency lights and fire water. Report hazards and see their own reports. | Inspect other equipment types. Register equipment. Open **Admin tools**. |
| **Garment employee** | Report hazards with a photo and follow their own reports. | Inspect anything. Their app has no **Inspect** tab. |

### Campus Navigator

| Role | Signs in? | Can do |
|---|---|---|
| **Normal user** | No | View approved floor plans, scan equipment QR labels, report a problem and track it with the reference. |
| **Institution Administrator** | Yes | For their own institution only: submit floor plans, place markers, register equipment and print QR labels, see and update incidents. |
| **Platform Admin** | Yes | Approve or reject floor plans. Add institutions and staff. Reset or revoke staff access. See incidents of all institutions. The Head Admin cannot be revoked. |

---

## Demo accounts

| App | Role | Username |
|---|---|---|
| SafeStitch | Admin | `demo.admin` |
| SafeStitch | Inspector | `demo.inspector` |
| SafeStitch | Security officer | `demo.security` |
| SafeStitch | Garment employee | `demo.employee` |
| Campus Navigator | Platform Admin (Head Admin) | `demo.platform` |
| Campus Navigator | Institution Administrator (Demo University) | `demo.institution` |
| Campus Navigator | Normal user | No account needed |

**Passwords are not stored in this repository,** because it is public. They are random and are created on
the build computer:

```bash
./scripts/make-demo-accounts.sh
```

The script writes `demo-accounts.local.properties` in the project folder. Git ignores this file, and only
the Mac account that created it can read it. The passwords for the submitted APKs are given to the
examiner separately with the submission.

- **SafeStitch.** Only a debug build includes the demo accounts. On the sign-in screen tap
  **Add demo accounts**, then sign in. A release build has neither the accounts nor their passwords.
- **Campus Navigator.** `campus.py demo` reads the same file and stores only password hashes in the
  service database (see [Run the campus service](#run-the-campus-service)).

---

## Install the APKs on a phone

The two test APKs are built into `deliverables/` (Git ignores that folder):

- `deliverables/SafeStitch-50-debug.apk`
- `deliverables/CampusNav-50-debug.apk`

1. Copy the APK to the phone, open it and allow installing from this source. Or, with the phone connected
   by USB and USB debugging on: `adb install -r deliverables/SafeStitch-50-debug.apk`.
2. **SafeStitch** works on its own. Tap **Add demo accounts**, then sign in as any demo user. To try
   scanning, register equipment with the codes on
   [docs/demo-labels/demo-labels-sheet.png](docs/demo-labels/demo-labels-sheet.png) and scan the labels.
3. **Campus Navigator** opens with a built-in sample floor. The other features need the campus service
   running on the Mac (next section).

---

## Run the campus service

Tested with Python 3.14.

```bash
cd navigator/service
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt

# Once: a demo database with Demo University, one approved floor, one fire extinguisher (FE-101)
# and the two staff accounts. Passwords come from demo-accounts.local.properties.
.venv/bin/python campus.py demo --db ../.campus-data/demo.sqlite \
    --accounts-file ../../demo-accounts.local.properties
```

**On the Android emulator,** start the service with the default address. The app already points to
`http://10.0.2.2:8766`.

```bash
.venv/bin/python campus.py serve --db ../.campus-data/demo.sqlite
```

**On a real phone connected by USB,** forward the port and use `127.0.0.1` as the service address:

```bash
adb reverse tcp:8766 tcp:8766
.venv/bin/python campus.py serve --db ../.campus-data/demo.sqlite --public-url http://127.0.0.1:8766
```

In the app open **Campus safety & staff sign-in**, tap **Service** and enter `http://127.0.0.1:8766`.
The address is printed into every QR label, so print labels while the service runs with the address the
phone uses.

Debug builds accept plain `http` only for `10.0.2.2`, `127.0.0.1` and `localhost`. Any other address must
use HTTPS.

---

## Build and test from source

Requirements: Android Studio with the Android SDK, and Python 3 for the service. Run Gradle with
`sh ./gradlew`.

```bash
./scripts/make-demo-accounts.sh                           # once, before the first debug build

sh ./gradlew :app:testDebugUnitTest :app:lintDebug         # SafeStitch unit tests and lint
sh ./gradlew :app:assembleDebug :app:assembleRelease       # SafeStitch APKs (the release APK is unsigned)
sh ./gradlew :app:connectedDebugAndroidTest                # SafeStitch device tests (emulator or phone)

sh ./gradlew :navigator:testDebugUnitTest :navigator:lintDebug :navigator:assembleDebug

cd navigator/service && .venv/bin/python -m unittest test_campus   # campus service tests

# A release APK must not contain demo accounts:
./scripts/check-no-demo-credentials.sh app/build/outputs/apk/release/app-release-unsigned.apk
```

APK outputs: `app/build/outputs/apk/debug/app-debug.apk` and
`navigator/build/outputs/apk/debug/navigator-debug.apk`.

---

## Repository layout

```
app/                    SafeStitch Android app (Kotlin, Jetpack Compose, Room)
  src/debug/            Demo accounts (debug builds only)
  src/release/          Empty stand-in, so release builds carry no demo accounts
navigator/              Campus Navigator Android app (Kotlin, Jetpack Compose, WebView)
  service/              Campus service (Python, Flask, SQLite) and its tests
scripts/                make-demo-accounts.sh, check-no-demo-credentials.sh
docs/                   YouTube demonstration script; demo-labels/ has QR and barcode test labels
ROADMAP.md              Work left for the final submission, and known issues
AI-USE.md               How AI tools were used
```

Secrets are never committed. `.gitignore` excludes signing keys, `demo-accounts.local.properties`,
`local.properties`, built APKs (`deliverables/`), the service database (`navigator/.campus-data/`) and the
Python environment (`.venv/`).
