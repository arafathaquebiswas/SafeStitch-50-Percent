# YouTube demonstration script: 50% milestone

Target length: about 10 minutes. Record the phone screen (Android screen recording, or `scrcpy` on the Mac)
and the Mac screen for the campus service parts. Each scene lists what to show and what to say.

## Before recording

1. **Passwords stay off camera.** Open `demo-accounts.local.properties` only where it is not being recorded.
   Pause the recording or hide the keyboard while typing a password.
2. **Install the apps.** Install `deliverables/SafeStitch-50-debug.apk` and
   `deliverables/CampusNav-50-debug.apk`. To start SafeStitch from the beginning, use **Settings › Apps ›
   SafeStitch 50% › Storage › Clear storage**.
3. **Start the campus service** with the demo database (see "Run the campus service" in
   [README.md](../README.md)). On a real phone, run `adb reverse tcp:8766 tcp:8766`, start the service with
   `--public-url http://127.0.0.1:8766`, and set the app's **Service** address to `http://127.0.0.1:8766`.
4. **Have the labels ready.**
   - SafeStitch: print [demo-labels/demo-labels-sheet.png](demo-labels/demo-labels-sheet.png), or show it on
     the Mac screen. It has two QR labels (FE-0012, EP-0003) and one Code 128 barcode (EL-0007).
   - Campus Navigator: in a browser on the Mac, open `http://127.0.0.1:8766/equipment`, open **FE-101**,
     and choose **Print QR label**. Print it or keep it open on the screen. Make the label after starting the
     service with the phone's address, because the address is part of the label.
5. Have something safe to photograph as a "hazard", for example a cable lying across a walkway.

---

## Scene 1: Introduction (0:00 to 0:40)

**Show:** the GitHub repository page, then the phone home screen with both apps.

**Say:** "This is the 50% milestone of my project. It has two Android apps. SafeStitch is an offline safety
inspection app for garment factories. Campus Navigator shows campus floor plans with fire exits and safety
equipment, and lets anyone report a safety problem. I will show the login and roles, the main features, and
the tests. The remaining work is listed in the roadmap."

---

## Part A: SafeStitch

### Scene 2: Sign in and demo accounts (0:40 to 1:30)

**Show:** open **SafeStitch 50%**. On the first screen, tap **Add demo accounts**. Sign in as `demo.admin`.

**Say:** "SafeStitch has four roles: Admin, Inspector, Security officer and Garment employee. This test build
can add one demo account for each role. Passwords are stored only as salted hashes in the local database on
the phone. The demo passwords are not in the public repository. I'll sign in as the Admin."

### Scene 3: Dashboard (1:30 to 2:00)

**Show:** the Home screen: **Your role: Admin**, **Report a hazard**, **Scan** and **Find**, the pass rates,
and the **Works offline** card. Open the account menu: **Admin tools**, **Settings**, **Sign out**.

**Say:** "The dashboard shows my role and the main actions. Everything is stored in a local database, so the
app works without internet."

### Scene 4: Register equipment (2:00 to 3:00)

**Show:** account menu › **Admin tools**. Briefly open **Users** (the four demo users and their roles) and
**Locations**. Then open **Equipment** and tap **+** (Add equipment):

- Equipment code `FE-0012`, name "Fire extinguisher FE-0012", type **Fire extinguisher**, pick a location, save.
- Add `EP-0003`, "Electrical panel EP-0003", type **Electrical panel**.

**Say:** "Only the Admin can manage users, locations and equipment. Each piece of equipment has a code that
matches its QR or barcode label, and its type decides the inspection checklist."

### Scene 5: Scan and inspect (3:00 to 4:15)

**Show:** sign out, and sign in as `demo.inspector`. Tap **Scan** and scan the FE-0012 QR label (or tap
**Scan a QR code from a picture** and choose the label picture). The checklist opens. Mark items **Pass**,
mark one item **Fail**, tap **Add note** and write the problem, add a photo with the camera. Tap
**Submit inspection** and show the result. Open the **History** tab.

