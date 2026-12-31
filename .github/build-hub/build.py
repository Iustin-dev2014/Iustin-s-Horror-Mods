#!/usr/bin/env python3
"""Allowlisted project build dispatcher. All paths originate from the project catalog."""
from __future__ import annotations
import argparse, json, os, shutil, signal, subprocess, sys, time, uuid, zipfile, threading
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
ARCHIVE=ROOT/".github/scripts/legacy-monster-villager-build.yml"
OUT=ROOT/".github/build-hub/artifacts"
def emit(s): print(s,flush=True)
def gradle_as_root(gradle: str, *arguments: str, env=None) -> list[str]:
    """Run Gradle with the same non-interactive root identity as Root Terminal."""
    source = os.environ.copy() if env is None else env
    names = ("PATH", "JAVA_HOME", "TERM", "CI", "NO_COLOR", "CLICOLOR", "CLICOLOR_FORCE", "FORCE_COLOR")
    root_env = [name + "=" + source[name] for name in names if name in source]
    return ["sudo", "-n", "/usr/bin/env", *root_env, gradle, *arguments]

def run(command,cwd,timeout,env=None):
    emit("$ "+" ".join(command))
    p=subprocess.Popen(command,cwd=cwd,env=env,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,start_new_session=False)
    timed_out=threading.Event()
    def terminate():
        timed_out.set()
        try: os.killpg(os.getpgid(p.pid),signal.SIGKILL)
        except ProcessLookupError: pass
    watchdog=threading.Timer(timeout,terminate)
    watchdog.daemon=True
    watchdog.start()
    try:
        for line in iter(p.stdout.readline,""):
            emit(line.rstrip())
        code=p.wait()
    finally:
        watchdog.cancel()
    if timed_out.is_set(): raise TimeoutError("Build timeout reached.")
    if code: raise RuntimeError(f"Command exited with status {code}.")
def build_monster(timeout):
    folder=ROOT/"Java/MonsterVillager"
    if not (folder/"build.gradle").is_file(): raise RuntimeError("Java/MonsterVillager/build.gradle lipsește.")
    env=os.environ.copy()
    java=env.get("JAVA_HOME_17_X64")
    if java:
        env["JAVA_HOME"]=java
        env["PATH"]=str(Path(java)/"bin")+os.pathsep+env.get("PATH","")
    emit("Generare texturi Monster Villager.")
    run(["python3","tools/generate_textures.py"],folder,timeout,env=env)
    requirements=folder/"tools/requirements.txt"
    try:
        import PIL  # noqa: F401
    except ImportError:
        emit("Instalare Pillow pentru artwork-ul Field Manual.")
        run(["python3","-m","pip","install","--disable-pip-version-check","-r",str(requirements)],ROOT,timeout,env=env)
    emit("Generare Field Manual și resurse grafice.")
    run(["python3","tools/generate_field_manual.py"],folder,timeout,env=env)
    gradle=shutil.which("gradle")
    if not gradle: raise RuntimeError("Gradle 8.8 nu este instalat.")
    emit("Compilare directă din Java/MonsterVillager.")
    run(gradle_as_root(gradle,"--no-daemon","clean","build","--stacktrace",env=env),folder,timeout,env=env)
    jars=list((folder/"build/libs").glob("*.jar"))
    if not jars: raise RuntimeError("Gradle nu a produs niciun JAR.")
    OUT.mkdir(exist_ok=True)
    target=OUT/("MonsterVillager-"+time.strftime("%Y%m%d-%H%M%S")+".jar")
    shutil.copy2(max(jars,key=lambda p:p.stat().st_mtime),target)
    emit("Artifact: "+str(target.relative_to(ROOT)))

def build_watcher(timeout):
    folder=ROOT/"Java/TheWatcher"
    if not (folder/"build.gradle").is_file(): raise RuntimeError("The Watcher nu are build.gradle.")
    java=os.environ.get("JAVA_HOME_17_X64")
    env=os.environ.copy()
    if java: env["JAVA_HOME"]=java; env["PATH"]=str(Path(java)/"bin")+os.pathsep+env.get("PATH","")
    gradle=shutil.which("gradle")
    if not gradle: raise RuntimeError("Gradle nu este instalat.")
    revision=subprocess.run(["git","rev-parse","--short=12","HEAD"],cwd=ROOT,text=True,capture_output=True,check=True).stdout.strip()
    branch=subprocess.run(["git","branch","--show-current"],cwd=ROOT,text=True,capture_output=True,check=True).stdout.strip()
    emit(f"Checkout verificat: branch={branch or '(detached HEAD)'} commit={revision}")
    run(gradle_as_root(gradle,"--no-daemon","clean","test","check","build","runGameTestServer","--stacktrace",env=env),folder,timeout,env=env)
    jars=list((folder/"build/libs").glob("*.jar"))
    if not jars: raise RuntimeError("Build-ul The Watcher nu a produs JAR.")
    OUT.mkdir(exist_ok=True)
    target=OUT/("TheWatcher-"+time.strftime("%Y%m%d-%H%M%S")+".jar")
    shutil.copy2(max(jars,key=lambda p:p.stat().st_mtime),target)
    emit("Artifact: "+str(target.relative_to(ROOT)))
