#!/usr/bin/env python3
"""Authenticated, single-runner Minecraft Build Hub. No arbitrary command or path execution."""
from __future__ import annotations
import base64, errno, hashlib, hmac, http.cookies, json, os, pty, secrets, socket, struct, subprocess, sys, threading, time, urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STATIC = Path(__file__).resolve().parent / "static"
PORT = int(os.environ.get("PORT", "8787"))
PASSWORD = os.environ.get("NEXUS_DASHBOARD_PASSWORD", "")
SESSION_SECONDS = max(60, int(os.environ.get("SESSION_MINUTES", "60")) * 60)
MAX_BUILD_SECONDS = min(300 * 60, SESSION_SECONDS)
COOKIE = "nexus_session"
sessions: dict[str, dict] = {}
_saved_sessions = os.environ.pop("NEXUS_BUILD_HUB_SESSIONS", "")
if _saved_sessions:
    try:
        restored = json.loads(_saved_sessions)
        if isinstance(restored, dict):
            sessions.update({
                key: value for key, value in restored.items()
                if isinstance(key, str) and isinstance(value, dict)
                and isinstance(value.get("expires"), int) and value["expires"] >= int(time.time())
                and isinstance(value.get("csrf"), str)
            })
    except (ValueError, TypeError) as exc:
        print(f"Session restore skipped: {exc}", flush=True)
attempts: dict[str, list[float]] = {}
clients: set[socket.socket] = set()
clients_lock = threading.Lock()
state_lock = threading.Lock()
build_state = {"status": "idle", "project": None, "started": None, "finished": None, "progress": 0, "phase": "Ready", "log": [], "artifact": None, "error": None}
build_thread: threading.Thread | None = None
root_output = ""
ROOT_OUTPUT_LIMIT = 2 * 1024 * 1024
build_history: list[dict] = []
refresh_state = {"status":"idle","started":None,"finished":None,"branch":None,"commit":None,"updated":0,"added":0,"modified":0,"deleted":0,"error":None}

def now() -> int: return int(time.time())
def password_hash(value: str) -> bytes:
    return hashlib.scrypt(value.encode("utf-8"), salt=b"iustins-minecraft-nexus-build-hub-v1", n=2**14, r=8, p=1, dklen=32)
EXPECTED_PASSWORD = password_hash(PASSWORD) if PASSWORD else b""

def json_bytes(value) -> bytes:
    return json.dumps(value, ensure_ascii=False).encode("utf-8")

def ws_frame(payload: bytes) -> bytes:
    n = len(payload)
    if n < 126: return bytes([0x81, n]) + payload
    if n < 65536: return bytes([0x81, 126]) + struct.pack("!H", n) + payload
    return bytes([0x81, 127]) + struct.pack("!Q", n) + payload

def broadcast(event: dict) -> None:
    data = ws_frame(json_bytes(event))
    dead = []
    with clients_lock:
        for client in tuple(clients):
            try: client.sendall(data)
            except OSError: dead.append(client)
        for client in dead: clients.discard(client)
    if dead:
        for client in dead:
            try: client.close()
            except OSError: pass

def log(message: str, level="info") -> None:
    line = {"time": time.strftime("%H:%M:%S"), "level": level, "message": str(message)[:4000]}
    with state_lock:
        build_state["log"].append(line)
        build_state["log"] = build_state["log"][-1200:]
    broadcast({"type": "log", "line": line})

def update(**values) -> None:
    with state_lock: build_state.update(values)
    broadcast({"type": "state", "state": public_state()})

def append_root_output(value: str) -> None:
    global root_output
    if not value:
        return
    with state_lock:
        root_output += value
        encoded = root_output.encode("utf-8", errors="replace")
        if len(encoded) > ROOT_OUTPUT_LIMIT:
            encoded = encoded[-ROOT_OUTPUT_LIMIT:]
            root_output = encoded.decode("utf-8", errors="ignore")
    broadcast({"type": "root_output", "chunk": value})

def public_state() -> dict:
    with state_lock:
        return {k: v for k, v in build_state.items() if k != "log"} | {"log": list(build_state["log"][-250:]), "root_output": root_output, "history": list(build_history), "refresh": dict(refresh_state)}

