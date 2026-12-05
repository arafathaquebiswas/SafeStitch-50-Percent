"""Demo data for the 50% milestone video and phone testing: `python campus.py demo --db ... --accounts-file ...`.

Creates one institution with a sample floor (approved), one registered fire extinguisher on that floor, and two
staff accounts that can sign in straight away:
  demo.platform     Head Admin (a Platform Admin)
  demo.institution  Institution Administrator for Demo University
Their passwords come from the git-ignored demo-accounts.local.properties file that scripts/make-demo-accounts.sh
writes (keys campus.platform.password and campus.institution.password). They are never stored in the repository.
"""
import io
import json
import sqlite3
import uuid
from contextlib import closing
from datetime import date, timedelta

from PIL import Image, ImageDraw, ImageFont
from werkzeug.security import generate_password_hash

from common import digest, local_today, now, token
from documents import floor_page, plan_document

INSTITUTION = "Demo University"
ACCOUNTS = (("platform", "demo.platform", "Demo Platform Admin"), ("institution", "demo.institution", "Demo Institution Admin"))


def read_passwords(path):
    values = {}
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                key, value = line.split("=", 1)
                values[key.strip()] = value.strip()
    passwords = {}
    for role, username, _ in ACCOUNTS:
        value = values.get("campus." + role + ".password", "")
        if not 10 <= len(value) <= 128 or value.lower() == username:
            raise ValueError("campus." + role + ".password is missing or too short in " + path +
                             ". Run scripts/make-demo-accounts.sh --new to add it.")
        passwords[role] = value
    return passwords


def sample_floor():
    """A simple ground-floor drawing: rooms either side of a corridor, an exit at each end, a lawn outside."""
    width, height = 1200, 760
    picture = Image.new("RGB", (width, height), "white")
    pen = ImageDraw.Draw(picture)
    text = ImageFont.load_default(size=26)
    small = ImageFont.load_default(size=22)
    wall = dict(fill="black", width=6)
    pen.rectangle((40, 610, width - 40, height - 20), fill=(222, 238, 222))   # lawn in front of the building
    pen.text((470, 700), "Front lawn", fill=(40, 90, 40), font=small)
    pen.rectangle((40, 40, width - 40, 600), outline="black", width=8)
    for y in (280, 360):                                    # corridor walls, open at both ends
        pen.line((40, y, width - 40, y), **wall)
    for x in (320, 600, 880):                               # room dividers
        pen.line((x, 40, x, 280), **wall)
        pen.line((x, 360, x, 600), **wall)
    for left in (40, 320, 600, 880):                        # a door from each room into the corridor
        pen.line((left + 110, 280, left + 170, 280), fill="white", width=8)
        pen.line((left + 110, 360, left + 170, 360), fill="white", width=8)
    pen.line((40, 290, 40, 350), fill="white", width=10)    # west exit
    pen.line((width - 40, 290, width - 40, 350), fill="white", width=10)  # east exit
    names = ("Room 101", "Room 102", "Lab 103", "Office 104", "Room 105", "Room 106", "Library 107", "Store 108")
    for i, name in enumerate(names):
        pen.text((40 + (i % 4) * 280 + 70, 150 if i < 4 else 470), name, fill="black", font=text)
    pen.text((700, 306), "Corridor", fill=(90, 90, 90), font=small)
    out = io.BytesIO()
    picture.save(out, "PNG")
    return out.getvalue(), width, height


def create_demo(path, accounts_file):
    from campus import database
    passwords = read_passwords(accounts_file)
    database(path)
    png, source_width, source_height = sample_floor()
    pdf = plan_document(png)
    image, width, height = floor_page(pdf, 1)
    sx, sy = width / source_width, height / source_height

    def at(x, y):
        return {"x": round(x * sx, 1), "y": round(y * sy, 1)}

    graph = dict(width=width, height=height, corridors=[], places=[
        dict(id=1, name="West fire exit", kind="FireExit", point=at(48, 320)),
        dict(id=2, name="East fire exit", kind="FireExit", point=at(1152, 320)),
        dict(id=3, name="Main corridor", kind="Landmark", point=at(600, 320)),
        dict(id=4, name="Assembly point (front lawn)", kind="FireAssembly", point=at(600, 660)),
    ])
    today = local_today()
    with closing(sqlite3.connect(path, timeout=12)) as connection, connection as con:
        con.execute("PRAGMA foreign_keys=ON")
        con.execute("BEGIN IMMEDIATE")
        if con.execute("SELECT id FROM staff WHERE head=1").fetchone():
            raise ValueError("This database already has a Head Admin. Use a new --db file for the demo.")
        campus = con.execute("INSERT INTO institutions(name) VALUES(?)", (INSTITUTION,)).lastrowid
        ids = {}
        for role, username, name in ACCOUNTS:
            ids[role] = con.execute(
                "INSERT INTO staff(name,role,campus,head,username,password) VALUES(?,?,?,?,?,?)",
                (name, role, campus if role == "institution" else None, 1 if role == "platform" else 0,
                 username, generate_password_hash(passwords[role]))).lastrowid
        pid = uuid.uuid4().hex
        con.execute("""INSERT INTO plans(id,operation,receipt,campus,building,floor,page,graph,pdf,image,status,
                       author,reviewer,created) VALUES(?,?,?,?,?,?,1,?,?,?,'Approved',?,?,?)""",
                    (pid, digest("demo-floor|" + pid), token(), campus, "Main Building", "Ground floor",
                     json.dumps(graph), pdf, image, ids["institution"], ids["platform"], now()))
        extinguisher = at(450, 300)
        con.execute("""INSERT INTO equipment(id,campus,code,name,location,purchased,expiry,service,plan,x,y)
                       VALUES(?,?,?,?,?,?,?,?,?,?,?)""",
                    (uuid.uuid4().hex, campus, "FE-101", "Fire extinguisher (CO2, 5 kg)", "Main Building, ground floor corridor",
                     (today - timedelta(days=200)).isoformat(), date(today.year + 2, today.month, 1).isoformat(),
                     (today + timedelta(days=90)).isoformat(), pid, extinguisher["x"], extinguisher["y"]))
