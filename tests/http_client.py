"""Tiny HTTP test client for the Checklist Management System (standard library only).
Keeps cookies per role session and reads the CSRF token from each page it loads."""
import http.cookiejar, re, urllib.parse, urllib.request, os

BASE = os.environ.get("APP_URL", "http://localhost:8080/checklist-management-system")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k):
        return None


class Session:
    def __init__(self):
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar), NoRedirect)
        self.csrf = None

    def _open(self, req):
        try:
            r = self.opener.open(req, timeout=20)
            body = r.read().decode("utf-8", "replace")
            return r.status, r.headers, body
        except urllib.error.HTTPError as e:
            body = e.read().decode("utf-8", "replace") if e.fp else ""
            return e.code, e.headers, body

    def get(self, path, follow=True):
        status, headers, body = self._open(urllib.request.Request(BASE + path))
        hops = 0
        while follow and status in (301, 302, 303) and hops < 5:
            loc = headers.get("Location")
            url = loc if loc.startswith("http") else "http://localhost:8080" + loc
            status, headers, body = self._open(urllib.request.Request(url))
            hops += 1
        m = re.search(r'name="_csrf" value="([^"]+)"', body)
        if m:
            self.csrf = m.group(1)
        return status, headers, body

    def post(self, path, data=None, csrf=True, follow=True, raw=None, content_type=None):
        if raw is None:
            data = dict(data or {})
            if csrf and "_csrf" not in data:
                data["_csrf"] = self.csrf or ""
            payload = urllib.parse.urlencode(data, doseq=True).encode()
            ctype = "application/x-www-form-urlencoded"
        else:
            payload, ctype = raw, content_type
        req = urllib.request.Request(BASE + path, data=payload, headers={"Content-Type": ctype})
        status, headers, body = self._open(req)
        loc = headers.get("Location") if headers else None
        if follow and status in (301, 302, 303):
            s2, h2, b2 = self.get(loc.replace("http://localhost:8080", "").replace("/checklist-management-system", "", 1), follow=True)
            return status, loc, b2
        return status, loc, body

    def login(self, email, password):
        self.get("/login")
        status, loc, body = self.post("/login", {"email": email, "password": password}, follow=False)
        return status, loc


def flash(body):
    m = re.search(r'class="alert alert-(\w+)"><span>(.*?)</span>', body, re.S)
    return (m.group(1), m.group(2).strip()) if m else (None, None)


def upload(session, path, filename, content, fields=None):
    """Posts a multipart form with one file field named 'file' plus the CSRF token."""
    import uuid, html as _html
    b = "----cms" + uuid.uuid4().hex
    f = dict(fields or {}); f["_csrf"] = session.csrf
    parts = [("--%s\r\nContent-Disposition: form-data; name=\"%s\"\r\n\r\n%s\r\n" % (b, k, v)).encode() for k, v in f.items()]
    parts.append(("--%s\r\nContent-Disposition: form-data; name=\"file\"; filename=\"%s\"\r\nContent-Type: application/octet-stream\r\n\r\n" % (b, filename)).encode() + content + b"\r\n")
    parts.append(("--%s--\r\n" % b).encode())
    st, loc, body = session.post(path, raw=b"".join(parts), content_type="multipart/form-data; boundary=" + b)
    return st, loc, _html.unescape(body)
