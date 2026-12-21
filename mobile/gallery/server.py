"""Preset gallery mock: the backoffice starters (standalone and sticky) on a demo product, v5 and v4 routes."""
import copy, json, os, time, urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("PORT", "8789"))
# Its files beside it, wherever it is started from
os.chdir(os.path.dirname(os.path.abspath(__file__)))
# A demo product: Ekoo's own demo review (Johann, its co-founder), as the Ekoo homepage plays it
REAL = json.load(open("demo-product.json"))
STARTERS = json.load(open("starters.json"))
HOOK = ("L'avis de notre expert", "Johann, cofondateur")


def product(name, base="http://localhost:8789"):
    """p-<starter> (in page) or s-<starter> (sticky bubble), [+nophoto][+hook: fill empty hook texts][+open: alwaysOpen]"""
    head, _, rest = name.partition("+")
    flags = set(rest.split("+")) if rest else set()
    kind, _, starter = head.partition("-")
    key = {"p": "standalone", "s": "sticky"}.get(kind)
    if key is None or starter not in STARTERS[key]:
        return None
    data = copy.deepcopy(REAL)
    cfg = copy.deepcopy(STARTERS[key][starter])
    review = data["reviews"][0]
    # Johann's photo; +thomas: a generated face (this-person-does-not-exist.com) and a longer name, for the layouts
    if "nophoto" in flags:
        review["user"]["image_url"] = ""
    elif "thomas" in flags:
        review["user"].update(image_url=f"{base}/thomas.jpg", firstname="Thomas", lastname="Martin")
    else:
        review["user"]["image_url"] = f"{base}/johann.png"
    # No stars: a feature on its way out (Vincent, 2026-12-18)
    review["rating"] = 0
    a = cfg.setdefault("appearances", {})
    if "hook" in flags:
        if not a.get("closedStateMainText"):
            a["closedStateMainText"] = HOOK[0]
        if not a.get("closedStateSecondaryText"):
            a["closedStateSecondaryText"] = HOOK[1]
    for flag in flags:
        # Test overrides: pulse-<position>, dens-<density>, surf-<transition>, icon-<icon>, act-<layout>, short
        # act-<before|after|none|stacked>: where the options go (a trial, not in the backoffice yet)
        for prefix, field in (("pulse-", "pulsePosition"), ("dens-", "pulseDensity"), ("surf-", "surfaceTransition"), ("icon-", "buttonIcon"), ("act-", "actionsLayout")):
            if flag.startswith(prefix):
                a[field] = flag[len(prefix):]
        # da-vert*: a green look with hook texts, on any starter
        if flag.startswith("da-vert"):
            for k, v in VERT.get(flag, {}).items():
                cfg.setdefault(k, {}).update(v)
        # mw-<px> or mw-fill: the phone width; sc-<factor>: the scale
        if flag.startswith("mw-"):
            value = flag[3:]
            cfg.setdefault("vars", {})["mobileWidth"] = "100%" if value == "fill" else value + "px"
        if flag.startswith("sc-"):
            cfg.setdefault("vars", {})["scale"] = flag[3:]
        if flag == "short":
            cfg.setdefault("behavior", {})["animationDuration"] = "short"
    if "open" in flags:
        cfg.setdefault("behavior", {})["alwaysOpen"] = True
    data["config"] = {key: cfg}
    review["audio_url"] = f"{base}/audio.mp3"
    return data


GREEN = "#0F7B6C"
VERT_BASE = {
    "appearances": {"design": "flat", "buttonIcon": "headset", "track": "wave", "pulsePosition": "outside", "pulseDensity": "light",
                    "closedStateMainText": "À écouter", "closedStateSecondaryText": "Les secrets du produit !",
                    "showBars": True, "showDuration": True, "showSpeed": True, "toolbarShadow": True, "showImage": True,
                    "avatarLayout": "overlap", "avatarVisibility": "open", "playerLayout": "stacked", "surfaceTransition": "fade"},
    "behavior": {"showTranscript": True},
    "theme": {"playerShadow": True, "starsColor": "#FECC4B"},
    "vars": {"accent": GREEN, "openAccent": GREEN, "pulseColor": GREEN, "surface": "#ffffff", "openSurface": "#ffffff",
             "border": "#e6e6e6", "borderWidth": "1px", "borderRadius": "", "button": GREEN, "openButton": GREEN, "icon": "#ffffff",
             "openIcon": "#ffffff", "buttonBorderWidth": "0px", "buttonBorderRadius": "", "buttonSize": "52px",
             "hookColor": "#1a1a1a", "hookSize": "15px", "hookWeight": 700, "subColor": "#4d4d4d", "subSize": "13px", "subWeight": 400,
             "openMainColor": "#1a1a1a", "openMainSize": "14px", "openMainWeight": 700, "openSubColor": "#4d4d4d",
             "openSubSize": "12px", "openSubWeight": 400, "avatarCutoutWidth": "2px",
             "toolbarSurface": "#ffffff", "toolbarBorder": "#e6e6e6", "toolbarBorderWidth": "1px", "toolbarIcon": "#1a1a1a"},
}
def _vert(**over):
    out = copy.deepcopy(VERT_BASE)
    for k, v in over.items():
        out.setdefault(k, {}).update(v)
    return out
