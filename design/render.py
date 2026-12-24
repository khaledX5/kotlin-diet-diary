from pathlib import Path
from playwright.sync_api import sync_playwright
here = Path(__file__).resolve().parent
with sync_playwright() as p:
    b = p.chromium.launch()
    page = b.new_page(viewport={"width": 900, "height": 924}, device_scale_factor=2)
    page.on("pageerror", lambda e: print("ERR", e))
    page.goto((here / "directions.html").as_uri())
    page.evaluate("document.fonts.ready")
    for k, n in dict(a="1-market", b="2-plate", c="3-garden").items():
        page.locator("#" + k).screenshot(path=here / f"{n}.png")
    b.close()
