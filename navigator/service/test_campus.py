import io
import json
import re
import secrets
import sqlite3
import tempfile
import unittest
from contextlib import closing
from pathlib import Path
from threading import Barrier, Thread

import pymupdf
from PIL import Image

from campus import app_for, initialize_head


def example_pdf():
    with pymupdf.open() as d:
        p = d.new_page(width=400,height=240)
        p.draw_rect(pymupdf.Rect(12,12,388,228));p.draw_line((180,12),(180,120))
        d.new_page(width=240,height=400)
        return d.tobytes()


def example_photo():
    out=io.BytesIO()
    Image.new("RGB",(60,40),"teal").save(out,"JPEG")
    return out.getvalue()


def pdf_text(content):
    with pymupdf.open(stream=content,filetype="pdf") as d:
        return " ".join(p.get_text() for p in d)


class CampusWorkflows(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path=str(Path(self.tmp.name)/"service.sqlite")
        invitation=initialize_head(self.path,"Campus owner","North Campus")
        self.app=app_for(self.path,"http://localhost:8766")
        self.app.testing=True
        self.n=0
        self.password=secrets.token_urlsafe(12)
        self.head,self.student,self.facilities,self.other,self.peer=[self.app.test_client() for _ in range(5)]
        self.pair(self.head,invitation,"head.admin")
        self.post(self.head,"/staff",action="campus",name="South Campus")
        self.pair(self.facilities,self.invite(self.head,"Facilities","institution",1),"facilities")
        self.pair(self.peer,self.invite(self.head,"Deputy","platform"),"deputy")
        self.pair(self.other,self.invite(self.peer,"South facilities","institution",2),"south.facilities")

    def post(self,client,path,**fields):
        client.get("/")
        with client.session_transaction() as s:
            csrf=s["csrf"]
        self.n+=1
        return client.post(path,data={"csrf":csrf,"request_id":str(self.n),**fields})

    def activate(self,client,code,username,password=None):
        password=password or self.password
        return self.post(client,"/activate",invitation=code,username=username,password=password,confirm=password)

    def pair(self,client,code,username=None):
        self.n+=1
        self.assertEqual(self.activate(client,code,username or "staff"+str(self.n)).status_code,303)

    def sign_in(self,client,username,password=None):
        return self.post(client,"/signin",username=username,password=password or self.password)

    def invite(self,client,name,role,campus=None):
        response=self.post(client,"/staff",name=name,action=role,campus=campus or "")
        self.assertEqual(response.status_code,200,response.data)
        return re.search(rb"<code data-invite>([^<]+)",response.data)[1].decode()

    def submit_plan(self,client,page=1):
        return self.post(client,"/plans",campus="1",building="Teaching block",floor="Ground",page=str(page),
                         pdf=(io.BytesIO(example_pdf()),"drawing.pdf"))

    def plan_graph(self,client,path):
        return json.loads(re.search(rb'<script id="floor-data" type="application/json">([^<]+)',client.get(path).data)[1])

    def published(self,page=1):
        r=self.submit_plan(self.facilities,page)
        self.assertEqual(r.status_code,303,r.data)
        path=r.location
        raw=self.plan_graph(self.facilities,path)
        raw.update(places=[dict(id=1,name="Main exit",kind="FireExit",point=dict(x=100,y=200)),
                           dict(id=2,name="Reception",kind="Landmark",point=dict(x=500,y=200))])
        self.assertEqual(self.post(self.facilities,path+"/edit",version="1",graph=json.dumps(raw)).status_code,303)
        self.assertEqual(self.post(self.peer,path.replace("plans","reviews"),decision="Approved",version="2").status_code,303)
        return path.split("/")[-1]

    # ---- Roles and staff authentication ----

    def test_roles_and_head(self):
        with self.assertRaises(ValueError):
            initialize_head(self.path,"Second head","Other")
        code=self.invite(self.peer,"Another admin","platform")
        self.pair(self.app.test_client(),code)
        self.assertEqual(self.activate(self.student,code,"student.try").status_code,403)
        self.assertEqual(self.facilities.get("/staff").status_code,403)
        self.assertEqual(self.student.get("/incidents").status_code,403)
        self.assertEqual(self.student.get("/reviews").status_code,403)
        self.assertEqual(self.post(self.peer,"/staff/1/revoke").status_code,403)
        self.assertEqual(self.post(self.peer,"/staff",name="Another",action="head").status_code,400)
        with closing(sqlite3.connect(self.path)) as con:
            self.assertEqual(con.execute("SELECT count(*) FROM staff WHERE head=1").fetchone()[0],1)
            staff=con.execute("SELECT id FROM staff WHERE name='Facilities'").fetchone()[0]
        self.assertEqual(self.facilities.get("/incidents").status_code,200)
        self.assertEqual(self.post(self.peer,"/staff/"+str(staff)+"/revoke").status_code,303)
        self.assertEqual(self.facilities.get("/incidents").status_code,403)

    def test_sign_in_and_out(self):
        self.assertIn(b"Staff sign in",self.student.get("/").data)
        self.assertIn(b"Campus owner \xc2\xb7 Head Admin",self.head.get("/").data)
        self.assertIn(b"Facilities \xc2\xb7 Institution Administrator",self.facilities.get("/").data)
        self.assertEqual(self.post(self.head,"/signout").status_code,303)
        self.assertEqual(self.head.get("/staff").status_code,403)
        self.assertIn(b"Staff sign in",self.head.get("/").data)
        self.assertEqual(self.sign_in(self.head,"head.admin","wrong-password-1").status_code,401)
        self.assertEqual(self.sign_in(self.head,"nobody.here").status_code,401)
        self.assertEqual(self.sign_in(self.head,"HEAD.ADMIN").status_code,303)
        self.assertEqual(self.head.get("/staff").status_code,200)
        # Signing out on one phone leaves the person signed in on another.
        laptop=self.app.test_client()
        self.assertEqual(self.sign_in(laptop,"head.admin").status_code,303)
        self.post(laptop,"/signout")
        self.assertEqual(laptop.get("/staff").status_code,403)
        self.assertEqual(self.head.get("/staff").status_code,200)

    def test_lockout_after_wrong_passwords(self):
        phone=self.app.test_client()
        for _ in range(5):
            self.assertEqual(self.sign_in(phone,"facilities","not-the-password").status_code,401)
        self.assertEqual(self.sign_in(phone,"facilities").status_code,429)
        with closing(sqlite3.connect(self.path)) as con, con:
            con.execute("UPDATE staff SET locked=0 WHERE username='facilities'")
        self.assertEqual(self.sign_in(phone,"facilities").status_code,303)

    def test_activation_rules(self):
        code=self.invite(self.head,"New admin","platform")
        phone=self.app.test_client()
        self.assertEqual(self.activate(phone,code,"x").status_code,400)
        self.assertEqual(self.activate(phone,code,"new.admin","short").status_code,400)
        self.assertEqual(self.post(phone,"/activate",invitation=code,username="new.admin",password=self.password,
                                   confirm=self.password+"x").status_code,400)
        self.assertEqual(self.activate(phone,code,"new.admin","new.admin").status_code,400)
        self.assertEqual(self.activate(phone,code,"Deputy").status_code,400)
        self.assertEqual(self.activate(phone,code,"new.admin").status_code,303)
        self.assertEqual(self.activate(self.app.test_client(),code,"other.name").status_code,403)
        with closing(sqlite3.connect(self.path)) as con:
            stored=con.execute("SELECT password FROM staff WHERE username='new.admin'").fetchone()[0]
        self.assertNotIn(self.password,stored)

    def test_reset_revoke_and_password_change(self):
        with closing(sqlite3.connect(self.path)) as con:
            person=str(con.execute("SELECT id FROM staff WHERE username='facilities'").fetchone()[0])
        r=self.post(self.peer,"/staff/"+person+"/reset")
        self.assertEqual(r.status_code,200)
        code=re.search(rb"<code data-invite>([^<]+)",r.data)[1].decode()
        self.assertEqual(self.facilities.get("/incidents").status_code,403)
        self.assertEqual(self.sign_in(self.app.test_client(),"facilities").status_code,401)
        fresh=self.password+"-new"
        self.assertEqual(self.activate(self.facilities,code,"facilities",fresh).status_code,303)
        self.assertEqual(self.facilities.get("/incidents").status_code,200)
        # A new password signs the person out on their other phones.
        tablet=self.app.test_client()
        self.assertEqual(self.sign_in(tablet,"facilities",fresh).status_code,303)
        self.assertEqual(self.post(self.facilities,"/account",current="wrong-password",password=self.password,
                                   confirm=self.password).status_code,400)
        self.assertEqual(self.post(self.facilities,"/account",current=fresh,password=self.password,
                                   confirm=self.password).status_code,303)
        self.assertEqual(tablet.get("/incidents").status_code,403)
        self.assertEqual(self.facilities.get("/incidents").status_code,200)
        self.assertEqual(self.post(self.peer,"/staff/1/reset").status_code,403)
        self.assertEqual(self.post(self.facilities,"/staff/"+person+"/reset").status_code,403)
        self.assertEqual(self.post(self.peer,"/staff/"+person+"/revoke").status_code,303)
        self.assertEqual(self.facilities.get("/incidents").status_code,403)
        self.assertEqual(self.sign_in(self.app.test_client(),"facilities").status_code,401)

    def test_head_recovery(self):
        code=initialize_head(self.path,"","",recover=True)
        self.assertEqual(self.head.get("/staff").status_code,403)
        self.assertEqual(self.sign_in(self.app.test_client(),"head.admin").status_code,401)
        self.assertEqual(self.activate(self.head,code,"head.admin",self.password+"-2").status_code,303)
        self.assertEqual(self.head.get("/staff").status_code,200)

    def test_racing_head_initialization(self):
        path=str(Path(self.tmp.name)/"race.sqlite")
        from campus import database
        database(path)
        gate=Barrier(2);created=[]
        def create():
            gate.wait()
            try: initialize_head(path,"Owner","Campus");created.append(True)
            except ValueError: created.append(False)
        workers=[Thread(target=create),Thread(target=create)]
        for worker in workers: worker.start()
        for worker in workers: worker.join()
        self.assertEqual(sorted(created),[False,True])

    # ---- Institutions, floors and floor plan viewing ----

    def test_only_staff_submit_and_only_platform_admins_approve(self):
        self.assertEqual(self.submit_plan(self.student).status_code,403)
        self.assertEqual(self.submit_plan(self.other).status_code,403)   # South Campus staff cannot add North floors
        r=self.submit_plan(self.facilities)
        self.assertEqual(r.status_code,303,r.data)
        path=r.location
        self.assertIn(b"Pending",self.facilities.get(path).data)
        self.assertEqual(self.app.test_client().get(path).status_code,404)
        self.assertEqual(self.other.get(path).status_code,404)
        self.assertNotIn(b"Teaching block",self.student.get("/plans").data)
        self.assertIn(b"Teaching block",self.facilities.get("/reviews").data)
        self.assertNotIn(b"Teaching block",self.other.get("/reviews").data)
        review=path.replace("plans","reviews")
        self.assertEqual(self.post(self.facilities,review,decision="Approved",version="1").status_code,403)
        self.assertEqual(self.post(self.student,review,decision="Approved",version="1").status_code,403)
        self.assertEqual(self.post(self.head,review,decision="Changes requested",note="x",version="1").status_code,400)
        self.assertEqual(self.post(self.head,review,decision="Rejected",version="1").status_code,400)   # a reason is required
        self.assertEqual(self.post(self.head,review,decision="Rejected",note="Wrong building.",version="1").status_code,303)
        page=self.facilities.get(path).data
        self.assertIn(b"Rejected",page)
        self.assertIn(b"Wrong building.",page)
        self.assertEqual(self.post(self.head,review,decision="Approved",version="2").status_code,409)
        self.assertEqual(self.post(self.facilities,path+"/edit",version="2",graph=json.dumps(self.plan_graph(self.facilities,path))).status_code,409)
        self.assertEqual(self.submit_plan(self.facilities,page=3).status_code,400)

    def test_markers_and_published_floor(self):
        r=self.submit_plan(self.facilities)
        path=r.location
        raw=self.plan_graph(self.facilities,path)
        raw.update(places=[dict(id=1,name="Exit",kind="Teleporter",point=dict(x=1,y=1))])
        self.assertEqual(self.post(self.facilities,path+"/edit",version="1",graph=json.dumps(raw)).status_code,400)
        raw.update(places=[dict(id=1,name="Exit",kind="FireExit",point=dict(x=99999,y=1))])
        self.assertEqual(self.post(self.facilities,path+"/edit",version="1",graph=json.dumps(raw)).status_code,400)
        # Corridors and alignment are outside the milestone: the editor stores markers only.
        raw.update(places=[dict(id=1,name="Exit",kind="FireExit",point=dict(x=100,y=200)),
                           dict(id=2,name="Hall",kind="Landmark",point=dict(x=500,y=200))],
                   corridors=[dict(a=1,b=2)],alignment=dict(origin=dict(x=1,y=1),pixelsPerMetre=20,northAngle=0))
        self.assertEqual(self.post(self.facilities,path+"/edit",version="1",graph=json.dumps(raw)).status_code,303)
        saved=self.plan_graph(self.facilities,path)
        self.assertEqual(saved["corridors"],[])
        self.assertNotIn("alignment",saved)
        self.assertEqual(self.post(self.peer,path.replace("plans","reviews"),decision="Approved",version="2").status_code,303)
        pid=path.split("/")[-1]
        self.assertIn(b"Teaching block",self.student.get("/plans").data)
        data=self.student.get("/api/floors/"+pid).json
        self.assertEqual([p["name"] for p in data["places"]],["Exit","Hall"])
        self.assertEqual((data["width"],data["building"],data["level"]),(1600,"North Campus · Teaching block","Ground"))
        self.assertEqual(self.student.get("/plans/"+pid+"/drawing.png").mimetype,"image/png")
        self.assertEqual(self.student.get("/offline/"+pid).status_code,200)
        newer=self.published()
        self.assertEqual(self.app.test_client().get("/api/floors/"+pid).status_code,404)
        self.assertEqual(self.student.get("/api/floors/"+newer).json["publicationKey"],data["publicationKey"])

    def test_evacuation_plan_picture_becomes_a_floor(self):
        out=io.BytesIO(); Image.new("RGBA",(300,200),(0,0,0,0)).save(out,"PNG")   # transparent background
        r=self.post(self.facilities,"/plans",campus="1",building="Annex",floor="Ground",page="3",
                    pdf=(io.BytesIO(out.getvalue()),"evacuation.png"))
        self.assertEqual(r.status_code,303,r.data)   # the page number is ignored for a picture
        graph=self.plan_graph(self.facilities,r.location)
        self.assertEqual(graph["width"],1600)
        self.assertLessEqual(abs(graph["height"]-1067),1)
        drawing=Image.open(io.BytesIO(self.facilities.get(r.location+"/drawing.png").data)).convert("RGB")
        self.assertEqual(drawing.getpixel((10,10)),(255,255,255))   # transparency becomes white paper
        jpg=io.BytesIO(); Image.new("RGB",(200,300),"white").save(jpg,"JPEG")
        self.assertEqual(self.post(self.facilities,"/plans",campus="1",building="Annex",floor="First",page="1",
                                   pdf=(io.BytesIO(jpg.getvalue()),"plan.jpg")).status_code,303)
        self.assertEqual(self.post(self.facilities,"/plans",campus="1",building="Annex",floor="Roof",page="1",
                                   pdf=(io.BytesIO(b"GIF89a not supported"),"plan.gif")).status_code,400)

    # ---- Incident reporting ----

    def test_incident_report_with_photo_and_status_updates(self):
        pid=self.published()
        data=dict(campus=1,location="Level 1, desk",description="Light cover is loose",urgency="Priority",plan=pid,x="100",y="200",request_id="same-report")
        first=self.post(self.student,"/report",photo=(io.BytesIO(example_photo()),"before.jpg"),**data)
        self.assertEqual(first.status_code,303,first.data)
        path=first.location
        self.assertEqual(self.post(self.student,"/report",**data).location,path)   # a double tap files one report
        reporter=self.app.test_client()
        self.assertEqual(reporter.get(path).status_code,404)
        page=self.student.get(path).data.decode()
        receipt=re.search(r"<code data-reference>([^<]+)",page)[1]
        self.assertIn("data-copy-reference",page)
        self.assertEqual(self.post(reporter,"/track",reference=receipt).location,path)
        self.assertEqual(reporter.get(path+"/photo").mimetype,"image/jpeg")
        self.assertEqual(reporter.get(path+"/drawing.png").mimetype,"image/png")
        self.assertEqual(self.other.get(path).status_code,404)
        self.assertEqual(self.post(self.other,path+"/update",version="1",status="Resolved",note="x").status_code,404)
        self.assertEqual(self.post(reporter,path+"/update",version="1",status="Resolved",note="x").status_code,403)
        self.assertIn(b"Level 1, desk",self.facilities.get("/incidents").data)
        self.assertIn(b"Level 1, desk",self.head.get("/incidents").data)
        self.assertNotIn(b"Level 1, desk",self.other.get("/incidents").data)
        self.assertEqual(self.post(self.facilities,path+"/update",version="1",status="Fixed?",note="x").status_code,400)
        for version,status in enumerate(("Under review","Repair in progress","Resolved"),1):
            result=self.post(self.facilities,path+"/update",version=str(version),status=status,note="Update "+str(version))
            self.assertEqual(result.status_code,303,result.data)
        self.assertEqual(self.post(self.facilities,path+"/update",version="1",status="Resolved",note="stale").status_code,409)
        public=reporter.get(path).data
        self.assertIn(b"Resolved",public)
        self.assertIn(b"Update 3",public)
        self.assertEqual(self.post(self.student,"/report",campus=1,location="Gate",description="x",urgency="Whenever").status_code,400)

    def test_times_display_in_bangladesh_time(self):
        from common import show_date, show_time
        # 18:30 UTC is 00:30 the next day in Dhaka (UTC+6).
        self.assertEqual(show_time("2026-12-01T18:30:00+00:00"),"2 Dec 2026, 12:30 AM")
        self.assertEqual(show_time("2026-12-01T06:05:00+00:00"),"1 Dec 2026, 12:05 PM")
        self.assertEqual(show_date("2027-01-15"),"15 Jan 2027")
        self.assertEqual(show_date(""),"")
        path=self.post(self.student,"/report",campus=1,location="Gate",description="Light out",urgency="Routine").location
        with closing(sqlite3.connect(self.path)) as con, con:
            con.execute("UPDATE events SET created='2026-12-01T18:30:00+00:00'")
        page=self.student.get(path).data.decode()
        self.assertIn('<time datetime="2026-12-01T18:30:00+00:00">2 Dec 2026, 12:30 AM</time>',page)
        self.assertIn("Bangladesh time",page)

    # ---- Equipment registration and QR labels ----

    def test_equipment_registration_and_qr_label(self):
        import safety
        pid=self.published()
        data=dict(campus=1,code="LT-1",name="Emergency light",location="Reception",purchased="2025-01-12",
                  expiry="2028-02-15",service="",plan=pid,x=100,y=200)
        self.assertEqual(self.post(self.student,"/equipment/new",**data).status_code,403)
        self.assertEqual(self.post(self.other,"/equipment/new",**data).status_code,403)
        self.assertEqual(self.post(self.facilities,"/equipment/new",**dict(data,expiry="2024-01-01")).status_code,400)
        request=self.post(self.facilities,"/equipment/new",**data)
        self.assertEqual(request.status_code,303,request.data)
        asset=request.location
        aid=asset.split("/")[-1]
        page=self.student.get(asset).data
        for expected in (b"Emergency light",b"12 Jan 2025",b"15 Feb 2028",b"Reception"):
            self.assertIn(expected,page)
        self.assertIn(b"LT-1",self.student.get("/equipment").data)
        # The QR label holds the equipment page URL, which the app's scanner opens.
        seen=[]
        original=safety.label_pdf
        safety.label_pdf=lambda item,url: seen.append(url) or original(item,url)
        try:
            label=self.student.get(asset+"/label.pdf").data
        finally:
            safety.label_pdf=original
        self.assertEqual(seen,["http://localhost:8766/equipment/"+aid])
        self.assertIn("LT-1",pdf_text(label))
        self.assertIn("Scan for equipment details",pdf_text(label))
        published=self.student.get("/api/floors/"+pid).json
        self.assertEqual(published["places"][-1]["assetId"],aid)
        self.assertEqual(self.post(self.facilities,asset+"/edit",**dict(data,name="Emergency light (LED)",version="1")).status_code,303)
        self.assertIn(b"Emergency light (LED)",self.student.get(asset).data)
        self.assertEqual(self.post(self.facilities,asset+"/edit",**dict(data,version="1")).status_code,409)
        self.assertEqual(self.post(self.other,asset+"/edit",**dict(data,version="2")).status_code,403)

    def test_equipment_follows_new_floor_version(self):
        old=self.published()
        data=dict(campus=1,code="EX-7",name="Corridor extinguisher",location="Corridor",purchased="2025-03-01",expiry="",
                  service="",plan=old,x=100,y=200)
        near=self.post(self.facilities,"/equipment/new",**data).location.split("/")[-1]
        far=self.post(self.facilities,"/equipment/new",**dict(data,code="EX-8",x=1500,y=900)).location.split("/")[-1]
        new=self.published(page=2)
        floor=self.student.get("/api/floors/"+new).json
        pinned=[p.get("assetId") for p in floor["places"]]
        self.assertIn(near,pinned)
        self.assertNotIn(far,pinned)
        with closing(sqlite3.connect(self.path)) as con:
            self.assertEqual(dict(con.execute("SELECT code,plan FROM equipment").fetchall()),{"EX-7":new,"EX-8":None})

    # ---- Milestone scope ----

    def test_features_outside_the_milestone_are_not_served(self):
        pid=self.published()
        for client,path in ((self.head,"/dashboard"),(self.facilities,"/inspections/"+"0"*32),
                            (self.student,"/plans/"+pid+"/blueprint.pdf"),(self.student,"/device")):
            self.assertEqual(client.get(path).status_code,404,path)
        asset=self.post(self.facilities,"/equipment/new",campus=1,code="X-1",name="Hose",location="Hall",
                        purchased="2025-01-01",expiry="",service="").location
        self.assertEqual(self.student.get(asset+"/manual.pdf").status_code,404)
        self.assertEqual(self.facilities.get(asset+"/inspect").status_code,404)


class DemoData(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path=str(Path(self.tmp.name)/"demo.sqlite")
        self.passwords={"platform":secrets.token_urlsafe(12),"institution":secrets.token_urlsafe(12)}
        self.accounts=Path(self.tmp.name)/"demo-accounts.local.properties"
        self.accounts.write_text("# test\n"+"".join("campus."+k+".password="+v+"\n" for k,v in self.passwords.items()))

    def test_demo_accounts_sign_in_and_see_the_sample_floor(self):
        from demo import create_demo
        create_demo(self.path,str(self.accounts))
        app=app_for(self.path,"http://localhost:8766");app.testing=True
        for username,role,expected in (("demo.platform","platform",b"Head Admin"),("demo.institution","institution",b"Institution Administrator")):
            phone=app.test_client();phone.get("/")
            with phone.session_transaction() as s:
                csrf=s["csrf"]
            wrong=phone.post("/signin",data=dict(csrf=csrf,username=username,password="not-the-password"))
            self.assertEqual(wrong.status_code,401)
            ok=phone.post("/signin",data=dict(csrf=csrf,username=username,password=self.passwords[role]))
            self.assertEqual(ok.status_code,303,username)
            self.assertIn(expected,phone.get("/").data)
            self.assertEqual(phone.get("/staff").status_code,200 if role=="platform" else 403)
        visitor=app.test_client()
        self.assertIn(b"Main Building",visitor.get("/plans").data)
        self.assertIn(b"FE-101",visitor.get("/equipment").data)
        with closing(sqlite3.connect(self.path)) as con:
            pid=con.execute("SELECT id FROM plans WHERE status='Approved'").fetchone()[0]
            stored=" ".join(r[0] for r in con.execute("SELECT password FROM staff"))
        floor=visitor.get("/api/floors/"+pid).json
        self.assertEqual([p["kind"] for p in floor["places"]],["FireExit","FireExit","Landmark","FireAssembly","Equipment"])
        for value in self.passwords.values():
            self.assertNotIn(value,stored)
        with self.assertRaises(ValueError):
            create_demo(self.path,str(self.accounts))

    def test_missing_password_is_refused(self):
        from demo import create_demo
        self.accounts.write_text("campus.platform.password=short\n")
        with self.assertRaises(ValueError):
            create_demo(self.path,str(self.accounts))


if __name__=="__main__":
    unittest.main()
