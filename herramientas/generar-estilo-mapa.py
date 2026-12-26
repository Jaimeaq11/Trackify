"""Genera el estilo del mapa (claro y oscuro) para la app y la web: python herramientas/generar-estilo-mapa.py

Es el mismo archivo en los dos sitios; los colores y lo que se dibuja se cambian aquí, nunca en los JSON.
Datos de OpenFreeMap (OpenStreetMap con el esquema de OpenMapTiles), sin clave. Para cambiar de proveedor: DATOS y LETRAS.
"""
import json
from pathlib import Path

DATOS = "https://tiles.openfreemap.org/planet"
LETRAS = "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf"
# Donde se guarda (los de la app van en la APK)
RAIZ = Path(__file__).resolve().parent.parent
DESTINOS = [
    RAIZ / "AndroidStudio/app/src/main/assets/mapa",
    RAIZ / "TrackifyBackend/src/main/resources/static/js/estilo-mapa",
]

COLORES = {
    "claro": dict(fondo="#F6F6F5", bosque="#E8ECE6", agua="#CFDCE3", pueblo="#EEEEEC", edificio="#E2E2E0",
                  via1="#8B9196", via2="#A0A5A9", via3="#B9BDC0", via4="#D5D7D8", tren="#D0D0CE", limite="#C4C4C2",
                  texto="#333638", texto2="#666A6D", halo="#FFFFFF"),
    "oscuro": dict(fondo="#141618", bosque="#191F1C", agua="#23404F", pueblo="#1B1E20", edificio="#24282B",
                   via1="#A6ACB2", via2="#92989E", via3="#7B8187", via4="#4D5358", tren="#33373A", limite="#44494D",
                   texto="#D0D3D5", texto2="#9A9EA2", halo="#141618"),
}

NOMBRE = ["coalesce", ["get", "name:es"], ["get", "name"]]


def ancho(z8, z12, z16):
    return ["interpolate", ["exponential", 1.4], ["zoom"], 8, z8, 12, z12, 16, z16]


def clase(*valores):
    return ["in", ["get", "class"], ["literal", list(valores)]]


def relleno(id, capa, color, filtro=None, desde=0):
    return _capa(id, "fill", capa, {"fill-color": color}, filtro=filtro, desde=desde)


def linea(id, capa, color, grosor, filtro=None, desde=0, **pintura):
    return _capa(id, "line", capa, {"line-color": color, "line-width": grosor, **pintura},
                 {"line-cap": "round", "line-join": "round"}, filtro, desde)


def texto(id, capa, contenido, tam, color, halo, filtro=None, desde=0, hasta=None, negrita=False, **forma):
    letra = "Noto Sans Bold" if negrita else "Noto Sans Regular"
    capa = _capa(id, "symbol", capa,
                 {"text-color": color, "text-halo-color": halo, "text-halo-width": 1.5},
                 {"text-field": contenido, "text-font": [letra], "text-size": tam, "text-max-width": 8, **forma},
                 filtro, desde)
    if hasta:
        capa["maxzoom"] = hasta
    return capa


def _capa(id, tipo, capa, pintura, forma=None, filtro=None, desde=0):
    r = {"id": id, "type": tipo, "source": "mapa", "source-layer": capa}
    if desde:
        r["minzoom"] = desde
    if filtro:
        r["filter"] = filtro
    if forma:
        r["layout"] = forma
    r["paint"] = pintura
    return r


def capas(c):
    lugares = {"symbol-sort-key": ["coalesce", ["get", "rank"], 99]}
    en_via = {"symbol-placement": "line"}
    return [
        {"id": "fondo", "type": "background", "paint": {"background-color": c["fondo"]}},
        relleno("pueblo", "landuse", c["pueblo"], clase("residential", "suburb", "neighbourhood"), 9),
        relleno("bosque", "landcover", c["bosque"], clase("wood")),
        relleno("agua", "water", c["agua"]),
        linea("rio", "waterway", c["agua"], ancho(.6, 1.2, 3), clase("river", "canal"), 8),
        relleno("edificio", "building", c["edificio"], desde=14),
        linea("limite", "boundary", c["limite"], 1, ["all", ["<=", ["get", "admin_level"], 4], ["!=", ["get", "maritime"], 1]],
              **{"line-dasharray": [3, 2]}),
        linea("tren", "transportation", c["tren"], ancho(.4, .8, 2), clase("rail"), 11),
        # Las carreteras, que son lo que importa: de menos a más, para que las grandes queden encima
        linea("camino", "transportation", c["via4"], ancho(.3, .6, 2), clase("track", "path"), 14),
        linea("calle", "transportation", c["via4"], ancho(.4, .9, 7), clase("minor", "service"), 12),
        linea("carretera-local", "transportation", c["via3"], ancho(.8, 1.8, 9), clase("tertiary"), 8),
        linea("carretera", "transportation", c["via2"], ancho(1.1, 2.4, 11), clase("secondary"), 7),
        linea("carretera-principal", "transportation", c["via1"], ancho(1.4, 2.8, 12), clase("primary"), 6),
        linea("autovia", "transportation", c["via1"], ancho(1.8, 4, 15), clase("trunk", "motorway"), 4),
        texto("nombre-calle", "transportation_name", NOMBRE, 11, c["texto2"], c["halo"],
              clase("minor", "service", "tertiary"), 15, **en_via),
        # A-4132, N-340…: siempre en horizontal; sin tope de giro, que si no en las de curvas no sale ninguno
        texto("nombre-carretera", "transportation_name", ["get", "ref"], 11, c["texto2"], c["halo"],
              ["all", ["has", "ref"], clase("motorway", "trunk", "primary", "secondary", "tertiary")], 10, negrita=True,
              **en_via, **{"text-rotation-alignment": "viewport", "text-pitch-alignment": "viewport", "symbol-spacing": 260,
                             "text-max-angle": 180}),
        texto("aldea", "place", NOMBRE, 11, c["texto2"], c["halo"],
              clase("hamlet", "suburb", "neighbourhood", "isolated_dwelling"), 13, **lugares),
        texto("villa", "place", NOMBRE, ["interpolate", ["linear"], ["zoom"], 9, 11, 14, 15], c["texto"], c["halo"],
              clase("village"), 9, **lugares),
        texto("ciudad-pequena", "place", NOMBRE, ["interpolate", ["linear"], ["zoom"], 7, 11, 14, 18], c["texto"], c["halo"],
              clase("town"), 7, negrita=True, **lugares),
        texto("ciudad", "place", NOMBRE, ["interpolate", ["linear"], ["zoom"], 4, 11, 12, 20], c["texto"], c["halo"],
              clase("city"), 4, negrita=True, **lugares),
        texto("pais", "place", NOMBRE, 13, c["texto2"], c["halo"], clase("country"), hasta=6, negrita=True, **lugares),
    ]


for tema, colores in COLORES.items():
    estilo = {
        "version": 8,
        "name": f"Trackify {tema}",
        "glyphs": LETRAS,
        "sources": {"mapa": {"type": "vector", "url": DATOS}},
        "layers": capas(colores),
    }
    for destino in DESTINOS:
        destino.mkdir(parents=True, exist_ok=True)
        (destino / f"{tema}.json").write_text(json.dumps(estilo, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