VERT = {
    # The round pill, the green button with its photo beside it
    "da-vert": _vert(),
    # A dark 1.5px outline, 12 corners, a squarer button
    "da-vert2": _vert(vars={"borderRadius": "14px", "border": "#1a1a1a", "borderWidth": "1.5px", "buttonBorderRadius": "10px",
                                "buttonSize": "48px", "toolbarBorder": "#1a1a1a", "toolbarBorderWidth": "1.5px"},
                          appearances={"pulsePosition": "none", "avatarLayout": "end", "avatarVisibility": "always"}),
    # The round pill, its photo at the end, always shown (for the options' layouts)
    "da-vert-bout": _vert(appearances={"pulsePosition": "none", "avatarLayout": "end", "avatarVisibility": "always"}),
    # The round pill, its photo at the start, set into the button and always shown (for the options' layouts)
    "da-vert-gauche": _vert(appearances={"pulsePosition": "none", "avatarLayout": "overlap", "avatarVisibility": "always"}),
    # Green all over: a green pill, white text, a white button
    "da-vert3": _vert(vars={"surface": GREEN, "openSurface": GREEN, "border": GREEN, "button": "#ffffff", "openButton": "#ffffff",
                                "icon": GREEN, "openIcon": GREEN, "accent": "#ffffff", "openAccent": "#ffffff", "pulseColor": "#ffffff",
                                "hookColor": "#ffffff", "subColor": "#d9f0e3", "openMainColor": "#ffffff", "openSubColor": "#d9f0e3",
                                "toolbarSurface": GREEN, "toolbarBorder": GREEN, "toolbarIcon": "#ffffff"},
                          appearances={"pulsePosition": "inside"}),
    # The compact island in green
    "da-vert4": _vert(appearances={"playerLayout": "compact", "pulsePosition": "none"}),
    # Ligne: a thin progress line, the play icon, the player on one line, no pulse
    "da-vert-ligne": _vert(appearances={"track": "line", "buttonIcon": "play", "playerLayout": "inline",
                                            "pulsePosition": "none", "avatarLayout": "inline"}),
    # Doux: a pale green pill without border, a halo round the button, the waves icon
    "da-vert-doux": _vert(vars={"surface": "#EAF6EF", "openSurface": "#EAF6EF", "border": "#EAF6EF", "borderWidth": "0px",
                                    "toolbarSurface": "#EAF6EF", "toolbarBorder": "#EAF6EF", "toolbarBorderWidth": "0px"},
                              theme={"playerShadow": False},
                              appearances={"pulsePosition": "halo", "buttonIcon": "waves", "toolbarShadow": False}),
    # Nuit: a dark pill, the green button, light text
    "da-vert-nuit": _vert(vars={"surface": "#16201B", "openSurface": "#16201B", "border": "#16201B",
                                    "hookColor": "#ffffff", "subColor": "#A9C4B5", "openMainColor": "#ffffff", "openSubColor": "#A9C4B5",
                                    "accent": "#34C27A", "openAccent": "#34C27A", "pulseColor": "#34C27A",
                                    "toolbarSurface": "#16201B", "toolbarBorder": "#16201B", "toolbarIcon": "#ffffff"},
                              appearances={"pulsePosition": "inside"}),
    # Inversé: the button at the end, the photo at the start, a sweep as it opens
    "da-vert-inverse": _vert(appearances={"direction": "reverse", "surfaceTransition": "sweep", "pulsePosition": "none"}),
    # Épuré: no border nor shadow, a heartbeat, a squarer pill, a wipe as it opens
    "da-vert-epure": _vert(vars={"border": "#ffffff", "borderWidth": "0px", "borderRadius": "18px", "buttonBorderRadius": "14px",
                                     "buttonSize": "46px", "toolbarBorderWidth": "0px"},
                               theme={"playerShadow": False},
                               appearances={"pulsePosition": "heartbeat", "pulseDensity": "light", "surfaceTransition": "wipe-up"}),
}


