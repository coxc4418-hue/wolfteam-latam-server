#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
wtserver_console.py — a themed control panel for the WolfTeam (wtserver) Java server.

Replaces the cmd-window dance:
  * LAUNCH    -> java -cp bin wtserver.WTServer   (output streams into the log panel)
  * COMPILE   -> gather *.java -> sources.txt -> javac -d bin -sourcepath . @sources.txt
  * DISCONNECT-> sends the Enter key to the server's stdin (your graceful stop)
  * FORCE STOP-> terminates the process if Enter didn't do it

Zero dependencies (Python stdlib only). Runs a tiny local web UI and opens your browser.

Run from your server folder (the one with bin\\ and your .java files):
    python wtserver_console.py            (or double-click run_server_console.bat)
Optional: python wtserver_console.py  C:\\path\\to\\server  [port]
"""
import http.server, socket, socketserver, subprocess, threading, json, os, sys, webbrowser, time, base64, glob

# ---- config ----------------------------------------------------------
SERVER_DIR = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else os.getcwd()
PORT = int(sys.argv[2]) if len(sys.argv) > 2 else 8900
LAUNCH_CMD = ["java", "-cp", "bin", "wtserver.WTServer"]
HERE = os.path.dirname(os.path.abspath(__file__))

# ---- state -----------------------------------------------------------
LOG = []                 # list[str]
PROC = None              # subprocess.Popen | None
LOCK = threading.Lock()
COMPILING = False


def log(line):
    with LOCK:
        LOG.append(line.rstrip("\n"))
        if len(LOG) > 5000:
            del LOG[:1000]


def _reader(proc):
    try:
        for raw in iter(proc.stdout.readline, b""):
            log(raw.decode("utf-8", "replace").rstrip("\n"))
    except Exception as e:
        log(f"[log reader stopped: {e}]")
    code = proc.poll()
    log(f"[server process exited{'' if code is None else ' (code %d)' % code}]")


def is_running():
    return PROC is not None and PROC.poll() is None


def _port_conflicts():
    """Return WolfTeam endpoints that are already held by another process.

    WTServer remains alive if a listener fails and waits on stdin, which made
    the old panel report RUNNING even though a stale process owned the ports.
    Check every TCP/UDP endpoint before creating the Java process instead.
    """
    checks = (("TCP", 8444, socket.SOCK_STREAM), ("TCP", 40706, socket.SOCK_STREAM),
              ("TCP", 40707, socket.SOCK_STREAM), ("UDP", 40707, socket.SOCK_DGRAM),
              ("UDP", 40708, socket.SOCK_DGRAM), ("UDP", 40709, socket.SOCK_DGRAM))
    conflicts = []
    for proto, port, kind in checks:
        probe = socket.socket(socket.AF_INET, kind)
        try:
            probe.bind(("127.0.0.1", port))
        except OSError:
            conflicts.append(f"{proto}/{port}")
        finally:
            probe.close()
    return conflicts


def do_start():
    global PROC
    if is_running():
        return "already running"
    conflicts = _port_conflicts()
    if conflicts:
        log("[error] launch blocked: WolfTeam port(s) already in use: " + ", ".join(conflicts))
        log("[error] stop the old Java/WTServer instance, then press LAUNCH again.")
        return "ports already in use"
    if not os.path.isdir(os.path.join(SERVER_DIR, "bin")):
        log(f"[warning] no bin\\ folder in {SERVER_DIR} — compile first?")
    log("=" * 50)
    log(f"[launching] {' '.join(LAUNCH_CMD)}   (cwd={SERVER_DIR})")
    try:
        PROC = subprocess.Popen(
            LAUNCH_CMD, cwd=SERVER_DIR,
            stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            bufsize=0,
        )
    except FileNotFoundError:
        log("[error] 'java' not found on PATH. Install/point to the JRE.")
        return "java not found"
    threading.Thread(target=_reader, args=(PROC,), daemon=True).start()
    return "started"


def do_disconnect():
    """The graceful stop: press Enter in the server (write a newline to its stdin)."""
    if not is_running():
        return "not running"
    try:
        PROC.stdin.write(b"\n")
        PROC.stdin.flush()
        log("[disconnect] sent Enter to server stdin")
    except Exception as e:
        log(f"[disconnect] couldn't write to stdin: {e}")
    return "disconnect sent"


def do_force_stop():
    global PROC
    if not is_running():
        return "not running"
    log("[force stop] terminating server process")
    try:
        PROC.terminate()
        try:
            PROC.wait(timeout=4)
        except subprocess.TimeoutExpired:
            PROC.kill()
            log("[force stop] killed")
    except Exception as e:
        log(f"[force stop] error: {e}")
    return "stopped"


def _compile_blocking():
    """Run the compile synchronously; return True on success. Manages the COMPILING flag."""
    global COMPILING
    COMPILING = True
    ok = False
    try:
        log("=" * 50)
        log("[compile] gathering *.java ...")
        sources = []
        for root, _, files in os.walk(SERVER_DIR):
            for f in files:
                if f.endswith(".java"):
                    sources.append(os.path.relpath(os.path.join(root, f), SERVER_DIR))
        with open(os.path.join(SERVER_DIR, "sources.txt"), "w", encoding="utf-8") as fh:
            fh.write("\n".join(sources))
        log(f"[compile] {len(sources)} source files -> sources.txt")
        log("[compile] javac -d bin -sourcepath . @sources.txt")
        os.makedirs(os.path.join(SERVER_DIR, "bin"), exist_ok=True)
        p = subprocess.Popen(
            ["javac", "-d", "bin", "-sourcepath", ".", "@sources.txt"],
            cwd=SERVER_DIR, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, bufsize=0,
        )
        for raw in iter(p.stdout.readline, b""):
            log("  " + raw.decode("utf-8", "replace").rstrip("\n"))
        code = p.wait()
        ok = (code == 0)
        log("[compile] SUCCESS — classes written to bin\\" if ok
            else f"[compile] FAILED (javac exit {code}) — see errors above")
    except FileNotFoundError:
        log("[compile] 'javac' not found on PATH — you need the JDK (not just the JRE) to compile")
    except Exception as e:
        log(f"[compile] error: {e}")
    finally:
        COMPILING = False
    return ok


def do_compile():
    if COMPILING:
        return "already compiling"
    if is_running():
        log("[compile] note: server is running — restart it after compiling to load new classes")
    threading.Thread(target=_compile_blocking, daemon=True).start()
    return "compiling"


def _wait_for_exit(timeout=8):
    t0 = time.time()
    while is_running() and time.time() - t0 < timeout:
        time.sleep(0.2)
    if is_running():
        log("[stop] didn't exit in time — forcing")
        do_force_stop()


def do_restart():
    if COMPILING:
        return "busy compiling"
    def worker():
        log("=" * 50)
        log("[restart] restarting server...")
        if is_running():
            do_disconnect()
            _wait_for_exit(8)
        do_start()
    threading.Thread(target=worker, daemon=True).start()
    return "restarting"


def do_debug():
    """Compile, and only restart if the build succeeds (a broken build won't kill a running server)."""
    if COMPILING:
        return "already compiling"
    def worker():
        log("=" * 50)
        log("[debug] compile, then restart if it succeeds")
        if _compile_blocking():
            log("[debug] build ok -> restarting with fresh classes")
            if is_running():
                do_disconnect()
                _wait_for_exit(8)
            do_start()
        else:
            log("[debug] build failed -> leaving the current server as-is. Fix errors and hit DEBUG again.")
    threading.Thread(target=worker, daemon=True).start()
    return "debugging"


# ---- web UI ----------------------------------------------------------
def page():
    return """<!doctype html><html><head><meta charset="utf-8"><title>WolfTeam Server Console</title>
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>
  :root{--red:#e0322f;--red2:#ff5a4d;--ink:#0c0e12;--panel:rgba(16,18,24,.82);--line:#2a2f3a;--mut:#8b93a3;--ok:#39d98a;--text:#e8ebf2;}
  *{box-sizing:border-box} html,body{margin:0;height:100%;font-family:'Segoe UI',system-ui,sans-serif;color:var(--text)}
  body{background:#05060a;overflow:hidden}
  #bg{position:fixed;inset:0;background:url('/bg.png') left bottom/auto 100% no-repeat;filter:saturate(1.05)}
  #scrim{position:fixed;inset:0;background:linear-gradient(90deg,rgba(5,6,10,.15) 0%,rgba(5,6,10,.5) 32%,rgba(5,6,10,.93) 55%)}
  .wrap{position:relative;height:100vh;display:flex;justify-content:flex-end;padding:22px;gap:0}
  .panel{width:min(64%,720px);height:100%;display:flex;flex-direction:column;background:var(--panel);
    backdrop-filter:blur(7px);border:1px solid var(--line);border-radius:16px;box-shadow:0 24px 60px rgba(0,0,0,.55);overflow:hidden}
  .head{display:flex;align-items:center;gap:12px;padding:16px 20px;border-bottom:1px solid var(--line);
    background:linear-gradient(90deg,rgba(224,50,47,.16),transparent)}
  .logo{font-weight:800;letter-spacing:3px;font-size:20px}.logo b{color:var(--red2)}
  .sub{color:var(--mut);font-size:12px;letter-spacing:1px}
  .stat{margin-left:auto;display:flex;align-items:center;gap:8px;font-size:13px;font-weight:600;
    padding:6px 12px;border:1px solid var(--line);border-radius:999px}
  .dot{width:10px;height:10px;border-radius:50%;background:#6b7280;box-shadow:0 0 0 0 rgba(0,0,0,0)}
  .dot.on{background:var(--ok);box-shadow:0 0 12px var(--ok);animation:pulse 1.6s infinite}
  @keyframes pulse{0%{box-shadow:0 0 0 0 rgba(57,217,138,.5)}70%{box-shadow:0 0 0 8px rgba(57,217,138,0)}100%{box-shadow:0 0 0 0 rgba(57,217,138,0)}}
  #log{flex:1;margin:0;padding:14px 18px;overflow:auto;font-family:'Cascadia Code',Consolas,monospace;
    font-size:12.5px;line-height:1.55;white-space:pre-wrap;word-break:break-word;background:rgba(0,0,0,.32)}
  #log .l{color:#cfd6e4}.l.warn{color:#ffcf5a}.l.err{color:#ff6f61}.l.ok{color:var(--ok)}.l.sys{color:#7aa2ff}
  .bar{display:flex;flex-wrap:wrap;gap:10px;padding:14px 18px;border-top:1px solid var(--line);background:rgba(0,0,0,.25)}
  button{flex:1 1 120px;cursor:pointer;border:1px solid var(--line);border-radius:11px;padding:13px 10px;font-size:13.5px;
    font-weight:700;letter-spacing:.4px;color:var(--text);background:#171a22;transition:.15s;display:flex;
    align-items:center;justify-content:center;gap:7px}
  button:hover{transform:translateY(-2px);border-color:#3a4150}
  button:disabled{opacity:.4;cursor:not-allowed;transform:none}
  .launch{background:linear-gradient(180deg,#2faa63,#1f8a4e);border-color:#2faa63}
  .debug{background:linear-gradient(180deg,#8b5cf6,#6d3fd4);border-color:#8b5cf6}
  .restart{background:linear-gradient(180deg,#1fb6b6,#159494);border-color:#1fb6b6}
  .compile{background:linear-gradient(180deg,#3672d6,#2a59ad);border-color:#3672d6}
  .disc{background:linear-gradient(180deg,#d8a32a,#b9851c);border-color:#d8a32a}
  .kill{flex:0 0 auto;width:54px;background:linear-gradient(180deg,#d8423b,#ad2e29);border-color:#d8423b}
  .foot{padding:8px 18px;color:var(--mut);font-size:11px;border-top:1px solid var(--line)}
</style></head><body>
<div id="bg"></div><div id="scrim"></div>
<div class="wrap"><div class="panel">
  <div class="head">
    <div><div class="logo">WOLF<b>TEAM</b> &middot; SERVER</div><div class="sub">wtserver control console</div></div>
    <div class="stat"><span class="dot" id="dot"></span><span id="stattxt">checking...</span></div>
  </div>
  <pre id="log"></pre>
  <div class="bar">
    <button class="launch" id="b_launch" onclick="act('start')">&#9654; LAUNCH</button>
    <button class="debug" id="b_debug" onclick="act('debug')">&#128027; DEBUG</button>
    <button class="restart" id="b_restart" onclick="act('restart')">&#10227; RESTART</button>
    <button class="compile" id="b_compile" onclick="act('compile')">&#9881; COMPILE</button>
    <button class="disc" id="b_disc" onclick="act('disconnect')">&#9209; DISCONNECT</button>
    <button class="kill" id="b_kill" onclick="act('forcestop')" title="Force stop">&#10005;</button>
  </div>
  <div class="foot" id="foot"></div>
</div></div>
<script>
let since=0;
function classify(s){const t=s.toLowerCase();
  if(s.startsWith('[compile] SUCCESS')||t.includes('success')||t.includes('started'))return'ok';
  if(t.includes('[error]')||t.includes('failed')||t.includes('exception'))return'err';
  if(t.includes('[warning]')||t.includes('warn'))return'warn';
  if(s.startsWith('[')||s.startsWith('='))return'sys';return'';}
async function poll(){
  try{
    const r=await fetch('/log?since='+since); const j=await r.json();
    if(j.lines.length){const el=document.getElementById('log');
      const atBottom=el.scrollTop+el.clientHeight>=el.scrollHeight-30;
      for(const ln of j.lines){const d=document.createElement('div');d.className='l '+classify(ln);d.textContent=ln;el.appendChild(d);}
      since=j.next; if(atBottom)el.scrollTop=el.scrollHeight;
    }
    setStatus(j.running,j.compiling);
  }catch(e){}
  setTimeout(poll,600);
}
function setStatus(run,comp){
  document.getElementById('dot').className='dot'+(run?' on':'');
  document.getElementById('stattxt').textContent=comp?'COMPILING':(run?'RUNNING':'stopped');
  document.getElementById('b_launch').disabled=run||comp;
  document.getElementById('b_disc').disabled=!run||comp;
  document.getElementById('b_kill').disabled=!run;
  document.getElementById('b_restart').disabled=!run||comp;
  document.getElementById('b_compile').disabled=comp;
  document.getElementById('b_debug').disabled=comp;
  document.getElementById('b_compile').innerHTML=comp?'&#9881; COMPILING...':'&#9881; COMPILE';
  document.getElementById('foot').textContent='server dir: '+SDIR;
}
async function act(a){await fetch('/'+a,{method:'POST'});}
const SDIR=__SDIR__;
poll();
</script></body></html>"""


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):  # silence default logging
        pass

    def _send(self, code, body, ctype="application/json"):
        if isinstance(body, str):
            body = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path == "/" or self.path.startswith("/index"):
            html = page().replace("__SDIR__", json.dumps(SERVER_DIR))
            self._send(200, html, "text/html; charset=utf-8")
        elif self.path == "/bg.png":
            fp = os.path.join(HERE, "wtserver_bg.png")
            if os.path.isfile(fp):
                with open(fp, "rb") as fh:
                    self._send(200, fh.read(), "image/png")
            else:
                self._send(404, b"", "image/png")
        elif self.path.startswith("/log"):
            from urllib.parse import urlparse, parse_qs
            since = int(parse_qs(urlparse(self.path).query).get("since", ["0"])[0])
            with LOCK:
                lines = LOG[since:]
                nxt = len(LOG)
            self._send(200, json.dumps({"lines": lines, "next": nxt,
                                        "running": is_running(), "compiling": COMPILING}))
        else:
            self._send(404, json.dumps({"error": "not found"}))

    def do_POST(self):
        action = self.path.strip("/")
        result = {
            "start": do_start, "disconnect": do_disconnect,
            "forcestop": do_force_stop, "compile": do_compile,
            "restart": do_restart, "debug": do_debug,
        }.get(action)
        if result:
            self._send(200, json.dumps({"ok": True, "result": result()}))
        else:
            self._send(404, json.dumps({"ok": False, "error": "unknown action"}))


class ThreadingServer(socketserver.ThreadingMixIn, http.server.HTTPServer):
    daemon_threads = True


def main():
    log("WolfTeam server console ready.")
    log(f"server directory: {SERVER_DIR}")
    log("Press LAUNCH to start the server, COMPILE to rebuild, DISCONNECT to stop.")
    srv = ThreadingServer(("127.0.0.1", PORT), Handler)
    url = f"http://127.0.0.1:{PORT}/"
    print(f"\n  WolfTeam Server Console -> {url}\n  (server dir: {SERVER_DIR})\n")
    try:
        webbrowser.open(url)
    except Exception:
        pass
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        if is_running():
            do_force_stop()
        print("console stopped.")


if __name__ == "__main__":
    main()