def scan_projects() -> list[dict]:
    found = []
    java_root = ROOT / "Java"
    if java_root.exists():
        for folder in sorted(java_root.iterdir()):
            if not folder.is_dir() or folder.name.startswith("Example"): continue
            if folder.name == "MonsterVillager":
                found.append({"id":"monster-villager","name":"Monster Villager","path":"Java/MonsterVillager","platform":"java","versions":["1.20.1"],"loaders":["Forge"],"loaderVersions":{"Forge":["47.4.0"]},"java":"17","gradle":"8.8","kind":"gradle"})
            elif folder.name == "TheWatcher" and (folder / "build.gradle").exists():
                found.append({"id":"the-watcher","name":"The Watcher","path":"Java/TheWatcher","platform":"java","versions":["1.20.1"],"loaders":["Forge"],"loaderVersions":{"Forge":["47.4.0"]},"java":"17","gradle":"8.8","kind":"gradle"})
            elif (folder / "build.gradle").exists() or (folder / "build.gradle.kts").exists() or (folder / "gradlew").exists():
                found.append({"id":"java-"+folder.name.lower().replace("_","-"),"name":folder.name,"path":str(folder.relative_to(ROOT)),"platform":"java","versions":[],"loaders":["Gradle project"],"loaderVersions":{"Gradle project":["Project-defined"]},"java":"21","gradle":"Project wrapper","kind":"gradle"})
    bedrock_root = ROOT / "Bedrock"
    if bedrock_root.exists():
        for folder in sorted(bedrock_root.iterdir()):
            manifest = folder / "manifest.json"
            if folder.is_dir() and manifest.is_file():
                try:
                    data=json.loads(manifest.read_text("utf-8"))
                    header=data["header"]; modules=data.get("modules",[])
                    if not header.get("uuid") or not modules: continue
                    ver=data.get("min_engine_version", [1,20,0])
                    version=".".join(map(str,ver))
                    found.append({"id":"bedrock-"+folder.name.lower().replace("_","-"),"name":folder.name,"path":str(folder.relative_to(ROOT)),"platform":"bedrock","versions":[version],"loaders":["Bedrock pack"],"loaderVersions":{"Bedrock pack":["manifest-defined"]},"java":"N/A","gradle":"N/A","kind":"bedrock"})
                except (OSError,ValueError,KeyError,TypeError): continue
    return found

PROJECTS = scan_projects()
def get_session(handler):
    raw=handler.headers.get("Cookie","")
    jar=http.cookies.SimpleCookie()
    try: jar.load(raw)
    except http.cookies.CookieError: return None
    morsel=jar.get(COOKIE)
    if not morsel: return None
    item=sessions.get(morsel.value)
    if not item or item["expires"] < now():
        sessions.pop(morsel.value,None); return None
    return item

def cookie_header(value: str, max_age: int) -> str:
    return f"{COOKIE}={value}; Path=/; HttpOnly; Secure; SameSite=Strict; Max-Age={max_age}"

