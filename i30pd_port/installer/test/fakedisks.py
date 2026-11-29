"""Stand-in disks for the installers' USB stick maker (run.sh): never a real disk.
The disk list is a JSON file (I30PD_DISKS): [{Number, Name, Size, Bus, Media, Boot, System, Id, Vols: [{Root, Fs, Free}]}],
install.ps1 reads it as it is. This script plays the commands that would change or read a real disk:
  fakedisks.py diskpart <script>       diskpart /s: 'clean ... format fs=fat32' gives the selected disk one FAT32 volume
  fakedisks.py diskutil <args...>      diskutil list|info -plist (XML, like macOS), eraseDisk FAT32 <name> MBRFormat /dev/diskN
Every call is appended to <json>.calls (the diskpart script itself too). A disk's Number N is diskN on the mac side,
its volumes diskNs1.., and the disk with MacSystem (else System) true is what `diskutil info /` names."""
import json, os, plistlib, re, sys

path = os.environ["I30PD_DISKS"]
disks = json.load(open(path, encoding="utf-8"))


def save():
    json.dump(disks, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


def log(line):
    with open(path + ".calls", "a", encoding="utf-8") as f:
        f.write(line + "\n")


def disk(n):
    return next(d for d in disks if d["Number"] == n)


def fat32(d):   # the disk wiped into one FAT32 volume, an empty folder standing for its drive / mount point
    root = os.path.join(os.path.dirname(os.path.abspath(path)), "vol%d" % d["Number"]).replace("\\", "/")
    os.makedirs(root, exist_ok=True)
    for name in os.listdir(root):
        raise SystemExit("fakedisks: %s should be empty after a format" % root)
    d["Vols"] = [{"Root": root, "Fs": "FAT32", "Free": min(d["Size"], 32000 << 20) - (1 << 20)}]
    save()


def plist(obj):
    sys.stdout.buffer.write(plistlib.dumps(obj, fmt=plistlib.FMT_XML))


def info(name):
    if name == "/":
        s = (next((d for d in disks if d.get("MacSystem")), None) or next(d for d in disks if d.get("System")))["Number"]
        return {"DeviceIdentifier": "disk%ds1" % (s + 10), "ParentWholeDisk": "disk%d" % (s + 10), "MountPoint": "/",
                "APFSPhysicalStores": [{"APFSPhysicalStore": "disk%ds2" % s}]}
    m = re.fullmatch(r"(?:/dev/)?disk(\d+)(?:s(\d+))?", name)
    d = disk(int(m[1]))
    if m[2]:
        v = d["Vols"][int(m[2]) - 1]
        fs = {"FAT32": "MS-DOS FAT32", "exFAT": "ExFAT", "NTFS": "NTFS", "": ""}[v["Fs"]]
        return {"DeviceIdentifier": name, "FilesystemPersonality": fs, "MountPoint": v["Root"], "FreeSpace": v["Free"]}
    removable = "Removable" in d["Media"]
    return {"DeviceIdentifier": name, "WholeDisk": True, "BusProtocol": d["Bus"], "Internal": d["Bus"] != "USB",
            "RemovableMedia": removable, "Removable": removable, "VirtualOrPhysical": "Physical",
            "TotalSize": d["Size"], "Size": d["Size"], "MediaName": d["Name"]}


def main():
    tool, args = sys.argv[1], sys.argv[2:]
    if tool == "diskpart":
        text = open(args[0], encoding="ascii").read()
        log("diskpart " + " | ".join(text.split("\n")).strip(" |"))
        n = int(re.search(r"select disk (\d+)", text)[1])
        if "clean" in text and "format fs=fat32" in text:
            fat32(disk(n))
        return
    log("diskutil " + " ".join(args))
    if args[:2] == ["list", "-plist"]:
        ds = [d for d in disks if len(args) < 3 or "disk%d" % d["Number"] == args[2]]
        whole = ["disk%d" % d["Number"] for d in ds]
        parts = ["disk%ds%d" % (d["Number"], i + 1) for d in ds for i in range(len(d.get("Vols") or []))]
        return plist({"AllDisks": sorted(whole + parts), "WholeDisks": whole})
    if args[:2] == ["info", "-plist"]:
        return plist(info(args[2]))
    if args[0] == "eraseDisk" and args[1:4] == ["FAT32", "I30UPDATE", "MBRFormat"]:
        return fat32(disk(int(re.fullmatch(r"/dev/disk(\d+)", args[4])[1])))
    if args[0] == "mount":
        return
    raise SystemExit("fakedisks: unknown diskutil call %s" % args)


main()