**Say:** "The Inspector scans the QR label and the checklist for a fire extinguisher opens. Every item is
Pass, Fail or Not applicable. A failed item needs a note, and I can add photos. A failed critical item, or a
score below 80 percent, fails the inspection. The draft is saved as I go, and the result appears in
History."

### Scene 6: Barcode and registering a new code (4:15 to 4:45)

**Show:** still as `demo.inspector`, tap **Scan** and scan the EL-0007 barcode. The **New equipment** form
opens with the code filled in. Choose type **Emergency light**, a location, and save.

**Say:** "The app also reads barcodes. This code is not registered yet, so an Inspector can register it
straight away."

### Scene 7: Hazard report with photo (4:45 to 5:30)

**Show:** sign out, and sign in as `demo.employee`. Point out that there is no **Inspect** tab. Tap
**Report a hazard**, take a photo, describe it, enter the exact spot, and tap **Send report**. Show the
report in the list.

**Say:** "A garment employee cannot inspect equipment, but any worker can report a hazard with a photo, even
anonymously. Employees see only their own reports. Admins and Inspectors see every report."

### Scene 8: Role permissions (5:30 to 6:10)

**Show:** sign out, and sign in as `demo.security`. Scan FE-0012: the checklist opens. Go back and scan
EP-0003: the app refuses with "Security officers inspect fire safety equipment only…".

**Say:** "The Security officer patrols fire-safety equipment only. They can inspect the fire extinguisher, but
not the electrical panel. The app checks the role itself; it does not only hide buttons."

---

## Part B: Campus Navigator

### Scene 9: Floor plan viewing (6:10 to 6:50)

**Show:** open **Campus Nav 50%**. The sample floor appears. Pinch to zoom, then tap a fire exit marker (E)
and the assembly point (A). Point at the legend.

**Say:** "Campus Navigator opens with a sample floor that works offline. The markers show fire exits,
assembly points, shelters and safety equipment."

### Scene 10: Choose an institution and floor (6:50 to 7:30)

**Show:** tap **Get campus floors**. The approved floor of Demo University appears. Tap **Open in navigator**.
Show the **Building** and **Floor** choices. Tap the **Q** marker and **Open equipment record**.

**Say:** "Floor plans come from the campus service, and only plans approved by a Platform Admin are listed.
The app saves the floor for offline use. This marker is a registered fire extinguisher."

### Scene 11: Equipment QR and incident report (7:30 to 8:20)

**Show:** go back and tap **Scan equipment QR**. Scan the FE-101 label. The equipment page opens. Tap
**Report a problem with it**, add a photo, describe the problem, choose an urgency, put a pin on the floor and
send it. Show the reference on the report page.

**Say:** "A normal user does not need an account. Scanning the label opens the equipment record, and anyone
can report a problem with a photo. The private reference lets them follow the report later under Track a
report."

### Scene 12: Staff sign-in and roles (8:20 to 9:20)

**Show:** **Campus safety & staff sign-in** › **Staff sign in** as `demo.institution`. The header shows the
name and **Institution Administrator**. Open **Incidents**, open the new report, set the status to
**Under review** with a note, and tap **Post update**. Sign out.

Then sign in as `demo.platform`. The header shows **Head Admin**. Open **Plan approvals** and **Staff**
(institutions and invitations). Sign out.

**Say:** "Staff sign in with a username and password. The Institution Administrator manages only their own
institution: its incidents, equipment and floor plan requests. The Platform Admin approves floor plans and
manages institutions and staff. One Platform Admin is the Head Admin, created only on the server."

### Scene 13: Backend and tests (9:20 to 9:50)

**Show:** on the Mac, the terminal running the service, then run the service tests and show "OK":
`cd navigator/service && .venv/bin/python -m unittest test_campus`. Optionally show the Gradle test results.

**Say:** "The backend is a Python Flask service with an SQLite database. It has 17 automated tests for
accounts, floor plans, incidents and equipment. SafeStitch has 85 unit tests and 10 device tests."

---

## Scene 14: What comes next (9:50 to 10:20)

**Show:** ROADMAP.md on GitHub.

**Say:** "For the final submission I will add corrective actions and PDF reports to SafeStitch, and walking
routes, emergency guidance and live location to Campus Navigator. Thank you for watching."
