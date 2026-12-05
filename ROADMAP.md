# Roadmap: from the 50% milestone to the final submission

This file lists what is left after the 50% milestone. Most of these features already exist in the full
project ([SafeStitch-project](https://github.com/arafathaquebiswas/SafeStitch-project)). They were taken out of
this snapshot to keep it within the milestone scope, and they will be finished, tested and documented for the
final submission. What the milestone includes is described in [README.md](README.md).

## SafeStitch

### Inspections and follow-up

- **Corrective actions.** Each failed checklist item becomes exactly one corrective action, with a
  responsible person, a priority and a due date. It moves Open → In progress → Resolved → Verified, with an
  after-fix photo. The milestone records the failure and its note only.
- **Hazard follow-up.** Admins and inspectors assign a hazard report to a responsible person with an urgency
  and a due date. That person marks it fixed with a photo, and an admin verifies it, sends it back or
  dismisses it. In the milestone a hazard report is sent and viewed, but its status does not change.
- **Captured inspections.** Quick inspections from a single camera photo, linked to equipment, with status
  tags, a filtered list and a PDF export.

### Reports and labels

- **PDF inspection reports**, with company branding (name, logo and footer), and sharing from the phone.
- **QR label sheets.** Admins print a PDF sheet of QR labels for the equipment.

### Administration

- **Checklist editor.** Add, edit, reorder or switch off checklist questions per equipment type, mark photos
  as required, and import or export the questions as JSON. The milestone uses the built-in checklists.
- **Optional sync.** Upload inspections and corrective actions to a server when the phone is online. The
  milestone app has no internet permission.
- **Read-only SQL database viewer** for admins: tables, schemas, row counts and `SELECT` queries.

### Release

- Signed release build and Google Play internal testing. The milestone provides debug APKs and an unsigned
  release APK.

## Campus Navigator

### Navigation

- **Walking routes** between rooms along corridors, drawn on the floor plan.
- **Emergency guidance**: the route from the user's position to the nearest fire exit or assembly point.
- **Live location** on the floor, from the phone's location and step counting.
- **Floor alignment**: drawing scale and north direction, so routes and live location match the building.

### Floor plans

- **Full floor-plan editor**: corridors as well as markers. The milestone editor places, renames and removes
  markers only.
- **Import on the phone**: open a PDF page or a photo of an evacuation plan in the app.
- **Change requests**: a Platform Admin can request changes with a note, and the submitter resubmits. The
  milestone has Approve and Reject only.
- **Suggestions from normal users**, which the Institution Administrator forwards for approval.
- **Request history**: who submitted, reviewed and resubmitted each floor plan. Also the original blueprint
  PDF download and replacing the drawing of a pending request.

### Safety work

- **Equipment inspections** with checklists, and equipment manuals and instructions.
- **Repair assignment**: a responsible person, a deadline and repair photos for each incident. The milestone
  records status changes with a note.
- **Report reference as a PDF**, so the reporter can save or share it.
- **Staff dashboard**: open issues, overdue repairs, equipment that expires within 30 days, and a search of
  incident and inspection history.

### Service

- Deployment on a server with HTTPS, so phones can use it away from the development Mac.

## Known issues

- **Campus Navigator: plain `http` only to the development Mac.** Debug builds accept `http` only for
  `10.0.2.2`, `127.0.0.1` and `localhost`. A phone that is not connected by USB needs the service on HTTPS
  (see Service above).

## Fixed in this milestone

- **SafeStitch: an unfinished inspection could be continued by a different user.** If one user left an
  inspection unfinished and another user on the same phone opened the same equipment, the app resumed the
  first user's draft, which stayed recorded under the first user. Now each person continues only their own
  unfinished inspection; someone else's draft opened from History shows who started it and cannot be edited.
  `DraftOwnershipTest` and `InspectionRepositoryTest` check this. The full project still has the bug and will
  get the same fix.
