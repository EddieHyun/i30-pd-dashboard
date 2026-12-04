"""verify_release.py: a release.json that lists no APKs is a failure, not a pass. No network, no Android."""
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("verify_release", ROOT / "scripts/verify_release.py")
verify = importlib.util.module_from_spec(spec); spec.loader.exec_module(verify)


class VerifyReleaseTests(unittest.TestCase):
    def test_no_apks_fails(self):
        real = verify.ROOT
        try:
            for manifest in ({"apks": []}, {}, {"apks": None}, {"apks": "x"}):
                with tempfile.TemporaryDirectory() as tmp:
                    verify.ROOT = Path(tmp)
                    (verify.ROOT / "release.json").write_text(json.dumps(manifest), encoding="utf-8")
                    with self.assertRaisesRegex(ValueError, "no APKs", msg=str(manifest)):
                        verify.main()
        finally:
            verify.ROOT = real


if __name__ == "__main__":
    unittest.main()
