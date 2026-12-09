"""Ícones do clima: uma definição só, gerando
   - os desenhos vetoriais do Fire TV (firetv/launcher/res/drawable/w_*.xml)
   - o bloco WEATHER_SVG usado pela LG e pela Samsung (webos/app/app.js e samsung/app/app.js)
Rodar: python tools/icones_clima.py   (da pasta do projeto)
Formas em uma grade de 24x24. Cada item: (tipo, dados, preenchimento, contorno, espessura)."""
import pathlib, re

AMARELO, LUA, NUVEM, NUVEM_ESC, NUVEM_TEMP, AZUL, NEVOA, VERMELHO = (
    "#FFD54F", "#FFE082", "#CFD8DC", "#B0BEC5", "#90A4AE", "#4FC3F7", "#B0BEC5", "#EF9A9A")

NUVEM_PEQ = "M7.5 13.5h9.5a3.8 3.8 0 0 0 .4-7.6 5.3 5.3 0 0 0-10.1 1.3 3.2 3.2 0 0 0 .2 6.3z"

ICONES = {
    "sun": [("circle", (12, 12, 4.2), AMARELO, None, 0),
            ("path", "M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M18.7 5.3l-1.6 1.6M6.9 17.1l-1.6 1.6", None, AMARELO, 1.8)],
    "moon": [("path", "M15.5 3.5a8.5 8.5 0 1 0 5 13.6A7 7 0 0 1 15.5 3.5z", LUA, None, 0)],
    "cloud": [("path", "M7.5 18.5h9.5a4 4 0 0 0 .4-8 5.5 5.5 0 0 0-10.5 1.4 3.3 3.3 0 0 0 .6 6.6z", NUVEM, None, 0)],
    "sunCloud": [("circle", (8.5, 8.5, 3.6), AMARELO, None, 0),
                 ("path", "M9 19h8.5a3.6 3.6 0 0 0 .3-7.2 5 5 0 0 0-9.5 1.3A3 3 0 0 0 9 19z", "#E0E6EA", None, 0)],
    "fog": [("path", "M4 9h16M3 13h18M5 17h14", None, NEVOA, 2)],
    "drizzle": [("path", "M7.5 14.5h9.5a3.8 3.8 0 0 0 .4-7.6 5.3 5.3 0 0 0-10.1 1.3 3.2 3.2 0 0 0 .2 6.3z", NUVEM, None, 0),
                ("path", "M9 17.5l-.6 1.6M13 17.5l-.6 1.6M17 17.5l-.6 1.6", None, AZUL, 1.8)],
    "rain": [("path", NUVEM_PEQ, NUVEM_ESC, None, 0),
             ("path", "M8.5 16l-1.2 3.5M12.5 16l-1.2 3.5M16.5 16l-1.2 3.5", None, AZUL, 1.9)],
    "snow": [("path", NUVEM_PEQ, NUVEM, None, 0),
             ("circle", (8.5, 17.5, 1.1), "#FFFFFF", None, 0), ("circle", (12.5, 19, 1.1), "#FFFFFF", None, 0),
             ("circle", (16.5, 17.5, 1.1), "#FFFFFF", None, 0)],
    "storm": [("path", "M7.5 13h9.5a3.8 3.8 0 0 0 .4-7.6 5.3 5.3 0 0 0-10.1 1.3 3.2 3.2 0 0 0 .2 6.3z", NUVEM_TEMP, None, 0),
              ("path", "M12.8 13.5l-2.6 4h2.4l-1.4 4 4-5.2h-2.5l1.4-2.8z", AMARELO, None, 0)],
    "temp": [("path", "M10 4a2 2 0 0 1 4 0v9.5a4 4 0 1 1-4 0z", None, VERMELHO, 1.8)],
    "drop": [("path", "M12 3.5c2.8 3.6 5 6.4 5 9.4a5 5 0 0 1-10 0c0-3 2.2-5.8 5-9.4z", AZUL, None, 0)],
}


def circle_path(cx, cy, r):
    f = lambda v: ("%.3f" % v).rstrip("0").rstrip(".")
    return "M%s %sa%s %s 0 1 0 %s 0a%s %s 0 1 0 %s 0z" % (f(cx - r), f(cy), f(r), f(r), f(2 * r), f(r), f(r), f(-2 * r))


def svg_inner(items):
    out = []
    for kind, data, fill, stroke, width in items:
        attrs = 'fill="%s"' % (fill or "none")
        if stroke:
            attrs += ' stroke="%s" stroke-width="%s" stroke-linecap="round" stroke-linejoin="round"' % (stroke, width)
        if kind == "circle":
            out.append('<circle cx="%s" cy="%s" r="%s" %s/>' % (data[0], data[1], data[2], attrs))
        else:
            out.append('<path d="%s" %s/>' % (data, attrs))
    return "".join(out)


def vector_xml(items):
    paths = []
    for kind, data, fill, stroke, width in items:
        d = circle_path(*data) if kind == "circle" else data
        a = ['android:pathData="%s"' % d]
        a.append('android:fillColor="%s"' % (fill or "#00000000"))
        if stroke:
            a += ['android:strokeColor="%s"' % stroke, 'android:strokeWidth="%s"' % width,
                  'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
        paths.append("    <path " + "\n          ".join(a) + " />")
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- gerado por tools/icones_clima.py — não editar à mão -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="24dp" android:height="24dp"\n'
            '    android:viewportWidth="24" android:viewportHeight="24">\n'
            + "\n".join(paths) + "\n</vector>\n")


def main():
    root = pathlib.Path(__file__).resolve().parent.parent
    dr = root / "firetv" / "launcher" / "res" / "drawable"
    dr.mkdir(parents=True, exist_ok=True)
    for name, items in ICONES.items():
        fname = "w_" + re.sub(r"([A-Z])", lambda m: "_" + m.group(1).lower(), name) + ".xml"
        (dr / fname).write_text(vector_xml(items), encoding="utf-8")

    js = ["/* WEATHER_SVG: gerado por tools/icones_clima.py (mesmos desenhos do Fire TV) */",
          "var WEATHER_SVG = {"]
    js += ["  %s: '%s'," % (n, svg_inner(i)) for n, i in ICONES.items()]
    js[-1] = js[-1].rstrip(",")
    js += ["};", "/* /WEATHER_SVG */"]
    block = "\n".join(js)
    for app in ("webos", "samsung"):
        f = root / app / "app" / "app.js"
        s = f.read_text(encoding="utf-8")
        a, b = "/* WEATHER_SVG:", "/* /WEATHER_SVG */"
        if a in s:
            s = s[:s.index(a)] + block + s[s.index(b) + len(b):]
        else:
            s = s.replace("/* ================================================================ clima (Open-Meteo) */",
                          "/* ================================================================ clima (Open-Meteo) */\n\n" + block, 1)
        f.write_text(s, encoding="utf-8")
    print("ok:", len(ICONES), "ícones")


if __name__ == "__main__":
    main()
