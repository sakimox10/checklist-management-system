#!/usr/bin/env python3
"""Test-only stand-in for Ollama on localhost. GET /api/tags lists one model; POST /api/chat answers with a fixed
requirements draft in the JSON shape the app asks for, and saves each request to a file so tests can check it.
Usage: python3 tests/fake_ollama.py <port> <logfile>"""
import sys, json
from http.server import BaseHTTPRequestHandler, HTTPServer
port, logfile = int(sys.argv[1]), sys.argv[2]
MODEL = "llama3.1:8b"

class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def send(self, code, obj):
        b = json.dumps(obj).encode()
        self.send_response(code); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(b)))
        self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        if self.path == "/api/tags": self.send(200, {"models": [{"name": MODEL}]})
        else: self.send(404, {"error": "not found"})
    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0)); req = json.loads(self.rfile.read(n))
        with open(logfile, "a") as f: f.write(json.dumps(req) + "\n")
        if self.path != "/api/chat": return self.send(404, {"error": "not found"})
        if req.get("model") != MODEL: return self.send(404, {"error": "model not found"})
        user = req["messages"][-1]["content"]
        if "TDS" in user and "[01:01]" not in user: return self.send(500, {"error": "transcript lines missing times"})
        draft = {
            "summary": "The client needs GST registration for its new Pune office and monthly GST returns.",
            "requirements": [{"text": "Register the Pune office for GST", "time": "00:00"},
                             {"text": "File monthly GST returns from next month", "time": "0:06"},
                             {"text": "Check the TDS filings", "time": "01:01"}],
            "documents": [{"text": "PAN card", "time": "00:14"}, {"text": "Rent agreement for the Pune office", "time": "14.2"}],
            "dates": [{"text": "GST registration done before 31 January", "time": "00:22"}],
            "questions": [{"text": "Does the Bangalore office need its own registration?", "time": "nonsense"}],
        }
        self.send(200, {"model": MODEL, "message": {"role": "assistant", "content": json.dumps(draft)}, "done": True})

HTTPServer(("127.0.0.1", port), H).serve_forever()