def run_build(project_id: str, platform: str, version: str, loader: str, loader_version: str, timeout: int):
    global build_thread
    project=next((p for p in PROJECTS if p["id"]==project_id),None)
    if not project or project["platform"] != platform: raise ValueError("Proiect/platformă invalidă.")
    if version not in project["versions"]: raise ValueError("Versiunea selectată nu este declarată de proiect.")
    if loader not in project["loaders"] or loader_version not in project["loaderVersions"].get(loader,[]): raise ValueError("Loader sau versiune loader neacceptată.")
    def worker():
        started=time.monotonic()
        update(status="running",project=project["name"],started=now(),finished=None,progress=2,phase="Validare proiect",artifact=None,error=None)
        log(f"Build pornit: {project['name']} | {platform} {version} | {loader} {loader_version}")
        try:
            cmd=[os.environ.get("PYTHON","python3"),str(STATIC.parent/"build.py"),"--project",project_id,"--timeout",str(max(30,timeout))]
            proc=subprocess.Popen(cmd,cwd=ROOT,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1,start_new_session=True)
            pid_file=STATIC.parent/"logs/build.pid"
            pid_file.parent.mkdir(parents=True,exist_ok=True)
            pid_file.write_text(str(proc.pid),encoding="ascii")
            timed_out=threading.Event()
            def terminate_on_timeout():
                timed_out.set()
                try: os.killpg(proc.pid, 9)
                except ProcessLookupError: pass
            watchdog=threading.Timer(max(30,timeout),terminate_on_timeout)
            watchdog.daemon=True
            watchdog.start()
            try:
                for line in iter(proc.stdout.readline,""):
                    line=line.rstrip()
                    if line:
                        log(line)
                        low=line.lower()
                        if any(s in low for s in ("validat","validate")): update(progress=12,phase="Validare configurație")
                        elif any(s in low for s in ("gradle","download","dependency")): update(progress=28,phase="Toolchain și dependențe")
                        elif any(s in low for s in ("compile","compil","javac")): update(progress=62,phase="Compilare")
                        elif any(s in low for s in ("test","gametest")): update(progress=78,phase="Teste")
                        elif any(s in low for s in ("artifact","arhiv","zip")): update(progress=92,phase="Pregătire artifact")
                code=proc.wait()
            finally:
                watchdog.cancel()
                pid_file.unlink(missing_ok=True)
            if timed_out.is_set(): raise TimeoutError("Build-ul a depășit limita de timp.")
            if code != 0: raise RuntimeError(f"Procesul de build s-a încheiat cu exit code {code}.")
            artifacts=[p for p in (ROOT/".github/build-hub/artifacts").glob("*") if p.is_file()]
            artifact=str(max(artifacts,key=lambda p:p.stat().st_mtime).relative_to(ROOT)) if artifacts else None
            finished=now()
            with state_lock:
                build_history.append({"project":project["name"],"status":"success","started":build_state["started"],"finished":finished,"duration":int(time.monotonic()-started),"artifact":artifact,"error":None})
                del build_history[:-100]
            update(status="success",progress=100,phase="Build finalizat",finished=finished,artifact=artifact)
            log(f"Build finalizat în {int(time.monotonic()-started)} secunde.","success")
        except Exception as exc:
            try: (STATIC.parent/"logs/build.pid").unlink(missing_ok=True)
            except OSError: pass
            finished=now()
            with state_lock:
                build_history.append({"project":project["name"],"status":"failed","started":build_state["started"],"finished":finished,"duration":int(time.monotonic()-started),"artifact":None,"error":str(exc)})
                del build_history[:-100]
            update(status="failed",progress=100,phase="Build eșuat",finished=finished,error=str(exc))
            log(f"EROARE: {exc}","error")
    with state_lock:
        if build_state["status"] in ("starting","running") or refresh_state["status"] == "running": raise RuntimeError("Există deja un build sau un Mega Refresh în execuție.")
        build_state.update(status="starting",project=project["name"],started=now(),finished=None,progress=1,phase="Pornire build",artifact=None,error=None)
    build_thread=threading.Thread(target=worker,daemon=True); build_thread.start()

