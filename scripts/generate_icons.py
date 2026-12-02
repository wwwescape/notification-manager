"""Generates the Notification Manager logo, launcher icons, status-bar icon and widget icons.

The mark is Material Symbols Outlined "notifications_paused" (FILL 0, wght 400, GRAD 0,
opsz 24): a bell with a "z" — notifications held, not lost. Phones and tablets share it.

Outputs follow the sibling apps' conventions: #2A7FFF glyph on white, a monochrome variant for
themed icons, a white status-bar icon, assets/logo.svg, and design/ PNGs for the Play Store. The
widget's toggle uses "notifications_paused" (muting) and "notifications" (not muting).

Usage: python scripts/generate_icons.py   (needs resvg-py: pip install resvg-py)
"""

from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
BLUE = "#2A7FFF"

# All glyphs use the Material Symbols viewBox: 0 -960 960 960.
PAUSED = (
    "M370-320h220v-72H480l110-136v-72H370v72h110L370-392v72ZM160-200v-80h80v-280q0-83 50-147.5"
    "T420-792v-28q0-25 17.5-42.5T480-880q25 0 42.5 17.5T540-820v28q80 20 130 84.5T720-560v280h80v80"
    "H160Zm320-300Zm0 420q-33 0-56.5-23.5T400-160h160q0 33-23.5 56.5T480-80ZM320-280h320v-280"
    "q0-66-47-113t-113-47q-66 0-113 47t-47 113v280Z"
)
BELL = (
    "M160-200v-80h80v-280q0-83 50-147.5T420-792v-28q0-25 17.5-42.5T480-880q25 0 42.5 17.5T540-820"
    "v28q80 20 130 84.5T720-560v280h80v80H160Zm320-300Zm0 420q-33 0-56.5-23.5T400-160h160q0 33-23.5"
    " 56.5T480-80ZM320-280h320v-280q0-66-47-113t-113-47q-66 0-113 47t-47 113v280Z"
)


def vector(width_dp, viewport, body, height_dp=None, viewport_height=None):
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{width_dp}dp"\n'
        f'    android:height="{height_dp or width_dp}dp"\n'
        f'    android:viewportWidth="{viewport}"\n'
        f'    android:viewportHeight="{viewport_height or viewport}">\n'
        f"{body}"
        "</vector>\n"
    )


def path_xml(color, data, indent):
    return f'{indent}<path\n{indent}    android:fillColor="{color}"\n{indent}    android:pathData="{data}" />\n'


def group(scale, tx, ty, color, data=PAUSED):
    return (
        "    <group\n"
        f'        android:scaleX="{scale}"\n'
        f'        android:scaleY="{scale}"\n'
        f'        android:translateX="{tx}"\n'
        f'        android:translateY="{ty}">\n'
        f"{path_xml(color, data, '        ')}"
        "    </group>\n"
    )


def glyph_24(data, color):
    """A plain 24dp icon in the Material Symbols coordinate space."""
    return vector(24, 960, '    <group android:translateY="960">\n' + path_xml(color, data, "        ") + "    </group>\n")


def write(rel, text):
    target = RES / rel if not rel.startswith("/") else ROOT / rel[1:]
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text, encoding="utf-8", newline="\n")


WHITE_1200 = '    <path\n        android:fillColor="#FFFFFFFF"\n        android:pathData="M0,0h1200v1200h-1200z" />\n'


def main():
    # Adaptive icon: 108dp canvas with the glyph inside the 66dp safe zone (same placement as
    # the sibling apps).
    write("drawable/ic_launcher_foreground.xml", vector(108, 1200, group(0.5625, 330, 870, BLUE)))
    write("drawable/ic_launcher_monochrome.xml", vector(108, 1200, group(0.5625, 330, 870, "#FFFFFFFF")))
    write(
        "drawable/ic_launcher_background.xml",
        vector(108, 108, '    <path\n        android:fillColor="#FFFFFFFF"\n        android:pathData="M0,0h108v108h-108z" />\n'),
    )
    write("drawable-nodpi/splash_icon.xml", vector(108, 1200, group(0.5625, 330, 870, BLUE)))
    write("drawable-nodpi/ic_app_icon.xml", vector(48, 1200, WHITE_1200 + group(0.8125, 210, 990, BLUE)))
    write("drawable-nodpi/ic_logo_mark.xml", glyph_24(PAUSED, BLUE).replace('"24dp"', '"48dp"'))

    write("drawable/ic_stat_mute.xml", glyph_24(PAUSED, "#FFFFFFFF"))
    write("drawable/ic_widget_muted.xml", glyph_24(PAUSED, "#FFFFFFFF").replace("#FFFFFFFF", "@color/widget_on_toggle_on"))
    write("drawable/ic_widget_unmuted.xml", glyph_24(BELL, "#FFFFFFFF").replace("#FFFFFFFF", "@color/widget_on_toggle_off"))

    adaptive = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@drawable/ic_launcher_background" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
        "</adaptive-icon>\n"
    )
    write("mipmap-anydpi-v26/ic_launcher.xml", adaptive)
    write("mipmap-anydpi-v26/ic_launcher_round.xml", adaptive)

    svg_glyph = f'<path fill="{BLUE}" d="{PAUSED}"/>'
    write("/assets/logo.svg", f'<svg xmlns="http://www.w3.org/2000/svg" height="24px" viewBox="0 -960 960 960" width="24px">{svg_glyph}</svg>\n')

    import resvg_py

    def png(svg, out, **kwargs):
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(bytes(resvg_py.svg_to_bytes(svg_string=svg, **kwargs)))

    # Play Store icon: full-bleed white square, glyph at the same proportion as the launcher icon.
    png(
        f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 1200 1200">'
        f'<rect width="1200" height="1200" fill="#fff"/>'
        f'<g transform="translate(210 990) scale(0.8125)">{svg_glyph}</g></svg>',
        ROOT / "design" / "logo-playstore-512.png",
    )
    png(
        f'<svg xmlns="http://www.w3.org/2000/svg" width="960" height="960" viewBox="0 -960 960 960">{svg_glyph}</svg>',
        ROOT / "design" / "logo-source.png",
    )


if __name__ == "__main__":
    main()
