"""Turn the SVG foods and nav icons into Android vector drawables."""
import json, re, sys
from pathlib import Path
from xml.etree import ElementTree as ET
from playwright.sync_api import sync_playwright
here, res = Path(__file__).resolve().parent, Path(sys.argv[1]) / "drawable"
with sync_playwright() as p:
    b = p.chromium.launch(); page = b.new_page()
    for f in ("art.js", "art2.js"): page.add_script_tag(content=(here / f).read_text(encoding="utf-8").replace("const S=", "var S=").replace("const ic=", "var ic="))
    art, icons = page.evaluate("[S, ic]"); b.close()
def oval(cx, cy, rx, ry): return f"M{cx-rx},{cy}a{rx},{ry} 0 1,0 {2*rx},0a{rx},{ry} 0 1,0 {-2*rx},0z"
def nodes(el, inherited):
    a = {**inherited, **el.attrib}
    if el.tag in ("g", "svg"):
        for c in el: yield from nodes(c, {k: v for k, v in a.items() if k.startswith(("fill", "stroke"))})
        return
    f = lambda k: float(a[k])
    d = a["d"] if el.tag == "path" else oval(f("cx"), f("cy"), a.get("rx", a.get("r")) and float(a.get("rx", a.get("r"))), float(a.get("ry", a.get("r")))) if el.tag in ("circle", "ellipse") else None
    if el.tag == "rect":
        x, y, w, h, r = f("x"), f("y"), f("width"), f("height"), float(a.get("rx", 0))
        d = f"M{x+r},{y}h{w-2*r}a{r},{r} 0 0,1 {r},{r}v{h-2*r}a{r},{r} 0 0,1 {-r},{r}h{-(w-2*r)}a{r},{r} 0 0,1 {-r},{-r}v{-(h-2*r)}a{r},{r} 0 0,1 {r},{-r}z"
    out = [f'android:pathData="{d}"']
    fill, stroke = a.get("fill", "#000000"), a.get("stroke")
    if fill != "none": out.append(f'android:fillColor="{fill}"')
    if stroke: out += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{a["stroke-width"]}"', 'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
    if "opacity" in a: out.append(f'android:fillAlpha="{a["opacity"]}"')
    path = "<path " + " ".join(out) + " />"
    t = re.match(r"rotate\(([-\d.]+) ([-\d.]+) ([-\d.]+)\)", a.get("transform", ""))
    yield f'<group android:rotation="{t[1]}" android:pivotX="{t[2]}" android:pivotY="{t[3]}">{path}</group>' if t else path
def write(name, svg, box, dp, base={}):
    body = "\n    ".join(nodes(ET.fromstring(svg), base))
    (res / f"{name}.xml").write_text(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{dp}dp" android:height="{dp}dp" android:viewportWidth="{box}" android:viewportHeight="{box}">\n    {body}\n</vector>\n', encoding="utf-8", newline="\n")
for n, s in art.items(): write("food_" + n, s, 100, 96)
line = {"fill": "none", "stroke": "#000000", "stroke-width": "2.2"}
icons["plate"] = '<circle cx="15" cy="15" r="10.5"/><circle cx="15" cy="15" r="6"/>'
for n in ("home", "list", "plate"): write("ic_" + n if n != "plate" else "ic_plan", f"<g>{icons[n]}</g>", 30, 26, line)
print(len(art), "foods")
