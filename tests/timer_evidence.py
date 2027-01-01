"""Check signed or local APK audio against the owner's extracted Timer Studio handoff.
With --frames, export Android Canvas samples from TimerTest.endings at 30 fps.
"""
import argparse
import array
import io
import json
from pathlib import Path
import subprocess
import wave
import zipfile

parser = argparse.ArgumentParser()
parser.add_argument("handoff",type=Path)
parser.add_argument("apk")
parser.add_argument("--frames",type=Path)
parser.add_argument("--output",type=Path,default=Path("app/build/timer-evidence"))
args = parser.parse_args()
manifest=json.loads((args.handoff/"sound-manifest.json").read_text())
with zipfile.ZipFile(args.apk) as apk:
    for i,item in enumerate(manifest["sounds"]):
        name=Path(item["file"]).stem
        data=(args.handoff/"sounds"/item["file"]).read_bytes()
        assert apk.read("res/raw/timer_"+name.replace("-","_")+".wav")==data,name
        with wave.open(io.BytesIO(data)) as src:
            assert (src.getnchannels(),src.getframerate(),src.getsampwidth())==(1,48000,2)
            frames=src.getnframes()
            assert abs(frames/48000-item["seconds"])<.001
            peak=max(map(abs,array.array("h",src.readframes(frames))))/32768
            assert abs(peak-item["peak"])<.0001
        delay=manifest["completion_delay_ms"][name]
        print(name,len(data),"bytes, exact match,",delay,"ms")
        if not args.frames:
            continue
        args.output.mkdir(exist_ok=True,parents=True)
        for row in ([5,6] if i==5 else [i]):
            raw=args.frames/("ending-%d.rgba"%row)
            count=raw.stat().st_size//(96*96*4)
            assert count==[132,195,114,126,237,162,207][row]
            dest=args.output/(name+("-bicycle" if row==6 else "")+".mp4")
            # Half-second lead-in. The WAV stays at the supplied studio gain.
            subprocess.run(["ffmpeg","-y","-loglevel","error","-f","rawvideo","-pix_fmt","bgra",
                "-s","96x96","-r","30","-i",str(raw),"-i",str(args.handoff/"sounds"/item["file"]),
                "-af",f"adelay={500+delay},apad","-vf","scale=384:384:flags=lanczos",
                "-threads","2","-vcodec","libx264","-pix_fmt","yuv420p","-crf","14","-c:a","aac",
                "-b:a","128k","-shortest","-movflags","+faststart",str(dest)],check=True)
