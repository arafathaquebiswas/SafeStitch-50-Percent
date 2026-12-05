# Campus Navigator (50% milestone)

Campus Navigator has two parts:

- **The Android app** (`navigator/src`). It shows campus floor plans with their safety markers: fire exits,
  assembly points, shelters and registered safety equipment. It opens with a built-in sample floor, so it
  works before the service is set up.
- **The campus safety service** (`navigator/service`). It is a small web service (Python, Flask, SQLite)
  that an institution runs. It holds the approved floor plans, the safety equipment register and incident
  reports. The app opens it from **Campus safety & staff sign-in**.

Walking routes, emergency guidance, live location, inspections and the other features that are not part of
the milestone are listed in [../ROADMAP.md](../ROADMAP.md).

## Who uses it

| Role | Signs in? | What they do |
|---|---|---|
| Normal user | No. Open the app and use it. | View approved floor plans. Scan equipment QR labels. Report a problem with a photo, a pin on the floor and an urgency, then follow it with the private reference. |
| Institution Administrator | Yes, with a username and password (**Staff sign in**). | For their own institution only: submit floor plans for approval and place markers on them, register equipment and print its QR label, see incident reports and update their status. |
| Platform Admin | Yes, the same way. | Approve or reject floor plans. Add institutions, Institution Administrators and other Platform Admins. Reset a staff member's sign-in or revoke their access. See the incidents of every institution. |

Exactly one Platform Admin is the **Head Admin**. It is created on the server, by `campus.py init` (or
`campus.py demo`), and nowhere else. The database allows only one Head Admin, and the Head Admin cannot be
revoked, deleted or demoted.

## How requests move

**Floor plans are approved before anyone sees them.**

1. An Institution Administrator opens **Floor plans › Submit a floor plan**, enters the building and floor,
   and uploads a PDF (choosing the page) or a JPG/PNG picture, such as a photo of the evacuation plan on the
   wall.
2. On the plan page they place, rename and remove markers: landmarks, fire exits, assembly points and
   shelters, then choose **Save markers**.
3. A Platform Admin opens **Plan approvals** and chooses **Approve and publish** or **Reject** (a rejection
   needs a note).
4. Once approved, the floor appears under **Floor plans** and the app can download it. A newer approved
   version of the same floor replaces the old one, and registered equipment moves to the new version.

**Incident reports go straight to the Institution Administrator.** For example, a student photographs a
broken emergency light and pins it on the floor plan. Staff see it under **Incidents** and move it through
**Reported → Under review → Repair in progress → Resolved**, with a note at each step. The student checks
the progress under **Track a report** with the reference. Anyone with the reference can see the report, so
it should be shared only with people the reporter trusts.

**Equipment has a QR label.** Staff register equipment (**Register equipment**) with its code, name,
location, dates and a pin on a floor, then print its QR label. Scanning the label with **Scan equipment QR**
in the app opens the equipment record, where anyone can report a problem with it.

## Run the campus service

For the milestone demonstration, use the demo database: see
[Run the campus service](../README.md#run-the-campus-service) in the main README.

For a real installation:

```bash
cd navigator/service
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt

# Once: create the database, the first institution and the Head Admin.
.venv/bin/python campus.py init --db instance/campus.sqlite \
    --head-name "Head Admin's name" --institution "Institution name" --invite-file ~/head-invite.txt

# Start the service.
.venv/bin/python campus.py serve --db instance/campus.sqlite \
    --public-url https://campus.example.edu --bind 127.0.0.1 --port 8766
```

- `init` writes a one-time Head Admin invitation to a new private file (mode 600). It expires in 24 hours.
  If the Head Admin loses access, `campus.py recover-head --db … --invite-file …` issues a new invitation.
- `--public-url` is the address phones use. It is printed in every equipment QR label, so choose it before
  printing labels. Shared installations must use HTTPS. Plain `http` is accepted only for `localhost`,
  `127.0.0.1` and the emulator address `10.0.2.2`.
- The defaults (`http://10.0.2.2:8766`, port 8766) suit the Android emulator on the same Mac.
- `instance/`, `.venv/` and `../.campus-data/` are ignored by Git. Back up the database file: it holds the
  floor plans and photos.
- Times are stored in UTC and shown in Bangladesh time (Asia/Dhaka, UTC+6), for example
  "1 Dec 2026, 6:26 PM".

## Staff sign-in

Staff open **Campus safety & staff sign-in** in the app and choose **Staff sign in**. The header then shows
their name and role (Head Admin, Platform Admin or Institution Administrator) and a **Sign out** button.
Signing out ends the session on the server.

- **Add a staff member.** A Platform Admin opens **Staff**, enters the person's name and role (and the
  institution, for an Institution Administrator), and gets a one-time invitation code valid for 24 hours.
  The new staff member chooses **Activate with an invitation**, enters the code, and chooses a username and
  a password of at least 10 characters.
- **Forgotten password.** A Platform Admin chooses **Reset sign-in** on the **Staff** page. The old password
  and every session stop working, and a new invitation lets the person choose a new password. The Head
  Admin uses `campus.py recover-head` instead.
- **Change password** under **My account** (tap your name in the header). Other phones signed in to the
  account are signed out.
- **Revoke access** signs the person out everywhere and stops them signing in. It cannot be undone; invite
  them again if needed.
- After 5 wrong passwords an account is locked for 15 minutes. A session lasts 30 days. Passwords are stored
  only as salted scrypt hashes.

## Use the app

- **Get campus floors** opens the approved floor plans. **Open in navigator** downloads a floor for offline
  use. Choose the **Building** and **Floor** above the map.
- Pinch to zoom and drag to pan. Tap a marker to see what it is: **E** fire exit, **A** assembly point,
  **S** shelter, **Q** safety equipment. **Open equipment record** opens a piece of equipment on the service.
- **Scan equipment QR** opens the camera or a picture of a label and shows that equipment's record.
- **Report a problem** opens the incident form. **Campus safety & staff sign-in** opens the service, where
  staff sign in. Its **Service** button sets the service address.

## Where each feature lives

| Feature | Where |
|---|---|
| Staff accounts, roles, one Head Admin | Service: **Staff** page; `accounts.py`, `campus.py`, `schema.sql` |
| Floor plan submission and approval | Service: **Floor plans**, **Plan approvals**; `maps.py`, `static/campus.js` |
| Floor selection and viewing, offline floors | App: `MainActivity.kt`, `FloorStore.kt`, `FloorCanvas.kt`, `FloorPlan.kt` |
| Safety markers and equipment pins | App and service; equipment pins come with `/api/floors/<id>` |
| Equipment register and QR labels | Service: **Equipment**; `safety.py`, `documents.py`. App: `CampusDeskActivity.kt` reads labels |
| Incident reports with photo, pin, urgency and reference | Service: **Report a problem**, **Track a report**, **Incidents**; `safety.py` |
| Demo data for the milestone | `demo.py` (`campus.py demo`) |

## Build and test

```bash
sh ./gradlew :navigator:assembleDebug                          # debug APK
sh ./gradlew :navigator:testDebugUnitTest :navigator:lintDebug  # app unit tests and lint
cd navigator/service && .venv/bin/python -m unittest test_campus   # service tests
```

`FloorPlanTest` (4 tests) checks the floor JSON from the service, building and floor names, marker taps and
grouping floors by building. `test_campus.py` (17 tests) covers staff roles and the Head Admin, sign-in and
lockout, invitations, reset and revoke, floor plan submission and approval, incident reports with photos,
equipment registration and QR labels, the demo data, and that features outside the milestone are not
served.
