"""Version selection and publishing rules for GitHub Releases."""

import unittest
from contextlib import chdir
from pathlib import Path
from tempfile import TemporaryDirectory

import artifact


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        self.enterContext(chdir(self.enterContext(TemporaryDirectory())))
        self.targets = {
            "1.20.1": ("forge-1-20-1", 17, "15.0.0"),
            "1.21.1": ("neoforge-1-21-1", 21, "19.0.0"),
            "26.1.2": ("neoforge-26-1-2", 25, "26.0.0"),
        }
        for mc, (module, java, version) in self.targets.items():
            Path(module).mkdir()
            Path(module, "gradle.properties").write_text(
                f"minecraft_version={mc}\njava_version={java}\nmod_version={version}\n"
                f"ae2_version={version.split('.')[0]}.1.2\nmyotus_version=1.0.0\n")

    def test_target_and_jar(self):
        for mc, (module, java, base) in self.targets.items():
            self.assertEqual(artifact.select(module, "")["mod_version"], base)
            for prefix in ("", "v"):
                for suffix in ("", "-hotfix", "-hotfix12"):
                    version = f"{mc}-{base}{suffix}"
                    with self.subTest(tag=prefix + version):
                        target = artifact.select("", prefix + version)
                        self.assertEqual(target["module"], module)
                        self.assertEqual(target["loader"], module.split("-")[0])
                        self.assertEqual(target["java"], str(java))
                        self.assertEqual(target["jar"], f"ReverseTerminal-{version}.jar")
                        self.assertEqual(target["version"], version)
                        self.assertEqual(target["mod_version"], base + suffix)

    def test_reject_invalid_targets(self):
        for tag in ("", "v15.0.0", "1.20.1-0.7.1", "1.21.1-19.0.0-rc1", "v26.1.2-26.0.0-hotfixA",
                    "1.21.2-19.0.0", "v1.20.1-15.0.0/extra", "1.20.1-19.0.0", "v26.1.2-15.0.0"):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                artifact.select("", tag)
        with self.assertRaises(ValueError):
            artifact.select("forge-1-20-1", "v1.20.1-15.0.0")

    def test_patch_versions_are_independent(self):
        props = Path("neoforge-1-21-1/gradle.properties")
        props.write_text(props.read_text().replace("mod_version=19.0.0", "mod_version=19.0.1"))
        self.assertEqual(artifact.select("", "v1.21.1-19.0.1")["mod_version"], "19.0.1")
        self.assertEqual(artifact.select("", "v1.20.1-15.0.0")["mod_version"], "15.0.0")
        self.assertEqual(artifact.select("", "v26.1.2-26.0.0")["mod_version"], "26.0.0")
        with self.assertRaises(ValueError):
            artifact.select("", "v1.21.1-19.0.0")

    def test_major_must_match_ae2(self):
        props = Path("forge-1-20-1/gradle.properties")
        props.write_text(props.read_text().replace("mod_version=15.0.0", "mod_version=19.0.0"))
        with self.assertRaises(ValueError):
            artifact.select("forge-1-20-1", "")

    def test_snapshots_are_for_checks_only(self):
        props = Path("forge-1-20-1/gradle.properties")
        props.write_text(props.read_text().replace("15.0.0", "15.0.0-SNAPSHOT"))
        self.assertEqual(artifact.select("forge-1-20-1", "")["mod_version"], "15.0.0-SNAPSHOT")
        with self.assertRaises(ValueError):
            artifact.select("", "v1.20.1-15.0.0-SNAPSHOT")
        props = Path("neoforge-1-21-1/gradle.properties")
        props.write_text(props.read_text().replace("1.0.0", "1.0.0-SNAPSHOT"))
        with self.assertRaises(ValueError):
            artifact.select("", "v1.21.1-19.0.0")

    def test_only_published_releases_can_stage_notes(self):
        target = artifact.select("", "v1.20.1-15.0.0")
        Path("CHANGELOG.md").write_text("available")
        for event in ({"ref": "refs/tags/v1.20.1-15.0.0", "created": True},
                      {"action": "created", "release": {"body": "draft"}},
                      {"action": "edited", "release": {"body": "edit"}}):
            with self.subTest(event=event), self.assertRaises(ValueError):
                artifact.release_notes(target, event)

    def test_release_notes_precedence(self):
        target = artifact.select("", "v1.20.1-15.0.0")
        published = {"action": "published", "release": {"body": None}}
        with self.assertRaises(ValueError):
            artifact.release_notes(target, published)
        Path("CHANGELOG.md").write_text("fallback")
        directory = Path("docs/releases")
        directory.mkdir(parents=True)
        (directory / "15.0.0.md").write_text("  ")
        self.assertEqual(artifact.release_notes(target, published), "fallback")
        (directory / "15.0.0.md").write_text("shared")
        self.assertEqual(artifact.release_notes(target, published), "shared")
        (directory / "1.20.1-15.0.0.md").write_text("Forge")
        self.assertEqual(artifact.release_notes(target, published), "Forge")
        published["release"]["body"] = "manual"
        self.assertEqual(artifact.release_notes(target, published), "manual")
