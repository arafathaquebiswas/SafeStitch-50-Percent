"""Floor plans (50% milestone).

An Institution Administrator uploads a floor plan or evacuation plan picture for their institution and marks its
fire exits and assembly points; a Platform Admin approves or rejects it. Anyone can view approved floors.
Walking routes, corridor links and GPS alignment are outside the milestone (see ROADMAP.md).
"""
import json
import math
import uuid

from flask import Blueprint, Response, abort, flash, g, jsonify, redirect, render_template, request, url_for

from common import (can_manage, campus_id, check_scope, db, digest, field, now, one, operation,
                    private_status, remember, require, rows, staff_role, token, version)
from documents import floor_page, is_pdf, plan_document


maps = Blueprint("maps", __name__)
KINDS = {"Landmark", "FireExit", "FireAssembly", "EarthquakeAssembly", "FloodShelter"}
EDITABLE = ("Pending",)


def catalog(campus=None):
    sql = """SELECT p.id,p.campus,p.building,p.floor,i.name AS school FROM plans p
             JOIN institutions i ON i.id=p.campus WHERE p.status='Approved'"""
    if campus is not None:
        return rows(sql + " AND p.campus=? ORDER BY p.building,p.floor", (campus,))
    return rows(sql + " ORDER BY i.name,p.building,p.floor")


def plan_info(pid):
    record = require("""SELECT p.sequence,p.id,p.receipt,p.campus,p.building,p.floor,p.page,p.graph,p.status,p.note,
                        p.version,i.name AS school FROM plans p JOIN institutions i ON i.id=p.campus WHERE p.id=?""", (pid,))
    if record["status"] != "Approved" and not (can_manage(record["campus"]) or private_status(record["receipt"])):
        abort(404)
    return record


def valid_graph(value, original):
    """Markers only: each has a unique ID, a name, a symbol and a point inside the drawing."""
    def number(n, low, high):
        if type(n) not in (int, float) or not math.isfinite(n) or not low <= n <= high:
            raise ValueError("A map coordinate is outside the drawing.")
        return n

    try:
        places = value["places"]
        if not isinstance(places, list) or len(places) > 100:
            raise ValueError("A floor supports 100 markers.")
        result = {k: original[k] for k in ("width", "height")}
        result["places"], result["corridors"] = [], []
        ids = set()
        for p in places:
            key, label, kind = p["id"], p["name"], p.get("kind", "Landmark")
            if type(key) is not int or not 0 < key < 1000000 or key in ids or kind not in KINDS or not isinstance(label, str) or not 0 < len(label.strip()) <= 80:
                raise ValueError("Each marker needs a unique ID, a name, and a valid symbol.")
            ids.add(key)
            point = {"x": number(p["point"]["x"], 0, original["width"]), "y": number(p["point"]["y"], 0, original["height"])}
            result["places"].append(dict(id=key, name=label.strip(), point=point, kind=kind))
        return result
    except (TypeError, KeyError, AttributeError) as exc:
        raise ValueError("The map editor submitted an invalid drawing.") from exc


def map_pin(campus):
    pid = field("plan", required=False)
    if not pid:
        return None, None, None
    p = require("SELECT campus,graph FROM plans WHERE id=? AND status='Approved'", (pid,))
    if campus != p["campus"]:
        raise ValueError("Select a published floor at this institution.")
    graph = json.loads(p["graph"])
    try:
        x, y = float(field("x")), float(field("y"))
    except ValueError:
        raise ValueError("Tap the selected floor to place your pin.") from None
    if not (0 <= x <= graph["width"] and 0 <= y <= graph["height"]):
        raise ValueError("Choose a point inside the drawing.")
    return pid, x, y


@maps.get("/plans")
def library():
    return render_template("plans.html", plans=catalog())


@maps.post("/plans")
@staff_role()
def submit():
    campus, building, floor = campus_id(), field("building", 90), field("floor", 90)
    check_scope(campus)
    op = operation()
    old = one("SELECT id,receipt FROM plans WHERE operation=?", (op,))
    if old:
        return redirect(url_for("maps.detail", pid=old["id"]), 303)
    file = request.files.get("pdf")
    if not file:
        raise ValueError("Select a floor plan: a PDF, PNG or JPEG.")
    upload = file.read(12 * 1024 * 1024 + 1)
    data = plan_document(upload)
    page = int(field("page")) if is_pdf(upload) else 1   # a picture is always one page
    image, width, height = floor_page(data, page)
    graph = json.dumps(dict(width=width, height=height, places=[], corridors=[]))
    with db():
        db().execute("""INSERT OR IGNORE INTO plans(id,operation,receipt,campus,building,floor,page,graph,pdf,image,status,author,created)
                     VALUES(?,?,?,?,?,?,?,?,?,?,'Pending',?,?)""",
                     (uuid.uuid4().hex, op, token(), campus, building, floor, page, graph, data, image, g.staff["id"], now()))
    saved = require("SELECT id,receipt FROM plans WHERE operation=?", (op,))
    remember(saved["receipt"])
    return redirect(url_for("maps.detail", pid=saved["id"]), 303)


