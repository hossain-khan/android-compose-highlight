#!/usr/bin/env python3
"""Generate 1800x600 dark and light GitHub README hero banners.

Requires Python 3.9+, Pillow, and Google Chrome / Chromium (override via CHROME_BIN).
By default, reads dark-mode screenshots from the sibling ``../android-hi-light``
repository; override with ``--screenshots-dir``.
"""

from __future__ import annotations

import argparse
import html
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_SCREENSHOTS_DIR = REPO_ROOT.parent / "android-hi-light" / "project-resources" / "screenshots"

GRAIN_SVG_URI = (
    "url(\"data:image/svg+xml;utf8,"
    "<svg xmlns='http://www.w3.org/2000/svg' width='220' height='220'>"
    "<filter id='n'><feTurbulence type='fractalNoise' baseFrequency='0.85' numOctaves='3' stitchTiles='stitch'/></filter>"
    "<rect width='220' height='220' filter='url(%23n)' opacity='0.55'/></svg>\")"
)

THEMES = {
    "dark": {
        "bg": "#0F1219",
        "bg_accent": (
            "radial-gradient(circle at 82% 20%, rgba(108, 92, 231, 0.22), transparent 55%), "
            "radial-gradient(circle at 22% 85%, rgba(38, 198, 218, 0.12), transparent 50%)"
        ),
        "ink": "#F3F4F6",
        "ink_sub": "rgba(243, 244, 246, 0.78)",
        "eyebrow_bg": "rgba(108, 92, 231, 0.18)",
        "eyebrow_ink": "#A79BFF",
        "eyebrow_border": "rgba(108, 92, 231, 0.42)",
        "grain_opacity": "0.04",
        "bezel_shadow": "0 40px 90px rgba(0, 0, 0, 0.60), 0 12px 28px rgba(0, 0, 0, 0.45)",
    },
    "light": {
        "bg": "#F6F7FA",
        "bg_accent": (
            "radial-gradient(circle at 85% 18%, rgba(108, 92, 231, 0.10), transparent 50%), "
            "radial-gradient(circle at 20% 85%, rgba(38, 198, 218, 0.08), transparent 48%)"
        ),
        "ink": "#1D1E22",
        "ink_sub": "rgba(29, 30, 34, 0.74)",
        "eyebrow_bg": "rgba(108, 92, 231, 0.11)",
        "eyebrow_ink": "#5142C9",
        "eyebrow_border": "rgba(108, 92, 231, 0.28)",
        "grain_opacity": "0.03",
        "bezel_shadow": "0 36px 80px rgba(29, 30, 34, 0.22), 0 10px 24px rgba(29, 30, 34, 0.12)",
    },
}


def find_chrome() -> str:
    candidates = [
        os.environ.get("CHROME_BIN", ""),
        shutil.which("google-chrome") or "",
        shutil.which("chromium") or "",
        shutil.which("chromium-browser") or "",
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        "/Applications/Chromium.app/Contents/MacOS/Chromium",
    ]
    for candidate in candidates:
        if candidate and Path(candidate).exists():
            return candidate
    sys.exit("Chrome/Chromium binary not found. Set CHROME_BIN env var.")


def prep_screenshot(src: Path, dst: Path, top: float, bottom: float, target_w_2x: int) -> str:
    if not src.exists():
        raise FileNotFoundError(f"Missing screenshot: {src}")
    with Image.open(src) as raw:
        im = raw.convert("RGB")
        w, h = im.size
        cropped = im.crop((0, int(round(h * top)), w, h - int(round(h * bottom))))
        if cropped.width > target_w_2x:
            new_h = round(cropped.height * (target_w_2x / cropped.width))
            cropped = cropped.resize((target_w_2x, new_h), Image.Resampling.LANCZOS)
        cropped.save(dst, "PNG", optimize=True)
    return dst.resolve().as_uri()


