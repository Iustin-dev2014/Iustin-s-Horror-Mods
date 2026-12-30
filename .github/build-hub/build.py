#!/usr/bin/env python3
"""Allowlisted project build dispatcher. All paths originate from the project catalog."""
from __future__ import annotations
import argparse, json, os, shutil, signal, subprocess, sys, time, uuid, zipfile, threading
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
ARCHIVE=ROOT/".github/scripts/legacy-monster-villager-build.yml"
OUT=ROOT/".github/build-hub/artifacts"
def emit(s): print(s,flush=True)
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
    emit("Validare generatorul istoric Monster Villager.")
    if not ARCHIVE.is_file(): raise RuntimeError("Generatorul istoric nu este disponibil.")
    try:
        import yaml
    except ImportError as exc: raise RuntimeError("PyYAML nu este instalat.") from exc
    doc=yaml.safe_load(ARCHIVE.read_text("utf-8"))
    steps=doc["jobs"]["build"]["steps"]
    runs=[(step.get("name","Legacy generator step"),step["run"]) for step in steps if isinstance(step,dict) and "run" in step]
    if not runs: raise RuntimeError("Nu s-au găsit pași de generare în arhiva originală.")
    env=os.environ.copy()
    java=env.get("JAVA_HOME_17_X64")
    if java:
        env["JAVA_HOME"]=java
        env["PATH"]=str(Path(java)/"bin")+os.pathsep+env.get("PATH","")
    for name,script in runs:
        emit("=== "+name+" ===")
        run(["bash","-e","-o","pipefail","-c",script],ROOT,timeout,env=env)
    jars=list((ROOT/"Java/MonsterVillager/build/libs").glob("*.jar"))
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
    run([gradle,"--no-daemon","clean","test","check","build","runGameTestServer"],folder,timeout,env=env)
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
    run(command,folder,timeout,env=env)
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
