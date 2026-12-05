"""Incidents and equipment (50% milestone).

Anyone can report a safety incident with an optional photo and a pin on a published floor, and later check it with
the private reference. Staff see the incidents at their institution and record status changes. Staff register
equipment; its printed QR label opens the equipment page in the app. Equipment inspections, manuals, repair
assignments, PDF reports and the staff dashboard are outside the milestone (see ROADMAP.md).
"""
import uuid

from flask import Blueprint, Response, abort, current_app, flash, g, redirect, render_template, request, url_for

from common import (can_manage, campus_id, check_scope, db, day, field, now, one, operation,
                    private_status, remember, require, rows, staff_role, token, version)
from documents import label_pdf, photo
from maps import catalog, map_pin


safety = Blueprint("safety", __name__)
STATES = ("Reported", "Under review", "Repair in progress", "Resolved")
URGENCY = ("Routine", "Priority", "Urgent")


def scoped():
    return None if g.staff["role"] == "platform" else g.staff["campus"]


@safety.route("/track", methods=["GET", "POST"])
def track():
    if request.method == "POST":
        ref = field("reference", 100)
        row = one("SELECT id FROM incidents WHERE receipt=?", (ref,))
        if row:
            remember(ref)
            return redirect(url_for("safety.incident", iid=row["id"]), 303)
        flash("No report matches that reference.")
    return render_template("track.html")


@safety.route("/report", methods=["GET", "POST"])
def report():
    if request.method == "GET":
        return render_template("report.html", plans=catalog(), urgencies=URGENCY)
    op = operation()
    existing = one("SELECT id,receipt FROM incidents WHERE operation=?", (op,))
    if existing:
        remember(existing["receipt"])
        return redirect(url_for("safety.incident", iid=existing["id"]), 303)
    campus = campus_id()
    pin = map_pin(campus)
    location, description, urgency = field("location", 240), field("description", 4000), field("urgency")
    if urgency not in URGENCY:
        raise ValueError("Select an urgency.")
    image = photo(request.files.get("photo"))
    iid, ref = uuid.uuid4().hex, token()
    with db():
        result = db().execute("""INSERT OR IGNORE INTO incidents(id,operation,receipt,campus,location,description,urgency,plan,x,y,photo,created)
                                 VALUES(?,?,?,?,?,?,?,?,?,?,?,?)""", (iid, op, ref, campus, location, description, urgency, *pin, image, now()))
        if result.rowcount:
            db().execute("INSERT INTO events(incident,status,note,created) VALUES(?,'Reported','Report received.',?)", (iid, now()))
    saved = require("SELECT id,receipt FROM incidents WHERE operation=?", (op,))
    remember(saved["receipt"])
    return redirect(url_for("safety.incident", iid=saved["id"]), 303)


def issue_info(iid):
    item = require("""SELECT id,receipt,campus,location,description,urgency,plan,x,y,photo IS NOT NULL AS has_photo,
                      status,created,version FROM incidents WHERE id=?""", (iid,))
    if not (can_manage(item["campus"]) or private_status(item["receipt"])):
        abort(404)
    return item


@safety.get("/incidents")
@staff_role()
def incidents():
    campus = scoped()
    items = rows("""SELECT n.id,n.location,n.description,n.urgency,n.status,n.created,i.name AS school FROM incidents n
                    JOIN institutions i ON i.id=n.campus WHERE (? IS NULL OR n.campus=?)
                    ORDER BY (n.status<>'Resolved') DESC,n.created DESC,n.rowid DESC""", (campus, campus))
    return render_template("incidents.html", items=items)


@safety.get("/incidents/<iid>")
def incident(iid):
    item = issue_info(iid)
    events = rows("SELECT id,status,note,created FROM events WHERE incident=? ORDER BY id", (iid,))
    return render_template("incident.html", item=item, events=events, states=STATES,
                           manageable=can_manage(item["campus"]))


@safety.get("/incidents/<iid>/photo")
def incident_photo(iid):
    issue_info(iid)
    record = one("SELECT photo FROM incidents WHERE id=?", (iid,))
    if not record or not record[0]:
        abort(404)
    return Response(record[0], mimetype="image/jpeg")


@safety.get("/incidents/<iid>/drawing.png")
def incident_drawing(iid):
    item = issue_info(iid)
    image = require("SELECT image FROM plans WHERE id=?", (item["plan"],))
    return Response(image[0], mimetype="image/png")


@safety.post("/incidents/<iid>/update")
@staff_role()
def update_incident(iid):
    check_scope(issue_info(iid)["campus"])
    target, note = field("status"), field("note", 4000)
    if target not in STATES:
        raise ValueError("Choose a listed status.")
    with db():
        db().execute("BEGIN IMMEDIATE")
        item = issue_info(iid)
        version(item)
        db().execute("UPDATE incidents SET status=?,version=version+1 WHERE id=?", (target, iid))
        db().execute("INSERT INTO events(incident,status,note,staff,created) VALUES(?,?,?,?,?)",
                     (iid, target, note, g.staff["id"], now()))
    return redirect(url_for("safety.incident", iid=iid), 303)


def get_asset(aid):
    return require("SELECT e.*,i.name AS school FROM equipment e JOIN institutions i ON i.id=e.campus WHERE e.id=?", (aid,))


@safety.get("/equipment")
def equipment():
    items = rows("""SELECT e.id,e.name,e.code,e.location,e.campus,i.name AS school FROM equipment e
                    JOIN institutions i ON i.id=e.campus ORDER BY i.name,e.code""")
    return render_template("equipment.html", items=items)


@safety.route("/equipment/new", methods=["GET", "POST"])
@safety.route("/equipment/<aid>/edit", methods=["GET", "POST"])
@staff_role()
def asset_form(aid=None):
    item = get_asset(aid) if aid else None
    if item:
        check_scope(item["campus"])
    if request.method == "GET":
        return render_template("asset_form.html", a=item, plans=catalog(scoped()))
    campus = item["campus"] if item else campus_id()
    check_scope(campus)
    pin = map_pin(campus)
    name, code, location = field("name", 100), field("code", 70), field("location", 240)
    purchased, expiry, service = day("purchased", True), day("expiry"), day("service")
    if expiry and expiry < purchased:
        raise ValueError("The expiry date must be on or after the purchase date.")
    fields = (code, name, location, purchased, expiry, service, *pin)
    with db():
        db().execute("BEGIN IMMEDIATE")
        if item:
            version(get_asset(aid))
            db().execute("""UPDATE equipment SET code=?,name=?,location=?,purchased=?,expiry=?,service=?,
                         plan=?,x=?,y=?,version=version+1 WHERE id=?""", (*fields, aid))
        else:
            aid = uuid.uuid4().hex
            db().execute("""INSERT INTO equipment(id,campus,code,name,location,purchased,expiry,service,plan,x,y)
                             VALUES(?,?,?,?,?,?,?,?,?,?,?)""", (aid, campus, *fields))
    return redirect(url_for("safety.asset", aid=aid), 303)


@safety.get("/equipment/<aid>")
def asset(aid):
    item = get_asset(aid)
    return render_template("asset.html", a=item, manageable=can_manage(item["campus"]))


@safety.get("/equipment/<aid>/label.pdf")
def label(aid):
    """A printable QR label. Scanning it in the app (Campus safety > Scan equipment QR) opens this equipment's page."""
    item = get_asset(aid)
    return Response(label_pdf(item, current_app.config["PUBLIC_URL"] + url_for("safety.asset", aid=aid)), mimetype="application/pdf")
