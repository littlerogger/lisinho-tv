"""Ícones do Lisinho (clima e interface): uma definição só, gerando
   - os desenhos vetoriais do Fire TV (firetv/launcher/res/drawable/w_*.xml e i_*.xml)
   - os blocos WEATHER_SVG e UI_SVG usados pela LG (webos/app/app.js) e, se existir, pela Samsung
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

# Ícones da interface: "C" vira a cor do texto (currentColor na LG; branco no Fire TV, que pinta por cima).
C = "C"
def _t(d, w=2.1):
    return ("path", d, None, C, w)
INTERFACE = {
    "play": [("path", "M6.5 3.8v16.4a.8.8 0 0 0 1.2.7l13-8.2a.8.8 0 0 0 0-1.4l-13-8.2a.8.8 0 0 0-1.2.7z", C, None, 0)],
    "plus": [_t("M12 4.5v15M4.5 12h15", 2.6)],
    "check": [_t("M4.5 12.8l5 5L19.8 7", 2.6)],
    "star": [("path", "M12 2.5l2.9 6.1 6.6.9-4.8 4.6 1.2 6.6L12 17.5l-5.9 3.2 1.2-6.6L2.5 9.5l6.6-.9z", C, None, 0)],
    "info": [("circle", (12, 12, 9), None, C, 2.1), _t("M12 11v5.6M12 7.4v.1", 2.4)],
    "back": [_t("M10.5 5.5L4 12l6.5 6.5M4.5 12H20", 2.3)],
    "gear": [("circle", (9, 7.5, 2.6), None, C, 2), ("circle", (15, 16.5, 2.6), None, C, 2), _t("M3 7.5h3.4M11.6 7.5h9.4M3 16.5h9.4M17.6 16.5h3.4", 2)],
    "refresh": [_t("M20 12a8 8 0 1 1-2.6-5.9M20 3.5v4.2h-4.2", 2.2)],
    "tv": [_t("M3.5 6.5h17v11h-17zM8.5 21h7", 2.1)],
    "home": [_t("M3.5 11.5L12 4l8.5 7.5M6 10v9.5h12V10", 2.2)],
    "rows": [_t("M4 6.5h16M4 12h16M4 17.5h10", 2.4)],
    "grid": [_t("M4.5 4.5h5.5v5.5H4.5zM14 4.5h5.5v5.5H14zM4.5 14h5.5v5.5H4.5zM14 14h5.5v5.5H14z", 2)],
    "ball": [("circle", (12, 12, 9), None, C, 2), _t("M12 7.6l4 2.9-1.5 4.7h-5L8 10.5zM12 7.6V3.2M16 10.5l4.3-1.4M14.5 15.2l2.7 3.8M9.5 15.2l-2.7 3.8M8 10.5L3.7 9.1", 1.6)],
    "basket": [("circle", (12, 12, 9), None, C, 2), _t("M3 12h18M12 3v18M5.8 5.6c3.4 3.6 3.4 9.2 0 12.8M18.2 5.6c-3.4 3.6-3.4 9.2 0 12.8", 1.6)],
    "news": [_t("M4 5h13v14H5.5A1.5 1.5 0 0 1 4 17.5zM17 9h3v8.5a1.5 1.5 0 0 1-3 0M7.5 9h6M7.5 12.5h6M7.5 16h3.5", 1.9)],
    "pin": [("path", "M12 2.5a7 7 0 0 0-7 7c0 5 7 12 7 12s7-7 7-12a7 7 0 0 0-7-7zm0 9.6a2.6 2.6 0 1 1 0-5.2 2.6 2.6 0 0 1 0 5.2z", C, None, 0)],
    "moonui": [("path", "M15.5 3.5a8.5 8.5 0 1 0 5 13.6A7 7 0 0 1 15.5 3.5z", C, None, 0)],
    "bolt": [("path", "M13.5 2.5L5 13.5h6l-1.5 8L19 10h-6.2z", C, None, 0)],
    "eye": [_t("M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z", 2), ("circle", (12, 12, 2.8), None, C, 2)],
    "right": [_t("M9 5l7 7-7 7", 2.6)],
    "wind": [_t("M3 9h11a2.8 2.8 0 1 0-2.8-2.8M3 13.5h15a2.8 2.8 0 1 1-2.8 2.8M3 18h7", 2)],
    "sunrise": [_t("M3 19h18M6.5 15.5a5.5 5.5 0 0 1 11 0M12 3v4.5M9.3 5.6L12 3l2.7 2.6M4 11l1.6 1M20 11l-1.6 1", 2)],
    "sunset": [_t("M3 19h18M6.5 15.5a5.5 5.5 0 0 1 11 0M12 3v4.5M9.3 5L12 7.6 14.7 5M4 11l1.6 1M20 11l-1.6 1", 2)],
    "goal": [("circle", (12, 12, 7), C, None, 0)],
}


def circle_path(cx, cy, r):
    f = lambda v: ("%.3f" % v).rstrip("0").rstrip(".")
    return "M%s %sa%s %s 0 1 0 %s 0a%s %s 0 1 0 %s 0z" % (f(cx - r), f(cy), f(r), f(r), f(2 * r), f(r), f(r), f(-2 * r))


def cor(v, js):
    return ("currentColor" if js else "#FFFFFF") if v == C else v


def svg_inner(items):
    items = [(k, d, cor(f, True), cor(st, True), w) for k, d, f, st, w in items]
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
    items = [(k, d, cor(f, False), cor(st, False), w) for k, d, f, st, w in items]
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

    for name, items in INTERFACE.items():
        (dr / ("i_" + name + ".xml")).write_text(vector_xml(items), encoding="utf-8")

    for app in ("webos", "samsung"):
        f = root / app / "app" / "app.js"
        if not f.exists():
            continue
        t = f.read_text(encoding="utf-8")
        for var, icons in (("WEATHER_SVG", ICONES), ("UI_SVG", INTERFACE)):
            a, b = "/* %s:" % var, "/* /%s */" % var
            if a not in t:
                continue
            js = ["/* %s: gerado por tools/icones_clima.py (mesmos desenhos do Fire TV) */" % var, "var %s = {" % var]
            js += ["  %s: '%s'," % (n, svg_inner(i)) for n, i in icons.items()]
            js[-1] = js[-1].rstrip(",")
            js += ["};", b]
            t = t[:t.index(a)] + "\n".join(js) + t[t.index(b) + len(b):]
        f.write_text(t, encoding="utf-8", newline="\n")
    print("ok:", len(ICONES) + len(INTERFACE), "ícones")


if __name__ == "__main__":
    main()
