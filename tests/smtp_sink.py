"""Test-only SMTP server: accepts mail on localhost and saves each message as a file. Sends nothing anywhere.
Usage: python3 tests/smtp_sink.py <port> <folder>   (needs: pip install aiosmtpd)"""
import sys, os, time, itertools
from aiosmtpd.controller import Controller

port, folder = int(sys.argv[1]), sys.argv[2]
os.makedirs(folder, exist_ok=True)
counter = itertools.count(1)

class Saver:
    async def handle_DATA(self, server, session, envelope):
        n = next(counter)
        with open(os.path.join(folder, "%03d.eml" % n), "wb") as f:
            f.write(b"X-Envelope-To: " + ",".join(envelope.rcpt_tos).encode() + b"\r\n" + envelope.content)
        return "250 OK"

c = Controller(Saver(), hostname="127.0.0.1", port=port)
c.start()
print("SMTP sink on", port, flush=True)
try:
    while True: time.sleep(3600)
finally:
    c.stop()