# Widget 4.0.0 variants of the demo product's config
V4 = {
    "reel": {},
    "grand": {"position": {"scale": 1}},
    "ouvert": {"behavior": {"alwaysOpen": True}},
    "blanc": {"theme": {"backgroundInside": "#ffffff", "backgroundOutside": GREEN, "iconColor": GREEN,
                        "borderColor": GREEN, "borderWidth": "2px"}},
    "inverse": {"behavior": {"direction": "reverse"}},
    "photo": {"behavior": {"showImage": True}},
    "sansphoto": {"behavior": {"showImage": False}},
    "court": {"behavior": {"animationDuration": "short"}, "position": {"scale": 0.8}},
}


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print("REQ", time.strftime("%H:%M:%S"), fmt % args, flush=True)

    def _send(self, body, kind, status=200):
        self.send_response(status)
        self.send_header("content-type", kind)
        self.send_header("content-length", str(len(body)))
        self.send_header("accept-ranges", "bytes")
        self.send_header("access-control-allow-origin", "*")
        self.send_header("access-control-allow-headers", "*")
        self.end_headers()
        self.wfile.write(body)

    def _base(self):
        """The server as the device reached it (localhost through `adb reverse`, the Mac's address over Wi-Fi)"""
        return "http://" + (self.headers.get("host") or f"localhost:{PORT}")

    def do_OPTIONS(self):
        self._send(b"", "text/plain", 204)

    def do_GET(self):
        path = self.path.split("?")[0]
        static = {"/": ("gallery.html", "text/html; charset=utf-8"),
                  "/widget-5.0.0.js": ("widget-5.0.0.js", "application/javascript"),
                  "/avatar.png": ("avatar.png", "image/png"),
                  "/johann.png": ("johann.png", "image/png"),
                  "/thomas.jpg": ("thomas.jpg", "image/jpeg"),
                  "/audio.mp3": ("audio.mp3", "audio/mpeg"),
                  "/presets.json": ("presets.json", "application/json")}
        if path in static and os.path.exists(static[path][0]):
            name, kind = static[path]
            body = open(name, "rb").read()
            # Byte ranges, like a CDN: AVPlayer reads and seeks an mp3 over HTTP by ranges
            asked = self.headers.get("range", "")
            if asked.startswith("bytes="):
                start, _, end = asked[6:].partition("-")
                first = int(start) if start else max(0, len(body) - int(end))
                last = min(int(end), len(body) - 1) if start and end else len(body) - 1
                part = body[first:last + 1]
                self.send_response(206)
                self.send_header("content-type", kind)
                self.send_header("content-length", str(len(part)))
                self.send_header("content-range", f"bytes {first}-{last}/{len(body)}")
                self.send_header("accept-ranges", "bytes")
                self.send_header("access-control-allow-origin", "*")
                self.end_headers()
                self.wfile.write(part)
                return
            return self._send(body, kind)
        parts = path.strip("/").split("/")
        if len(parts) == 6 and parts[:3] == ["ws", "v5", "websites"] and parts[4] == "products":
            data = product(urllib.parse.unquote(parts[5]), self._base())
            if data is None:
                data = {"type": "ERR_DB_MISSING", "message": "error-message-not-found"}
            return self._send(json.dumps(data).encode(), "application/json")
        # v4 route: the same product, with its v4 standalone config
        if len(parts) == 5 and parts[:2] == ["ws", "websites"] and parts[3] == "products":
            data = product(urllib.parse.unquote(parts[4]), self._base())
            if data is None:
                data = {"type": "ERR_DB_MISSING", "message": "error-message-not-found"}
            else:
                data["config"] = copy.deepcopy(REAL["config"])
                # `+v4-<variant>`: that config, changed
                flags = urllib.parse.unquote(parts[4]).split("+")[1:]
                for flag in flags:
                    if flag.startswith("v4-") and flag[3:] in V4:
                        standalone = data["config"]["standalone"]
                        for section, values in V4[flag[3:]].items():
                            standalone.setdefault(section, {}).update(values)
            return self._send(json.dumps(data).encode(), "application/json")
            return self._send(json.dumps(data).encode(), "application/json")
        self._send(json.dumps({"error": "not found"}).encode(), "application/json", 404)

    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("content-length", 0)))
        # STATS_LOG=file: the stats received, one per line; while "file.down" exists, they are refused (503)
        log = os.environ.get("STATS_LOG")
        if log and os.path.exists(log + ".down"):
            return self._send(b'{"type":"ERR_DB_WRITE"}', "application/json", 503)
        if log:
            with open(log, "a") as out:
                out.write(body.decode() + "\n")
        self._send(b'{"ok":true}', "application/json")


# HOST=0.0.0.0: reached from the local network too (a phone on the same Wi-Fi, without the cable)
ThreadingHTTPServer((os.environ.get("HOST", "127.0.0.1"), PORT), Handler).serve_forever()