def mega_refresh() -> dict:
    global PROJECTS
    with state_lock:
        if build_state["status"] in ("starting", "running"):
            raise RuntimeError("Refresh-ul este blocat cât timp rulează un build.")
        if refresh_state["status"] == "running":
            raise RuntimeError("Mega Refresh rulează deja.")
        refresh_state.update(
            status="running", started=now(), finished=None, branch=None, commit=None,
            updated=0, added=0, modified=0, deleted=0, error=None
        )
    broadcast({"type":"state","state":public_state()})
    try:
        branch_result = subprocess.run(
            ["git", "branch", "--show-current"], cwd=ROOT, text=True,
            capture_output=True, check=True, timeout=10
        )
        branch = branch_result.stdout.strip()
        if not branch or branch.startswith("-"):
            raise RuntimeError("Checkout-ul nu este pe un branch local valid.")
        subprocess.run(
            ["git", "check-ref-format", "--branch", branch],
            cwd=ROOT, text=True, capture_output=True, check=True, timeout=10
        )
        remote_ref = "refs/remotes/origin/" + branch
        subprocess.run(
            ["git", "fetch", "--prune", "origin", "+refs/heads/" + branch + ":" + remote_ref],
            cwd=ROOT, text=True, capture_output=True, check=True, timeout=180
        )
        diff = subprocess.run(
            ["git", "diff", "--name-status", "--no-renames", "-z", "HEAD", remote_ref],
            cwd=ROOT, text=True, capture_output=True, check=True, timeout=30
        ).stdout.split("\0")
        counts = {"added": 0, "modified": 0, "deleted": 0}
        changed_paths = set()
        for index in range(0, len(diff) - 1, 2):
            status, changed_path = diff[index], diff[index + 1]
            changed_paths.add(changed_path)
            if status == "A": counts["added"] += 1
            elif status == "D": counts["deleted"] += 1
            elif status: counts["modified"] += 1
        updated = sum(counts.values())
        subprocess.run(
            ["git", "reset", "--hard", remote_ref],
            cwd=ROOT, text=True, capture_output=True, check=True, timeout=120
        )
        PROJECTS = scan_projects()
        commit = subprocess.run(
            ["git", "rev-parse", "--short=12", "HEAD"],
            cwd=ROOT, text=True, capture_output=True, check=True, timeout=10
        ).stdout.strip()
        restart_services = ["build-hub"] if ".github/build-hub/server.py" in changed_paths else []
        reload_client = any(path.startswith(".github/build-hub/static/") for path in changed_paths)
        result = {
            "status":"success", "started":refresh_state["started"], "finished":now(),
            "branch":branch, "commit":commit, "updated":updated,
            "added":counts["added"], "modified":counts["modified"],
            "deleted":counts["deleted"], "restart_services":restart_services,
            "reload_client":reload_client,"error":None
        }
        with state_lock:
            refresh_state.update(result)
        log(f"MEGA REFRESH SUCCESS: {updated} fișiere sincronizate ({counts['added']} noi, {counts['modified']} modificate, {counts['deleted']} șterse); branch={branch}; commit={commit}.", "success")
        broadcast({"type":"state","state":public_state()})
        return {"refresh":dict(result),"projects":PROJECTS}
    except (OSError, subprocess.SubprocessError, RuntimeError) as exc:
        with state_lock:
            refresh_state.update(status="failed", finished=now(), error=str(exc))
        log("MEGA REFRESH FAILED: " + str(exc), "error")
        broadcast({"type":"state","state":public_state()})
        raise RuntimeError("Mega Refresh a eșuat: " + str(exc)) from exc

def restart_build_hub():
    os.environ["NEXUS_BUILD_HUB_SESSIONS"] = json.dumps(sessions, separators=(",", ":"))
    os.execv(sys.executable, [sys.executable, str(Path(__file__).resolve())])


