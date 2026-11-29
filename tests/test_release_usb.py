"""release.py and the USB update bundle: made only when My Apps has the USB update and the update key is there, and the
previous release's bundle (downloaded with the other assets) never goes out again. No network, no signing."""
import importlib.util
import tempfile
import unittest
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("release", ROOT / "scripts/release.py")
release = importlib.util.module_from_spec(spec); spec.loader.exec_module(release)


def apk(path, dex):
    with zipfile.ZipFile(path, "w") as z:
        z.writestr("AndroidManifest.xml", b"\x03\x00")
        z.writestr("classes.dex", b"dex\n035\x00" + dex)
    return path


class ReleaseUsbTests(unittest.TestCase):
    def test_skips(self):
        with tempfile.TemporaryDirectory() as tmp:
            t = Path(tmp)
            new = apk(t / "new.apk", b"Lcom/veloster/carplayhub/usb/UsbBundle;\x00")
            old = apk(t / "old.apk", b"Lcom/veloster/carplayhub/HubActivity;\x00")
            self.assertTrue(release.has_usb_update(new))
            self.assertFalse(release.has_usb_update(old))
            tools = {"cert": t / "keys/platform.x509.pem", "aapt2": t / "aapt2"}   # no usb-update-key.pem next to it
            for hub in (old, new, t / "missing.apk"):
                (t / release.BUNDLE).write_bytes(b"the previous release's bundle")
                self.assertIsNone(release.usb_bundle(tools, t, t / "dash.apk", hub))
                self.assertFalse((t / release.BUNDLE).exists(), hub.name)


if __name__ == "__main__":
    unittest.main()
