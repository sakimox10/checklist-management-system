#!/usr/bin/env python3
"""Test-only stand-in for MLX Whisper's mlx_whisper command (pipx install mlx-whisper). Takes the same arguments
(input --model REPO --output-format json --output-dir DIR --verbose False [--language L] [--initial-prompt P])
and writes DIR/<name>.json in the same shape as openai-whisper. Like the real one, when it can't transcribe
(here: the file holds MLXFAIL) it prints "Skipping ..." and still exits 0 without writing a file. Nothing is sent anywhere."""
import sys, os, json
args = sys.argv[1:]
src = args[0]
opts = {args[i]: args[i + 1] for i in range(1, len(args) - 1, 2)}
log = os.environ.get("FAKE_WHISPER_LOG", "/tmp/fake-whisper.log")
with open(log, "a") as f: f.write(json.dumps(["MLX"] + sys.argv) + "\n")
assert opts.get("--output-format") == "json", opts
with open(src, "rb") as f: data = f.read()
if b"MLXFAIL" in data:
    print("Skipping %s due to RepositoryNotFoundError: model not found" % src); sys.exit(0)
segs = [(0.0, 5.0, " Please collect the PAN card and GSTIN for the new branch."),
        (5.0, 11.0, " Income tax returns are due this quarter.")]
base = os.path.splitext(os.path.basename(src))[0]
with open(os.path.join(opts.get("--output-dir", "."), base + ".json"), "w") as f:
    json.dump({"text": "".join(s[2] for s in segs), "language": "en",
               "segments": [{"id": i, "start": a, "end": b, "text": t} for i, (a, b, t) in enumerate(segs)]}, f)