@maps.get("/plans/<pid>")
def detail(pid):
    p = plan_info(pid)
    manage = can_manage(p["campus"])
    return render_template("plan.html", p=p, editable=manage and p["status"] in EDITABLE, manage=manage,
                           graph=json.loads(p["graph"]))


@maps.get("/plans/<pid>/drawing.png")
def drawing(pid):
    plan_info(pid)
    return Response(require("SELECT image FROM plans WHERE id=?", (pid,))[0], mimetype="image/png")


@maps.post("/plans/<pid>/edit")
@staff_role()
def edit(pid):
    with db():
        db().execute("BEGIN IMMEDIATE")
        p = plan_info(pid)
        check_scope(p["campus"])
        if p["status"] not in EDITABLE:
            abort(409, "Only a floor waiting for approval can be changed.")
        version(p)
        graph = valid_graph(json.loads(field("graph", 150000)), json.loads(p["graph"]))
        db().execute("UPDATE plans SET graph=?,version=version+1 WHERE id=?", (json.dumps(graph), pid))
    flash("Markers saved.")
    return redirect(url_for("maps.detail", pid=pid), 303)


@maps.get("/reviews")
@staff_role()
def queue():
    where, args = ("1=1", ()) if g.staff["role"] == "platform" else ("p.campus=?", (g.staff["campus"],))
    q = rows("""SELECT p.id,p.floor,p.building,p.status,i.name school FROM plans p JOIN institutions i ON i.id=p.campus
               WHERE """ + where + " ORDER BY (p.status='Pending') DESC,p.sequence DESC", args)
    return render_template("reviews.html", plans=q)


@maps.post("/reviews/<pid>")
@staff_role("platform")
def review(pid):
    action, note = field("decision"), field("note", 1500, False)
    if action not in ("Approved", "Rejected"):
        abort(400)
    with db():
        db().execute("BEGIN IMMEDIATE")
        p = plan_info(pid)
        version(p)
        if p["status"] != "Pending":
            abort(409, "A decision has already been made.")
        if action == "Rejected" and not note:
            raise ValueError("Give the submitter a reason.")
        if action == "Approved":
            slot = (p["campus"], p["building"], p["floor"])
            current = one("SELECT sequence,id FROM plans WHERE campus=? AND building=? AND floor=? AND status='Approved'", slot)
            if current and current["sequence"] > p["sequence"]:
                abort(409, "A newer version of this floor has already been published.")
            db().execute("UPDATE plans SET status='Superseded',version=version+1 WHERE campus=? AND building=? AND floor=? AND status='Approved'", slot)
            if current:
                # Registered equipment follows the floor to its new version; pins outside the new drawing are cleared.
                size = json.loads(p["graph"])
                db().execute("""UPDATE equipment SET plan=?,version=version+1
                                WHERE plan=? AND x BETWEEN 0 AND ? AND y BETWEEN 0 AND ?""",
                             (pid, current["id"], size["width"], size["height"]))
                db().execute("UPDATE equipment SET plan=NULL,x=NULL,y=NULL,version=version+1 WHERE plan=?", (current["id"],))
        db().execute("UPDATE plans SET status=?,note=?,reviewer=?,version=version+1 WHERE id=?", (action, note, g.staff["id"], pid))
    return redirect(url_for("maps.detail", pid=pid), 303)


@maps.get("/api/floors/<pid>")
def manifest(pid):
    p = plan_info(pid)
    if p["status"] != "Approved":
        abort(404)
    graph = json.loads(p["graph"])
    assets = rows("SELECT id,name,x,y FROM equipment WHERE plan=? ORDER BY id", (pid,))
    for i, asset in enumerate(assets):
        graph["places"].append(dict(id=-(i+1), kind="Equipment", name=asset["name"], assetId=asset["id"],
                                    point=dict(x=asset["x"], y=asset["y"])))
    graph.update(id=pid, name=" · ".join([p["school"], p["building"], p["floor"]]),
                 building=p["school"] + " · " + p["building"], level=p["floor"],
                 publicationKey=digest(json.dumps([p["campus"], p["building"].casefold(), p["floor"].casefold()])),
                 revisionId=pid)
    return jsonify(graph)


@maps.get("/offline/<pid>")
def offline(pid):
    p = plan_info(pid)
    if p["status"] != "Approved":
        abort(404)
    return render_template("offline.html", p=p)
