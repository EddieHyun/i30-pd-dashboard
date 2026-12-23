"""The two engine synthesizers' native library (shared/native) into apps/dashboard/jniLibs, with the Android NDK r23c.
The .so files are committed, so nothing else (CI, scripts/build.py) needs an NDK; SOURCES.sha256 there says which sources they
were made from and tests/test_native.py fails when the sources changed without a new build.
  python scripts/build_native.py [--ndk FOLDER]   (default: ANDROID_NDK_HOME)
  python scripts/build_native.py --cli FOLDER     tests/native/cli.c for a device (armeabi-v7a, arm64-v8a), nothing committed"""
import argparse,hashlib,os,pathlib,subprocess,sys
ROOT=pathlib.Path(__file__).resolve().parent.parent;SRC=ROOT/"shared/native";OUT=ROOT/"apps/dashboard/jniLibs";LIB="libi30synth.so"
C=["synth_a.c","synth_b.c","fx.c","lap.c","rig.c"]
FLAGS=["-O3","-ffast-math","-fno-finite-math-only","-fPIC","-Wall","-Wextra","-ffile-prefix-map=%s=."%ROOT]
# fx.c also needs -ffinite-math-only: clang leaves 32-bit NEON loops scalar without it (rig.c needs its NaNs: "no value")
# arm64 goes into the phone app too: Android 15+ phones with 16 KB pages open only a 16 KB aligned library
# Android 4.2 (API 17) has no DT_GNU_HASH; a 32-bit CPU without NEON plays the old sounds (fx_neon, SynthRig.there)
ABI={"armeabi-v7a":["--target=armv7a-linux-androideabi16","-march=armv7-a","-mfpu=neon","-mfloat-abi=softfp","-marm"],"arm64-v8a":["--target=aarch64-linux-android21"]}
def sources():
    """One hash over every source, line ends as in the repo."""
    h=hashlib.sha256()
    for p in sorted(SRC.glob("*.[ch]")):h.update(p.name.encode()+b"\0"+p.read_bytes().replace(b"\r\n",b"\n"))
    return h.hexdigest()
def main():
    a=argparse.ArgumentParser();a.add_argument("--ndk",default=os.environ.get("ANDROID_NDK_HOME",""));a.add_argument("--cli");a=a.parse_args()
    cc=next(iter(pathlib.Path(a.ndk).glob("toolchains/llvm/prebuilt/*/bin/clang*")),None) if a.ndk else None
    if not cc:sys.exit("no NDK: --ndk or ANDROID_NDK_HOME")
    cc=cc.with_name("clang.exe" if os.name=="nt" else "clang");tmp=ROOT/"build/native";tmp.mkdir(parents=True,exist_ok=True)
    for abi,t in ABI.items():
        def obj(p,*more):
            o=tmp/(p.stem+"."+abi+".o");subprocess.run([str(cc),*t,*FLAGS,*more,"-c",str(p),"-o",str(o)],check=True);return str(o)
        o=[obj(SRC/c,*(["-ffinite-math-only"] if c=="fx.c" else [])) for c in C if not (a.cli and c=="rig.c")]
        if a.cli:
            pathlib.Path(a.cli).mkdir(parents=True,exist_ok=True);subprocess.run([str(cc),*t,"-pie",*o,obj(ROOT/"tests/native/cli.c","-Wno-unused-result"),"-lm","-o",str(pathlib.Path(a.cli)/("cli-"+abi))],check=True);continue
        d=OUT/abi;d.mkdir(parents=True,exist_ok=True)
        subprocess.run([str(cc),*t,"-shared","-s","-static-libgcc","-Wl,-soname,"+LIB,"-Wl,--hash-style=both","-Wl,--no-undefined","-Wl,--build-id=none",*(["-Wl,-z,max-page-size=16384"] if abi=="arm64-v8a" else []),*o,obj(SRC/"jni.c","-Wno-unused-parameter"),"-lm","-o",str(d/LIB)],check=True)
        print(abi,(d/LIB).stat().st_size)
    if not a.cli:(OUT/"SOURCES.sha256").write_text(sources()+"\n",newline="\n")
if __name__=="__main__":main()