def render_html_to_png(
    chrome_bin: str,
    html_content: str,
    width: int,
    height: int,
    out_png: Path,
    tmp_dir: Path,
    scale: int = 2,
) -> None:
    html_file = tmp_dir / f"{out_png.stem}.html"
    raw_png = tmp_dir / f"{out_png.stem}_raw.png"
    html_file.write_text(html_content, encoding="utf-8")

    cmd = [
        chrome_bin,
        "--headless=new",
        "--disable-gpu",
        "--no-sandbox",
        "--hide-scrollbars",
        f"--force-device-scale-factor={scale}",
        f"--window-size={width},{height}",
        f"--screenshot={raw_png}",
        html_file.resolve().as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True, check=False)
    if res.returncode != 0 or not raw_png.exists():
        raise RuntimeError(f"Chrome rendering failed for {out_png.name}:\n{res.stderr}")

    with Image.open(raw_png) as raw:
        im = raw.convert("RGB")
        expected_scaled = (width * scale, height * scale)
        if im.size != expected_scaled:
            im = im.crop((0, 0, min(im.width, expected_scaled[0]), min(im.height, expected_scaled[1])))
        if im.size != (width, height):
            im = im.resize((width, height), Image.Resampling.LANCZOS)
        out_png.parent.mkdir(parents=True, exist_ok=True)
        im.save(out_png, "PNG", optimize=True)


