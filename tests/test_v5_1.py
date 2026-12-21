"""v5.1 (2026-12-21) checks: Whisper hint words (WHISPER_HINTS, passed as Whisper's initial prompt) and the faster
MLX Whisper option for Apple chips (WHISPER_ENGINE=mlx, falling back to the normal whisper).
Whisper, MLX Whisper and Ollama are replaced by tests/fake_whisper.py, tests/fake_mlx_whisper.py and tests/fake_ollama.py.
Run against a TEST database only (it changes data), after tests/reset_test_db.sh. This script redeploys Tomcat itself."""
import os, re, sys, subprocess, time, html, json
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session, upload

HERE = os.path.dirname(os.path.abspath(__file__))
OLLAMA_LOG = "/tmp/fake-ollama-v51.log"
WHISPER_LOG = "/tmp/fake-whisper.log"
FAKE = os.path.join(HERE, "fake_whisper.py")
FAKE_MLX = os.path.join(HERE, "fake_mlx_whisper.py")
TODAY = time.strftime("%Y-%m-%d")
AUDIO = bytes(range(256)) * 400
results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:400]))
def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()
BASE_ENV = {"SMTP_HOST": "", "SMTP_FROM": "", "AI_ENABLED": "", "OLLAMA_URL": "http://127.0.0.1:11436", "OLLAMA_MODEL": "llama3.1:8b",
            "WHISPER_COMMAND": FAKE, "WHISPER_MODEL": "", "WHISPER_HINTS": "", "WHISPER_ENGINE": "", "WHISPER_MLX_COMMAND": "",
            "WHISPER_MLX_MODEL": "", "FAKE_WHISPER_OLD": "", "FAKE_WHISPER_SLEEP": "0.2"}
def deploy(env):
    e = dict(os.environ); e.update(BASE_ENV); e.update(env)
    for k in [k for k, v in e.items() if v == "" and k.startswith(("WHISPER_", "FAKE_"))]: del e[k]
    out = subprocess.run(["bash", os.path.join(HERE, "deploy.sh")], env=e, capture_output=True, text=True).stdout
    assert "200" in out, out
    s = Session(); s.login("manager@checklist.local", "Manager@123"); return s
def text(body):
    return html.unescape(re.sub(r"<[^>]+>", " ", re.sub(r"<script.*?</script>", " ", body, flags=re.S)))
def runs():
    if not os.path.exists(WHISPER_LOG): return []
    return [json.loads(l) for l in open(WHISPER_LOG) if l.strip()]
def opt(cmd, name):
    return cmd[cmd.index(name) + 1] if name in cmd else None
def call(mgr, client, data=AUDIO):
    if os.path.exists(WHISPER_LOG): os.remove(WHISPER_LOG)
    mgr.get("/calls")  # loads the form's CSRF token
    upload(mgr, "/calls", "call.m4a", data, {"clientName": client, "callDate": TODAY})
    cid = sql(f"select id from client_calls where client_name='{client}'")
    end, st = time.time() + 25, None
    while time.time() < end:
        st = sql(f"select status from client_calls where id={cid}")
        if st in ("DRAFT_READY", "FAILED"): break
        time.sleep(0.4)
    return cid, st

