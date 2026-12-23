#!/usr/bin/env python3
"""Build the offline APK snapshot from the repository catalogue, using the same rules as the Android client."""
import hashlib
import json
import re
import shutil
import sys
from pathlib import Path

SAFE = re.compile(r"[A-Za-z0-9_-]{1,80}\Z")
LIMITS = {".webp": 500000, ".opus": 256000, ".png": 50000}
ROOT = Path(__file__).resolve().parents[2]
source = ROOT / "packs"
out = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else ROOT / "app/build/assets"
if out != (ROOT / "app/build/assets").resolve():
    raise SystemExit("Output must be app/build/assets")
def blob(path):
    data = path.read_bytes()
    limit = LIMITS[path.suffix]
    if not 0 < len(data) <= limit:
        raise ValueError(f"Invalid file size: {path}")
    return hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest()

def active(stems, temp):
    permanent = sorted(set(stems) - set(temp))
    keep = max(0, 3 - len(permanent))
    available = list(dict.fromkeys(x for x in temp if x in stems))
    selected = permanent + (available[-keep:] if keep else [])
    if len(selected) > 30: raise ValueError("More than 30 active stickers")
    return selected

configs = []
for folder in source.iterdir():
    if not folder.is_dir() or not SAFE.fullmatch(folder.name):
        continue
    file = folder / "pack.json"
    if not file.is_file():
        continue
    info = json.loads(file.read_text(encoding="utf-8"))
    if info.get("schema") != 1: raise ValueError(f"Unsupported schema: {file}")
    configs.append((info.get("order",1000),folder.name,folder,info))

if not configs or len(configs)>100:
    raise ValueError("Invalid pack count")
packs=[]; ids=set(); total=0
if out.exists(): shutil.rmtree(out)
out.mkdir(parents=True)
for _,_,folder,info in sorted(configs):
    ident=info["identifier"]; name=info["name"]; publisher=info.get("publisher","MemePulse")
    if not SAFE.fullmatch(ident) or ident in ids or not 0<len(name)<=128 or not 0<len(publisher)<=128:
        raise ValueError(f"Invalid pack identity: {folder}")
    ids.add(ident)
    tray=info.get("tray_image_file","tray.png")
    if not re.fullmatch(r"[A-Za-z0-9_-]{1,80}\.png",tray):
        raise ValueError("Invalid tray name")
    temps=info.get("temporary",[])
    if not all(isinstance(v,str) and SAFE.fullmatch(v) for v in temps):
        raise ValueError("Invalid temporary sticker name")
    stems={p.stem for p in folder.glob("*.webp") if p.is_file() and SAFE.fullmatch(p.stem)}
    selected=active(stems,temps)
    if not selected: continue
    dest=out/ident;dest.mkdir()
    parts=[ident,name,publisher,blob(folder/tray)]
    shutil.copyfile(folder/tray,dest/tray);total+=(folder/tray).stat().st_size
    stickers=[]
    for stem in selected:
        image=stem+".webp"; sound=stem+".opus"
        img=folder/image; aud=folder/sound
        item={"image_file":image}
        image_hash=blob(img)
        shutil.copyfile(img,dest/image);total+=img.stat().st_size
        audio_hash=""
        if aud.is_file():
            audio_hash=blob(aud);shutil.copyfile(aud,dest/sound)
            total+=aud.stat().st_size
            item["sound_file"]=sound
        emojis=info.get("emojis",{}).get(stem,["😂"])
        if not 1<=len(emojis)<=3 or not all(isinstance(e,str) and 0<len(e)<=32 for e in emojis):
            raise ValueError(f"Invalid emojis: {stem}")
        item["emojis"]=emojis
        if stem in temps: item["temporary"]=True
        stickers.append(item)
        parts += [stem,image_hash,audio_hash,",".join(emojis)]
    digest=hashlib.sha256(("\n".join(parts)+"\n").encode("utf-8")).hexdigest()
    version=info.get("legacy_version",digest) if digest==info.get("legacy_fingerprint") else digest
    packs.append({"identifier":ident,"name":name,"publisher":publisher,"tray_image_file":tray,
                  "image_data_version":version,"animated_sticker_pack":True,"stickers":stickers})
    print(f"{name}: {len(stickers)} activos ({sum(bool(s.get('temporary')) for s in stickers)} temporales)")
if not packs or total>100*1024*1024:
    raise ValueError("Invalid offline catalogue size")
(out/"contents.json").write_text(json.dumps({"sticker_packs":packs},ensure_ascii=False,indent=2)+"\n",encoding="utf-8")

# Bundle the unmodified official Font Awesome font and its license for offline UI rendering.
shutil.copytree(ROOT / "app/assets/fonts", out / "fonts")