def build_banner_html(
    theme_name: str,
    icon_uri: str,
    primary_uri: str,
    secondary_uri: str,
    phone_uri: str,
) -> str:
    theme = THEMES[theme_name]
    is_dark = theme_name == "dark"
    grid_color = "rgba(255,255,255,0.045)" if is_dark else "rgba(29,30,34,0.055)"
    pill_bg = "rgba(255,255,255,0.08)" if is_dark else "rgba(29,30,34,0.06)"
    pill_border = "rgba(255,255,255,0.20)" if is_dark else "rgba(29,30,34,0.16)"
    pills_html = "".join(f'<span class="banner-pill">{html.escape(p)}</span>' for p in ["ANDROID", "OFFLINE", "OPEN SOURCE"])

    return f"""<!doctype html>
<html>
<head>
<meta charset="utf-8">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Inter:wght@300;400;500;600;700&display=swap" />
<style>
* {{ box-sizing: border-box; margin: 0; padding: 0; }}
html, body {{
  width: 1800px;
  height: 600px;
  overflow: hidden;
  font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
  background-color: {theme['bg']};
  background-image: {theme['bg_accent']};
  color: {theme['ink']};
  -webkit-font-smoothing: antialiased;
  position: relative;
}}
.grain {{
  position: absolute;
  inset: 0;
  background-image: {GRAIN_SVG_URI};
  opacity: {theme['grain_opacity']};
  pointer-events: none;
  z-index: 1;
}}
.canvas {{ position: relative; width: 1800px; height: 600px; z-index: 2; overflow: hidden; }}
.grid-lines {{
  position: absolute; inset: 0;
  background-image: linear-gradient(to right, {grid_color} 1px, transparent 1px), linear-gradient(to bottom, {grid_color} 1px, transparent 1px);
  background-size: 72px 72px; mask-image: radial-gradient(ellipse at 64% 50%, black 25%, transparent 82%);
}}
.left {{ position: absolute; left: 76px; top: 76px; width: 720px; z-index: 5; }}
.brand {{ display: flex; align-items: center; gap: 20px; margin-bottom: 28px; }}
.app-icon {{ height: 62px; width: auto; display: block; }}
.eyebrow {{
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px;
  border-radius: 999px;
  background: {theme['eyebrow_bg']};
  border: 1.5px solid {theme['eyebrow_border']};
  color: {theme['eyebrow_ink']};
  font-size: 15px;
  font-weight: 580;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  line-height: 1;
}}
.eyebrow-dot {{ width: 7px; height: 7px; border-radius: 999px; background: #6C5CE7; }}
.title {{ font-size: 80px; font-weight: 480; line-height: 1.02; letter-spacing: -0.028em; margin-bottom: 18px; }}
.subtitle {{ font-size: 27px; font-weight: 380; line-height: 1.36; color: {theme['ink_sub']}; max-width: 640px; margin-bottom: 34px; }}
.pills {{ display: flex; gap: 12px; }}
.banner-pill {{
  padding: 9px 20px; border-radius: 999px; background: {pill_bg};
  border: 1.5px solid {pill_border}; color: {theme['ink']};
  font-size: 16px; font-weight: 520; letter-spacing: 0.07em;
}}
.device-secondary {{
  position: absolute; left: 1215px; top: 170px; width: 680px; padding: 14px;
  border-radius: 26px; background: #1B1917; border: 1.5px solid rgba(255,255,255,0.14);
  box-shadow: {theme['bezel_shadow']}; transform: rotate(5deg); z-index: 2;
}}
.device-secondary img {{ display: block; width: 100%; border-radius: 14px; }}
.device-primary {{
  position: absolute; left: 825px; top: 58px; width: 750px; padding: 15px;
  border-radius: 28px; background: linear-gradient(145deg, #2E2A26 0%, #191715 100%);
  border: 1.5px solid rgba(255,255,255,0.20); box-shadow: {theme['bezel_shadow']};
  transform: rotate(-3.2deg); z-index: 3;
}}
.device-primary-inner {{ background: #18181B; border-radius: 14px; overflow: hidden; }}
.device-primary img {{ display: block; width: 100%; }}
.device-phone {{
  position: absolute; left: 1475px; top: 156px; width: 256px; padding: 10px 10px 0 10px;
  border-radius: 32px 32px 0 0; background: linear-gradient(180deg, #2B2723 0%, #181614 100%);
  border: 1.5px solid rgba(255,255,255,0.22); border-bottom: none;
  box-shadow: {theme['bezel_shadow']}; transform: rotate(3deg); z-index: 4;
}}
.device-phone-screen {{ width: 100%; border-radius: 22px 22px 0 0; overflow: hidden; background: #18181B; }}
.device-phone-screen img {{ display: block; width: 100%; height: auto; }}
</style>
</head>
<body>
  <div class="grain"></div>
  <div class="canvas">
    <div class="grid-lines"></div>
    <div class="left">
      <div class="brand">
        <img class="app-icon" src="{icon_uri}" alt="Compose Highlight Logo" />
        <div class="eyebrow"><span class="eyebrow-dot"></span>JETPACK COMPOSE · 190+ LANGUAGES</div>
      </div>
      <h1 class="title">Compose Highlight</h1>
      <p class="subtitle">Syntax highlighting for Jetpack Compose powered by Highlight.js &amp; native AnnotatedString.</p>
      <div class="pills">{pills_html}</div>
    </div>
    <div class="device-secondary"><img src="{secondary_uri}" alt="" /></div>
    <div class="device-primary"><div class="device-primary-inner"><img src="{primary_uri}" alt="" /></div></div>
    <div class="device-phone"><div class="device-phone-screen"><img src="{phone_uri}" alt="" /></div></div>
  </div>
</body>
</html>
"""


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate dark and light README hero banners.")
    parser.add_argument(
        "--screenshots-dir",
        type=Path,
        default=DEFAULT_SCREENSHOTS_DIR,
        help="Path to android-hi-light project-resources/screenshots directory.",
    )
    args = parser.parse_args()

    chrome_bin = find_chrome()
    icon_uri = (REPO_ROOT / "docs/assets/images/logo-plain.png").resolve().as_uri()
    ss_dir = args.screenshots_dir.resolve()

    with tempfile.TemporaryDirectory(prefix="ch_banner_") as tmp:
        tmp_dir = Path(tmp)
        primary_uri = prep_screenshot(
            ss_dir / "pixeltablet-2026.12.11-v0.27.0-dark/09_showcase.png",
            tmp_dir / "primary.png",
            top=0.032,
            bottom=0.024,
            target_w_2x=1500,
        )
        secondary_uri = prep_screenshot(
            ss_dir / "pixeltablet-2026.12.11-v0.27.0-dark/02_snippet_detail.png",
            tmp_dir / "secondary.png",
            top=0.032,
            bottom=0.024,
            target_w_2x=1360,
        )
        phone_uri = prep_screenshot(
            ss_dir / "pixel10proxl-2026.12.11-v0.27.0-dark/07_code_playground.png",
            tmp_dir / "phone.png",
            top=0.045,
            bottom=0.020,
            target_w_2x=520,
        )

        out_dark = REPO_ROOT / "resources/banner/readme-banner-dark.png"
        out_light = REPO_ROOT / "resources/banner/readme-banner-light.png"
        for theme_name, out_path in [("dark", out_dark), ("light", out_light)]:
            html_str = build_banner_html(theme_name, icon_uri, primary_uri, secondary_uri, phone_uri)
            render_html_to_png(chrome_bin, html_str, 1800, 600, out_path, tmp_dir, scale=2)
            with Image.open(out_path) as im:
                assert im.size == (1800, 600) and im.mode == "RGB"
            print(f"  ✓ {out_path}")


if __name__ == "__main__":
    main()
