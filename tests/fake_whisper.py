#!/usr/bin/env python3
"""Test-only stand-in for the openai-whisper command line. Takes the same arguments
(input --model M --output_format json --output_dir DIR [--language L] [--initial_prompt P] [--carry_initial_prompt True]),
answers --help like openai-whisper, and writes DIR/<name>.json
with a fixed transcript. A file whose name contains "fail" makes it exit with an error. Nothing is sent anywhere."""
import sys, os, json, time
args = sys.argv[1:]
if args[:1] == ["--help"]:
    # like openai-whisper 20250625: lists --carry_initial_prompt (FAKE_WHISPER_OLD=1 acts like an older version without it)
    print("usage: whisper [-h] [--model MODEL] [--initial_prompt INITIAL_PROMPT]"
          + ("" if os.environ.get("FAKE_WHISPER_OLD") == "1" else " [--carry_initial_prompt CARRY_INITIAL_PROMPT]") + " audio [audio ...]")
    sys.exit(0)
src = args[0]
opts = {args[i]: args[i + 1] for i in range(1, len(args) - 1, 2)}
out = opts.get("--output_dir", ".")
log = os.environ.get("FAKE_WHISPER_LOG", "/tmp/fake-whisper.log")
with open(log, "a") as f: f.write(json.dumps(sys.argv) + "\n")
time.sleep(float(os.environ.get("FAKE_WHISPER_SLEEP", "1")))
with open(src, "rb") as f: data = f.read()
if b"FAILME" in data:
    print("RuntimeError: Failed to load audio: ffmpeg error", file=sys.stderr); sys.exit(1)
assert opts.get("--output_format") == "json", opts
segs = [
    (0.0, 6.5, " Hi, thanks for joining. We need help with our GST registration for the new Pune office."),
    (6.5, 14.2, " We also want monthly GST returns filed from next month."),
    (14.2, 22.0, " Can you send us the list of documents? We have the PAN card and the rent agreement ready."),
    (22.0, 30.8, " The registration must be done before 31 January."),
    (30.8, 41.0, " I'm not sure yet if the Bangalore office needs a separate registration."),
    (61.0, 70.0, " <script>alert(1)</script> Also please check our TDS filings."),
]
base = os.path.splitext(os.path.basename(src))[0]
with open(os.path.join(out, base + ".json"), "w") as f:
    json.dump({"text": "".join(s[2] for s in segs), "language": "en",
               "segments": [{"id": i, "start": a, "end": b, "text": t} for i, (a, b, t) in enumerate(segs)]}, f)
print("Detected language: English")
