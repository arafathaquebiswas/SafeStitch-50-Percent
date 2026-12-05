"use strict";

function imagePoint(event, image) {
  const box = image.getBoundingClientRect();
  return {x: Math.round((event.clientX - box.left) * image.naturalWidth / box.width),
          y: Math.round((event.clientY - box.top) * image.naturalHeight / box.height)};
}
function markImage(frame, x, y) {
  const img = frame.querySelector("img"), dot = frame.querySelector(".map-pin");
  dot.hidden = !img.naturalWidth || x === "" || y === "";
  if (!dot.hidden) {
    dot.style.left = (100 * Number(x) / img.naturalWidth) + "%";
    dot.style.top = (100 * Number(y) / img.naturalHeight) + "%";
  }
}
for (const pin of document.querySelectorAll(".pin")) {
  const form = pin.closest("form"), select = form.elements.plan, campus = form.elements.campus;
  const panel = pin.querySelector(".pin-panel"), img = pin.querySelector("img");
  const draw = () => markImage(pin,form.elements.x.value,form.elements.y.value);
  function update(reset) {
    for (const o of select.options) o.hidden = !!o.value && !!campus && o.dataset.campus !== campus.value;
    if (select.selectedOptions[0]?.hidden) select.value = "";
    panel.hidden = !select.value;
    if (reset) form.elements.x.value = form.elements.y.value = "";
    if (select.value) img.src = "/plans/" + encodeURIComponent(select.value) + "/drawing.png";
    draw();
  }
  select.onchange = () => update(true);
  if (campus) campus.addEventListener("change", () => update(true));
  img.onload = draw;
  img.onclick = (e) => {
    const p = imagePoint(e,img);
    form.elements.x.value = p.x; form.elements.y.value = p.y; draw();
  };
  form.elements.x.oninput = form.elements.y.oninput = draw;
  update(false);
}
for (const frame of document.querySelectorAll(".saved-pin")) {
  const draw = () => markImage(frame,frame.dataset.x,frame.dataset.y);
  frame.querySelector("img").onload = draw; draw();
}

function floorEditor(editor) {
  // 50% milestone: place, rename and remove named markers. Corridor links and alignment are on the roadmap.
  const by = (id) => document.getElementById(id);
  const graph = JSON.parse(by("floor-data").textContent), image = by("floor-image"), canvas = by("markers");
  const ctx = canvas.getContext("2d"), form = by("map-form"), editable = editor.dataset.editable === "yes";
  let selected = null, dirty = false;
  const marker = id => graph.places.find(p => p.id === Number(id));
  const distance = (a,b) => Math.hypot(a.x-b.x,a.y-b.y);
  const say = text => { if (editable) by("map-feedback").textContent = text; };
  function paint() {
    canvas.width = graph.width; canvas.height = graph.height;
    const unit = graph.width / Math.max(1,canvas.clientWidth);
    for (const p of graph.places) {
      ctx.beginPath();ctx.arc(p.point.x,p.point.y,(p.id===selected?7:5)*unit,0,2*Math.PI);
      ctx.fillStyle = p.id===selected?"#244f95":(p.kind==="Landmark"?"#176b54":"#963b2e");ctx.fill();
      ctx.strokeStyle="white";ctx.lineWidth=1.5*unit;ctx.stroke();
      ctx.font=(13*unit)+"px sans-serif";ctx.lineWidth=3*unit;
      ctx.strokeText(p.name,p.point.x+8*unit,p.point.y);ctx.fillText(p.name,p.point.x+8*unit,p.point.y);
    }
  }
  new ResizeObserver(paint).observe(canvas.parentElement);
  image.addEventListener("load", paint);paint();
  canvas.onclick = event => {
    if (!image.naturalWidth) return;
    const pos=imagePoint(event,image), radius=15*graph.width/canvas.clientWidth;
    const hit=graph.places.filter(p=>distance(p.point,pos)<=radius).sort((a,b)=>distance(a.point,pos)-distance(b.point,pos))[0];
    if (!editable) {selected=hit?.id;paint();return;}
    if (hit) {
      selected=hit.id;by("marker-name").value=hit.name;by("kind").value=hit.kind;say("Selected "+hit.name);
    } else {
      if (graph.places.length>=100) return say("This floor already has 100 markers.");
      const id=Math.max(0,...graph.places.map(p=>p.id))+1;
      const name=by("marker-name").value.trim()||"Marker "+id;
      graph.places.push({id,name,point:pos,kind:by("kind").value});selected=id;dirty=true;
      by("marker-name").value="";say("Added "+name);
    }
    paint();
  };
  if (!editable) return;
  function changeMarker(remove) {
    const p=marker(selected);
    if (!p) return say("Select a marker on the floor first.");
    if (remove) graph.places=graph.places.filter(v=>v.id!==selected);
    else { p.name=by("marker-name").value.trim()||p.name;p.kind=by("kind").value; }
    selected=null;dirty=true;paint();say("Marker updated.");
  }
  by("rename").onclick=()=>changeMarker(false);by("remove").onclick=()=>changeMarker(true);
  form.onsubmit=()=>{form.elements.graph.value=JSON.stringify(graph);dirty=false;};
  document.querySelector('form[action^="/reviews/"]')?.addEventListener("submit",e=>{
    if (dirty) {e.preventDefault();say("Save your markers before approving this floor.");by("map-feedback").scrollIntoView();}
  });
}
if (document.getElementById("editor")) floorEditor(document.getElementById("editor"));

// Copy a private reference. navigator.clipboard needs a secure (https) page, so fall back to a
// selected text area, and if copying is blocked, select the code so the person can copy it by hand.
for (const button of document.querySelectorAll("[data-copy-reference]")) {
  const box = button.closest(".reference"), code = box.querySelector("[data-reference]"), status = box.querySelector(".copy-status");
  const tell = text => { status.textContent = text; status.hidden = false; };
  function legacyCopy(text) {
    const area = document.createElement("textarea");
    area.value = text; area.readOnly = true; area.className = "offscreen";
    document.body.append(area); area.select();
    try { return document.execCommand("copy"); } finally { area.remove(); }
  }
  button.addEventListener("click", async () => {
    const text = code.textContent.trim();
    let copied = false;
    if (navigator.clipboard && window.isSecureContext) {
      try { await navigator.clipboard.writeText(text); copied = true; } catch { copied = false; }
    }
    if (!copied) { try { copied = legacyCopy(text); } catch { copied = false; } }
    if (copied) return tell("Reference copied. Paste it somewhere safe, such as your notes.");
    const range = document.createRange(); range.selectNodeContents(code);
    const selection = getSelection(); selection.removeAllRanges(); selection.addRange(range);
    tell("Copying is blocked here. The reference is selected so you can copy it yourself.");
  });
}