oll = subprocess.Popen([sys.executable, os.path.join(HERE, "fake_ollama.py"), "11436", OLLAMA_LOG])
time.sleep(1)
try:
    # ---------- 1. default hint words, openai-whisper that can repeat them ----------
    mgr = deploy({})
    cid, st = call(mgr, "Hint Default Co")
    check("hints: call drafted with default settings", st == "DRAFT_READY", sql(f"select error_message from client_calls where id={cid}"))
    r = runs(); cmd = r[-1] if r else []
    p = opt(cmd, "--initial_prompt") or ""
    check("hints: default words passed as Whisper's initial prompt", p.startswith("Glossary: PAN card, Aadhaar, GST") and "TDS" in p and p.endswith("."), cmd)
    check("hints: prompt stays short enough for Whisper", 0 < len(p) <= 600, len(p))
    check("hints: repeated for every part when Whisper supports it", opt(cmd, "--carry_initial_prompt") == "True", cmd)
    check("hints: normal whisper still gets model and JSON output", opt(cmd, "--model") == "small" and opt(cmd, "--output_format") == "json" and cmd[0] == FAKE, cmd)
    check("label: draft says which Whisper wrote it", sql(f"select ai_model from client_calls where id={cid}") == "llama3.1:8b + Whisper small")
    st_, h, body = mgr.get("/calls")
    check("status: AI ready with the normal whisper", "AI not set up" not in text(body))

    # ---------- 2. own list, older whisper without --carry_initial_prompt ----------
    mgr = deploy({"WHISPER_HINTS": ' Udyam, LUT ; udyam,"Form 16",, e-way   bill ', "FAKE_WHISPER_OLD": "1"})
    cid, st = call(mgr, "Hint Own Co")
    cmd = (runs() or [[]])[-1]
    check("hints: own list cleaned (spaces, quotes, repeats, empty)", opt(cmd, "--initial_prompt") == "Glossary: Udyam, LUT, Form 16, e-way bill.", cmd)
    check("hints: older whisper gets no --carry_initial_prompt (would stop it)", "--carry_initial_prompt" not in cmd and st == "DRAFT_READY", cmd)

    # ---------- 3. hints switched off; custom command drops its prompt flag ----------
    mgr = deploy({"WHISPER_HINTS": "none",
                  "WHISPER_COMMAND": FAKE + " {input} --model {model} --output_format json --output_dir {outdir} --initial_prompt {prompt}"})
    cid, st = call(mgr, "Hint Off Co")
    cmd = (runs() or [[]])[-1]
    check("hints: WHISPER_HINTS=none sends no prompt", "--initial_prompt" not in cmd and st == "DRAFT_READY", cmd)
    check("custom command: {prompt} and its flag left out when there are no hints", len(cmd) == 8 and cmd[2] == "--model" and cmd[-2] == "--output_dir", cmd)

    # ---------- 4. custom command with hints; very long list is cut ----------
    many = ", ".join("Term%02d" % i for i in range(150))
    mgr = deploy({"WHISPER_HINTS": many, "WHISPER_ENGINE": "mlx", "WHISPER_MLX_COMMAND": FAKE_MLX,
                  "WHISPER_COMMAND": FAKE + " {input} --model {model} --output_format json --output_dir {outdir} --initial_prompt {prompt}"})
    cid, st = call(mgr, "Hint Long Co")
    cmd = (runs() or [[]])[-1]
    p = opt(cmd, "--initial_prompt") or ""
    check("custom command: still used first even when MLX is chosen", cmd and cmd[0] == FAKE and st == "DRAFT_READY", cmd)
    check("hints: a very long list is cut to fit (whole words only)", p.startswith("Glossary: Term00, Term01") and len(p) <= 600 and p.endswith(".") and "Term149" not in p, p[-60:])

    # ---------- 5. MLX Whisper ----------
    mgr = deploy({"WHISPER_ENGINE": "mlx", "WHISPER_MLX_COMMAND": FAKE_MLX})
    st_, h, body = mgr.get("/calls")
    check("mlx: AI ready with MLX Whisper", "AI not set up" not in text(body))
    cid, st = call(mgr, "Mlx Co")
    r = runs(); cmd = r[-1] if r else []
    check("mlx: MLX Whisper made the transcript", st == "DRAFT_READY" and len(r) == 1 and cmd[0] == "MLX", r)
    check("mlx: small model mapped to the MLX one", opt(cmd, "--model") == "mlx-community/whisper-small-mlx", cmd)
    check("mlx: MLX's own option names used", opt(cmd, "--output-format") == "json" and opt(cmd, "--output-dir") and opt(cmd, "--verbose") == "False", cmd)
    check("mlx: hint words passed to MLX too", (opt(cmd, "--initial-prompt") or "").startswith("Glossary: PAN card"), cmd)
    check("mlx: transcript saved", "PAN card and GSTIN" in sql(f"select transcript_json from client_calls where id={cid}"))
    check("mlx: draft says MLX Whisper", sql(f"select ai_model from client_calls where id={cid}") == "llama3.1:8b + MLX Whisper small")
    cid, st = call(mgr, "Mlx Fail Co", b"MLXFAIL" + AUDIO)
    r = runs()
    check("mlx: when MLX fails, the normal whisper is tried and works", st == "DRAFT_READY" and [x[0] for x in r] == ["MLX", FAKE], [x[:2] for x in r])
    check("mlx: that draft says the normal Whisper", sql(f"select ai_model from client_calls where id={cid}") == "llama3.1:8b + Whisper small")
    cid, st = call(mgr, "Mlx Both Fail Co", b"MLXFAIL FAILME" + AUDIO)
    err = sql(f"select error_message from client_calls where id={cid}")
    check("mlx: when both fail, the call fails with the reason", st == "FAILED" and "Whisper stopped with an error" in err, err)

    # ---------- 6. MLX model settings ----------
    mgr = deploy({"WHISPER_ENGINE": "MLX", "WHISPER_MLX_COMMAND": FAKE_MLX, "WHISPER_MODEL": "turbo"})
    cid, st = call(mgr, "Mlx Turbo Co")
    cmd = (runs() or [[]])[-1]
    check("mlx: turbo maps to whisper-large-v3-turbo", opt(cmd, "--model") == "mlx-community/whisper-large-v3-turbo", cmd)
    check("mlx: label shows turbo", sql(f"select ai_model from client_calls where id={cid}") == "llama3.1:8b + MLX Whisper turbo")
    mgr = deploy({"WHISPER_ENGINE": "mlx", "WHISPER_MLX_COMMAND": FAKE_MLX, "WHISPER_MLX_MODEL": "/models/my-whisper", "WHISPER_LANGUAGE": "en"})
    cid, st = call(mgr, "Mlx Own Model Co")
    cmd = (runs() or [[]])[-1]
    check("mlx: WHISPER_MLX_MODEL used as given, language passed", opt(cmd, "--model") == "/models/my-whisper" and opt(cmd, "--language") == "en", cmd)
    check("mlx: label shows that model", sql(f"select ai_model from client_calls where id={cid}") == "llama3.1:8b + MLX Whisper my-whisper")

    # ---------- 7. MLX chosen but not installed ----------
    mgr = deploy({"WHISPER_ENGINE": "mlx", "WHISPER_MLX_COMMAND": "/nonexistent/mlx_whisper", "WHISPER_MODEL": "base"})
    st_, h, body = mgr.get("/calls")
    check("fallback: MLX missing but normal whisper there -> AI still ready", "AI not set up" not in text(body))
    cid, st = call(mgr, "Mlx Missing Co")
    cmd = (runs() or [[]])[-1]
    check("fallback: normal whisper used with the same model", st == "DRAFT_READY" and cmd and cmd[0] == FAKE and opt(cmd, "--model") == "base", cmd)
    mgr = deploy({"WHISPER_ENGINE": "mlx", "WHISPER_MLX_COMMAND": "/nonexistent/mlx_whisper", "WHISPER_COMMAND": "/nonexistent/whisper"})
    st_, h, body = mgr.get("/calls")
    t = text(body)
    check("fallback: neither installed -> AI not set up, naming both programs",
          "AI not set up" in t and "/nonexistent/mlx_whisper" in t and "/nonexistent/whisper" in t, t[t.find("AI not set up"):][:200])
    mgr = deploy({"WHISPER_ENGINE": "something-else"})
    cid, st = call(mgr, "Engine Typo Co")
    cmd = (runs() or [[]])[-1]
    check("engine: an unknown WHISPER_ENGINE means the normal whisper", st == "DRAFT_READY" and cmd and cmd[0] == FAKE, cmd)

    # ---------- docs ----------
    ex = open(os.path.join(HERE, "..", "config", "local.env.example")).read()
    check("docs: local.env.example has WHISPER_HINTS and WHISPER_ENGINE", "WHISPER_HINTS=" in ex and "WHISPER_ENGINE=mlx" in ex and "WHISPER_MLX_MODEL" in ex)
    rd = open(os.path.join(HERE, "..", "README.md")).read()
    check("docs: README has hint words, MLX steps, server note and the time limit",
          "WHISPER_HINTS" in rd and "pipx install mlx-whisper" in rd and "faster-whisper" in rd and "hour-long call" in rd)
finally:
    oll.terminate()

deploy({"WHISPER_COMMAND": "", "OLLAMA_URL": "", "OLLAMA_MODEL": ""})
passed = sum(1 for _, ok in results if ok)
print(f"\n{passed} of {len(results)} checks passed")
sys.exit(0 if passed == len(results) else 1)