class Handler(BaseHTTPRequestHandler):
    server_version="NexusBuildHub/1.0"
    protocol_version = "HTTP/1.1"
    def log_message(self, fmt, *args): pass
    def headers_out(self, content_type="application/json; charset=utf-8"):
        self.send_header("Content-Type",content_type)
        self.send_header("X-Content-Type-Options","nosniff")
        self.send_header("Referrer-Policy","no-referrer")
        self.send_header("X-Frame-Options","DENY")
        self.send_header("Permissions-Policy","camera=(), microphone=(), geolocation=()")
        self.send_header("Content-Security-Policy","default-src 'self'; style-src 'self'; script-src 'self'; connect-src 'self' ws: wss:; img-src 'self' data:; object-src 'none'; base-uri 'none'; frame-ancestors 'none'")
        self.send_header("Cache-Control","no-store")
    def reply(self,status,payload,extra=None):
        data=json_bytes(payload); self.send_response(status); self.headers_out()
        if extra:
            for k,v in extra: self.send_header(k,v)
        self.send_header("Content-Length",str(len(data))); self.end_headers(); self.wfile.write(data)
    def body(self):
        try:
            n=int(self.headers.get("Content-Length","0"))
            if n<0 or n>16384: raise ValueError()
            return json.loads(self.rfile.read(n) or b"{}")
        except (ValueError,json.JSONDecodeError): raise ValueError("Cerere JSON invalidă.")
    def do_GET(self):
        path=urllib.parse.urlparse(self.path).path
        if path=="/ws": return self.websocket()
        if path=="/health":
            self.reply(200,{"ok":True,"service":"Nexus Build Hub"}); return
        if path.startswith("/api/"):
            session=get_session(self)
            if not session: self.reply(401,{"error":"Autentificare necesară."}); return
            if path=="/api/state": self.reply(200,{"csrf":session["csrf"],"projects":PROJECTS,"state":public_state(),"uptime":now()-STARTED}); return
            if path=="/api/projects": self.reply(200,{"projects":PROJECTS}); return
            query=urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query)
            if path=="/api/artifacts":
                root=(ROOT/".github/build-hub/artifacts").resolve()
                items=[]
                if root.is_dir():
                    for item in sorted(root.iterdir(),key=lambda p:p.stat().st_mtime,reverse=True):
                        try:
                            resolved=item.resolve(strict=True)
                            if item.is_file() and resolved.parent==root:
                                stat=resolved.stat()
                                items.append({"name":item.name,"size":stat.st_size,"modified":int(stat.st_mtime)})
                        except OSError:
                            continue
                self.reply(200,{"artifacts":items}); return
            if path=="/api/artifact":
                name=query.get("name",[""])[0]
                if not name or Path(name).name!=name or name in (".",".."):
                    self.reply(400,{"error":"Nume de artifact invalid."}); return
                root=(ROOT/".github/build-hub/artifacts").resolve()
                target=root/name
                try:
                    resolved=target.resolve(strict=True)
                    resolved.relative_to(root)
                    if not resolved.is_file(): raise FileNotFoundError()
                    safe_name=urllib.parse.quote(name,safe="")
                    self.send_response(200); self.headers_out("application/octet-stream")
                    self.send_header("Content-Disposition",f"attachment; filename*=UTF-8''{safe_name}")
                    self.send_header("Content-Length",str(resolved.stat().st_size)); self.end_headers()
                    with resolved.open("rb") as stream:
                        while chunk:=stream.read(1024*1024): self.wfile.write(chunk)
                except (OSError,ValueError):
                    self.reply(404,{"error":"Artifact-ul nu există sau nu este accesibil."})
                return
            if path=="/api/files":
                project=next((p for p in PROJECTS if p["id"]==query.get("project",[""])[0]),None)
                if not project: self.reply(400,{"error":"Proiect invalid."}); return
                base=(ROOT/project["path"]).resolve()
                files=[]
                ignored={".git",".gradle","build","node_modules",".venv","__pycache__"}
                for item in base.rglob("*"):
                    if not item.is_file() or any(part in ignored for part in item.parts): continue
                    resolved=item.resolve()
                    try: relative=resolved.relative_to(base)
                    except ValueError: continue
                    files.append({"path":relative.as_posix(),"size":resolved.stat().st_size})
                    if len(files)>=1000: break
                self.reply(200,{"project":project["name"],"files":files}); return
            if path=="/api/file":
                project=next((p for p in PROJECTS if p["id"]==query.get("project",[""])[0]),None)
                relative=query.get("path",[""])[0]
                if not project or not relative or Path(relative).is_absolute() or ".." in Path(relative).parts:
                    self.reply(400,{"error":"Proiect sau cale invalidă."}); return
                base=(ROOT/project["path"]).resolve()
                target=(base/relative).resolve()
                try: target.relative_to(base)
                except ValueError: self.reply(403,{"error":"Calea solicitată nu este permisă."}); return
                if not target.is_file(): self.reply(404,{"error":"Fișierul nu există."}); return
                if target.stat().st_size>262144: self.reply(413,{"error":"Fișierul depășește limita de previzualizare de 256 KiB."}); return
                try: content=target.read_text("utf-8")
                except UnicodeDecodeError: self.reply(415,{"error":"Fișier binar; previzualizarea text nu este disponibilă."}); return
                except OSError: self.reply(404,{"error":"Fișierul nu poate fi citit."}); return
                self.reply(200,{"path":relative,"content":content,"size":target.stat().st_size}); return
            self.reply(404,{"error":"Not found"}); return
        if path=="/" or path=="/index.html":
            try: data=(STATIC/"index.html").read_bytes()
            except OSError: self.send_error(404); return
            self.send_response(200); self.headers_out("text/html; charset=utf-8"); self.send_header("Content-Length",str(len(data))); self.end_headers(); self.wfile.write(data); return
        if path in ("/app.js","/style.css"):
            target=STATIC/path.lstrip("/")
            try: data=target.read_bytes()
            except OSError: self.send_error(404); return
            ctype="text/javascript; charset=utf-8" if path.endswith(".js") else "text/css; charset=utf-8"
            self.send_response(200); self.headers_out(ctype); self.send_header("Content-Length",str(len(data))); self.end_headers(); self.wfile.write(data); return
        self.send_error(404)
    def do_POST(self):
        path=urllib.parse.urlparse(self.path).path
        try: data=self.body()
        except ValueError as exc: self.reply(400,{"error":str(exc)}); return
        if path=="/api/login":
            ip=self.client_address[0]; history=[t for t in attempts.get(ip,[]) if t>time.time()-300]
            if len(history)>=8: self.reply(429,{"error":"Prea multe încercări. Încearcă din nou în 5 minute."}); return
            history.append(time.time()); attempts[ip]=history
            candidate=str(data.get("password",""))
            if not PASSWORD or not hmac.compare_digest(password_hash(candidate),EXPECTED_PASSWORD):
                self.reply(401,{"error":"Parolă incorectă."}); return
            sid=secrets.token_urlsafe(32); sessions[sid]={"expires":now()+SESSION_SECONDS,"csrf":secrets.token_urlsafe(32)}
            self.reply(200,{"ok":True,"csrf":sessions[sid]["csrf"]},[("Set-Cookie",cookie_header(sid,SESSION_SECONDS))]); return
        session=get_session(self)
        if not session: self.reply(401,{"error":"Sesiune expirată."}); return
        if not hmac.compare_digest(str(data.get("csrf","")),session["csrf"]):
            self.reply(403,{"error":"CSRF token invalid."}); return
        if path=="/api/logout":
            jar=http.cookies.SimpleCookie(); jar.load(self.headers.get("Cookie","")); morsel=jar.get(COOKIE)
            if morsel: sessions.pop(morsel.value,None)
            self.reply(200,{"ok":True},[("Set-Cookie",cookie_header("",0))]); return
        if path=="/api/mega-refresh":
            try:
                result=mega_refresh()
                self.reply(200,{"ok":True,**result})
                if "build-hub" in result["refresh"].get("restart_services",[]):
                    self.wfile.flush()
                    restart=threading.Timer(1.25,restart_build_hub)
                    restart.daemon=True
                    restart.start()
            except RuntimeError as exc:
                self.reply(409,{"error":str(exc)})
            return
        if path=="/api/console/clear":
            target=data.get("target")
            if target not in ("build","root"):
                self.reply(400,{"error":"Consolă invalidă."}); return
            if target=="build":
                with state_lock: build_state["log"].clear()
                broadcast({"type":"logs_cleared","target":"build"})
            else:
                global root_output
                with state_lock: root_output=""
                broadcast({"type":"logs_cleared","target":"root"})
            self.reply(200,{"ok":True,"target":target}); return
        if path=="/api/terminal":
            command=data.get("command")
            if not isinstance(command,str) or not command.strip():
                self.reply(400,{"error":"Introdu o comandă."}); return
            try:
                master_fd,slave_fd=pty.openpty()
                terminal_env=os.environ.copy()
                terminal_env["TERM"]="dumb"
                terminal_env["CI"]="true"
                terminal_env["NO_COLOR"]="1"
                terminal_env["CLICOLOR"]="0"
                terminal_env["CLICOLOR_FORCE"]="0"
                terminal_env["FORCE_COLOR"]="0"
                # sudo -i/-l resets PATH via secure_path and silently selects the
                # runner's system Gradle (9.x), bypassing setup-gradle's pinned 8.8.
                # Preserve the action-provisioned toolchain explicitly and avoid a
                # login shell that would overwrite it again.
                java17=terminal_env.get("JAVA_HOME_17_X64")
                if java17:
                    terminal_env["JAVA_HOME"]=java17
                    terminal_env["PATH"]=str(Path(java17)/"bin")+os.pathsep+terminal_env.get("PATH","")
                root_env_names=("PATH","JAVA_HOME","TERM","CI","NO_COLOR","CLICOLOR","CLICOLOR_FORCE","FORCE_COLOR")
                root_env=[name+"="+terminal_env[name] for name in root_env_names if name in terminal_env]
                try:
                    proc=subprocess.Popen(
                        ["sudo","-n","/usr/bin/env",*root_env,"/bin/bash","-c",command],
                        cwd=ROOT,stdin=slave_fd,stdout=slave_fd,stderr=slave_fd,
                        close_fds=True,env=terminal_env,start_new_session=True
                    )
                except OSError:
                    os.close(master_fd); os.close(slave_fd)
                    raise
                os.close(slave_fd)
            except OSError as exc:
                self.reply(503,{"error":"Nu pot porni terminalul root: "+str(exc)}); return
            self.send_response(200)
            self.headers_out("text/plain; charset=utf-8")
            self.send_header("Transfer-Encoding","chunked")
            self.send_header("X-Accel-Buffering","no")
            self.end_headers()
            self.close_connection=True
            append_root_output("$ " + command.strip() + "\n[Nexus Build Hub] PTY session started with sudo -n.\n")
            def write_chunk(payload):
                if payload:
                    self.wfile.write(("%X\r\n"%len(payload)).encode("ascii")+payload+b"\r\n")
                    self.wfile.flush()
            try:
                write_chunk(b"[Nexus Build Hub] PTY session started with sudo -n.\r\n")
                while True:
                    try:
                        chunk=os.read(master_fd,65536)
                    except OSError as exc:
                        if exc.errno==errno.EIO: break
                        raise
                    if not chunk: break
                    append_root_output(chunk.decode("utf-8", errors="replace"))
                    write_chunk(chunk)
                code=proc.wait()
                ending=("\r\n[process exited with code %d]\r\n"%code)
                append_root_output(ending)
                write_chunk(ending.encode("utf-8"))
            except (BrokenPipeError,ConnectionResetError,OSError):
                try: os.killpg(proc.pid,9)
                except ProcessLookupError: pass
                proc.wait()
            finally:
                os.close(master_fd)
                if proc.poll() is None:
                    try: os.killpg(proc.pid,9)
                    except ProcessLookupError: pass
                    proc.wait()
            self.wfile.write(b"0\r\n\r\n")
            self.wfile.flush()
            return
        if path=="/api/build":
            try:
                with state_lock:
                    if build_state["status"] in ("starting","running") or refresh_state["status"] == "running": raise RuntimeError("Un build sau un Mega Refresh rulează deja.")
                project_id=str(data.get("project","")); project=next((p for p in PROJECTS if p["id"]==project_id),None)
                if not project: raise ValueError("Selectează un proiect valid.")
                timeout=min(MAX_BUILD_SECONDS,max(30,int(data.get("timeout",1800))))
                run_build(project_id,str(data.get("platform","")),str(data.get("version","")),str(data.get("loader","")),str(data.get("loaderVersion","")),timeout)
                self.reply(202,{"ok":True,"message":"Build pornit."})
            except (TypeError,ValueError,RuntimeError) as exc: self.reply(400,{"error":str(exc)})
            return
        self.reply(404,{"error":"Not found"})
    def websocket(self):
        session=get_session(self)
        origin=self.headers.get("Origin","")
        host=self.headers.get("Host","")
        if not session or not origin or urllib.parse.urlparse(origin).netloc!=host:
            self.send_error(403); return
        key=self.headers.get("Sec-WebSocket-Key","")
        if not key: self.send_error(400); return
        accept=base64.b64encode(hashlib.sha1((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").encode()).digest()).decode()
        self.send_response(101,"Switching Protocols"); self.send_header("Upgrade","websocket"); self.send_header("Connection","Upgrade"); self.send_header("Sec-WebSocket-Accept",accept); self.end_headers()
        sock=self.connection
        with clients_lock: clients.add(sock)
        try:
            sock.settimeout(25)
            sock.sendall(ws_frame(json_bytes({"type":"state","state":public_state()})))
            while True:
                try:
                    data=self.rfile.read(2)
                    if len(data)<2: break
                    opcode=data[0]&0x0f
                    length=data[1]&0x7f
                    if length==126:
                        ext=self.rfile.read(2)
                        if len(ext)<2: break
                        length=struct.unpack("!H",ext)[0]
                    elif length==127:
                        ext=self.rfile.read(8)
                        if len(ext)<8: break
                        length=struct.unpack("!Q",ext)[0]
                    mask=self.rfile.read(4) if data[1]&0x80 else b""
                    payload=self.rfile.read(length) if length else b""
                    if len(payload)<length: break
                    if mask: payload=bytes(value ^ mask[i%4] for i,value in enumerate(payload))
                    if opcode==8: break
                    if opcode==9: sock.sendall(bytes([0x8A,len(payload)])+payload)
                except socket.timeout:
                    sock.sendall(bytes([0x89,0]))
        except OSError: pass
        finally:
            with clients_lock: clients.discard(sock)
    def do_HEAD(self): self.reply(200,{"ok":True})

STARTED=now()
if __name__=="__main__":
    if not PASSWORD:
        raise SystemExit("NEXUS_DASHBOARD_PASSWORD secret is required.")
    print(f"Nexus Build Hub listening on 0.0.0.0:{PORT}",flush=True)
    ThreadingHTTPServer(("0.0.0.0",PORT),Handler).serve_forever()
