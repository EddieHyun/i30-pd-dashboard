"""release.py and the USB update bundle: made only when My Apps has the USB update and the update key is there, and the
previous release's bundle (downloaded with the other assets) never goes out again; the My Apps APK taken from a release
is bundled only when the platform certificate signed it (the whole digest); a stable release tags first and pushes main
and the tag in one atomic push. No network, no signing."""
import importlib.util
import tempfile
import unittest
import zipfile
from pathlib import Path
from types import SimpleNamespace
from unittest import mock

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


def certs(*digests):
    return "".join("Signer #%d certificate DN: CN=Android\nSigner #%d certificate SHA-256 digest: %s\nSigner #%d certificate SHA-1 digest: 27196e38\n"
                   % (i + 1, i + 1, d, i + 1) for i, d in enumerate(digests))


class ReleaseSignerTests(unittest.TestCase):
    def test_whole_digest(self):
        out = [""]
        with mock.patch.object(release, "sh", lambda *a, **k: out[0] if k.get("capture") else 0):
            tools = {"apksigner": "apksigner"}
            out[0] = certs(release.CERT); release.check_signer(tools, "x.apk")
            out[0] = certs(release.CERT.upper()); release.check_signer(tools, "x.apk")
            for bad in (certs(release.CERT[:8] + "0" * 56), certs("0" * 56 + release.CERT[:8]), certs(release.CERT, "0" * 64), certs(),
                        "Signer #1 certificate DN: CN=" + release.CERT + "\nSigner #1 certificate SHA-256 digest: " + "0" * 64 + "\n"):
                out[0] = bad
                with self.assertRaises(SystemExit, msg=bad):
                    release.check_signer(tools, "x.apk")

    def test_hub_checked_before_bundling(self):
        with tempfile.TemporaryDirectory() as tmp:
            t = Path(tmp); (t / "keys").mkdir(); (t / "keys/usb-update-key.pem").write_bytes(b"key")
            hub = apk(t / "hub.apk", b"Lcom/veloster/carplayhub/usb/UsbBundle;\x00")
            tools = {"cert": t / "keys/platform.x509.pem", "aapt2": t / "aapt2", "apksigner": "apksigner"}
            calls = []
            with mock.patch.object(release, "sh", lambda *a, **k: calls.append("bundle") or 0), \
                    mock.patch.object(release, "check_signer", lambda tools, apk: calls.append("check " + Path(apk).name), create=True):
                self.assertEqual(release.usb_bundle(tools, t, t / "dash.apk", hub), t / release.BUNDLE)
            self.assertEqual(calls, ["check hub.apk", "bundle"])
            del calls[:]
            with mock.patch.object(release, "sh", lambda *a, **k: calls.append("bundle") or 0), \
                    mock.patch.object(release, "check_signer", mock.Mock(side_effect=SystemExit("another signer")), create=True):
                with self.assertRaises(SystemExit):
                    release.usb_bundle(tools, t, t / "dash.apk", hub)
            self.assertEqual(calls, [])


class StablePushTests(unittest.TestCase):
    def run_stable(self, tmp, push_rc):
        t = Path(tmp); (t / "notes.md").write_text("notes {{SIGN}}", encoding="utf-8"); (t / "out").mkdir()
        calls = []

        def sh(*a, **k):
            calls.append([str(x) for x in a])
            return "" if k.get("capture") else push_rc if a[:2] == ("git", "push") else 0

        def build(tools, out, name):
            (out / release.DASH).write_bytes(b"apk")
            return out / release.DASH

        with mock.patch.object(release, "sh", sh), mock.patch.object(release, "preflight", lambda ref: None), \
                mock.patch.object(release, "tools", lambda: {}), mock.patch.object(release, "latest_tag", lambda: "v1.2.3"), \
                mock.patch.object(release, "build", build), mock.patch.object(release, "usb_bundle", lambda *a: None), mock.patch.object(release.fontpack, "build", lambda out: None), \
                mock.patch.object(release.tempfile, "mkdtemp", lambda prefix: str(t / "out")), \
                mock.patch.object(release.urllib.request, "urlopen", lambda url: SimpleNamespace(read=lambda: b"apk")):
            try:
                release.stable(SimpleNamespace(version=None, notes=str(t / "notes.md"), asset=None, title=None, publish=True))
                return calls, None
            except SystemExit as e:
                return calls, e

    def test_tag_first_one_atomic_push(self):
        with tempfile.TemporaryDirectory() as tmp:
            calls, stopped = self.run_stable(tmp, 0)
        self.assertIsNone(stopped)
        git = [c for c in calls if c[0] == "git"]
        self.assertEqual(git, [["git", "tag", "v1.2.4"], ["git", "push", "--atomic", "origin", "HEAD:refs/heads/main", "refs/tags/v1.2.4"]])
        self.assertLess(calls.index(git[1]), [c[:3] for c in calls].index(["gh", "release", "create"]))

    def test_failed_push_publishes_nothing(self):
        with tempfile.TemporaryDirectory() as tmp:
            calls, stopped = self.run_stable(tmp, 1)
        self.assertIsNotNone(stopped)
        self.assertEqual([c for c in calls if c[0] == "git"][-1], ["git", "tag", "-d", "v1.2.4"])   # the same command can run again
        self.assertNotIn(["gh", "release", "create"], [c[:3] for c in calls])


if __name__ == "__main__":
    unittest.main()