def build_generic(project_id,timeout):
    catalog={"java-example-forge-mod":"Java/ExampleForgeMod","java-example-fabric-mod":"Java/ExampleFabricMod","java-example-server-plugin":"Java/ExampleServerPlugin"}
    rel=catalog.get(project_id)
    if not rel: raise RuntimeError("Acest proiect nu este activat în catalogul de build.")
    folder=ROOT/rel
    wrapper=folder/("gradlew.bat" if os.name=="nt" else "gradlew")
    if wrapper.is_file():
        wrapper.chmod(wrapper.stat().st_mode|0o111)
        command=[str(wrapper),"--no-daemon","build"]
    elif shutil.which("gradle"): command=["gradle","--no-daemon","build"]
    else: raise RuntimeError("Nu există Gradle wrapper sau Gradle instalat.")
    env=os.environ.copy()
    java=env.get("JAVA_HOME_21_X64")
    if java:
        env["JAVA_HOME"]=java
        env["PATH"]=str(Path(java)/"bin")+os.pathsep+env.get("PATH","")
    run(gradle_as_root(command[0],*command[1:],env=env),folder,timeout,env=env)
    candidates=list((folder/"build/libs").glob("*.jar"))
    if not candidates: raise RuntimeError("Build-ul nu a produs un JAR.")
    OUT.mkdir(exist_ok=True); target=OUT/(folder.name+"-"+time.strftime("%Y%m%d-%H%M%S")+".jar")
    shutil.copy2(max(candidates,key=lambda p:p.stat().st_mtime),target)
    emit("Artifact: "+str(target.relative_to(ROOT)))
def build_bedrock(project_id,timeout):
    catalog={"bedrock-exampleaddon":"Bedrock/ExampleAddon","bedrock-examplebehaviorpack":"Bedrock/ExampleBehaviorPack","bedrock-exampleresourcepack":"Bedrock/ExampleResourcePack"}
    rel=catalog.get(project_id)
    if not rel: raise RuntimeError("Pack-ul Bedrock nu este activat în catalog.")
    folder=ROOT/rel; manifest=folder/"manifest.json"
    if not manifest.is_file(): raise RuntimeError("manifest.json lipsește. Acest pack nu poate fi validat sau împachetat.")
    data=json.loads(manifest.read_text("utf-8"))
    if not data.get("header",{}).get("uuid"): raise RuntimeError("UUID header invalid.")
    uuids=set()
    for module in data.get("modules",[]):
        value=module.get("uuid")
        if not value: raise RuntimeError("Un modul nu are UUID.")
        uuid.UUID(value)
        if value in uuids: raise RuntimeError("UUID duplicat în module.")
        uuids.add(value)
    emit("Validare manifest Bedrock reușită. Nu există un compilator universal pentru pack-uri; se creează arhiva de distribuție.")
    OUT.mkdir(exist_ok=True); target=OUT/(folder.name+"-"+time.strftime("%Y%m%d-%H%M%S")+".mcpack")
    with zipfile.ZipFile(target,"w",zipfile.ZIP_DEFLATED) as z:
        for p in folder.rglob("*"):
            if p.is_file() and "build" not in p.parts: z.write(p,p.relative_to(folder).as_posix())
    emit("Artifact: "+str(target.relative_to(ROOT)))
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--project",required=True)
    parser.add_argument("--timeout",type=int,default=1800)
    args=parser.parse_args(); timeout=max(30,min(300*60,args.timeout))
    OUT.mkdir(exist_ok=True)
    if args.project=="monster-villager": build_monster(timeout)
    elif args.project=="the-watcher": build_watcher(timeout)
    elif args.project.startswith("java-"): build_generic(args.project,timeout)
    elif args.project.startswith("bedrock-"): build_bedrock(args.project,timeout)
    else: raise RuntimeError("Project ID not allowlisted.")
if __name__=="__main__":
    try: main()
    except Exception as exc:
        emit("BUILD FAILED: "+str(exc)); sys.exit(1)
