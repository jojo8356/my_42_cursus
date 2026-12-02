#!/usr/bin/env python3
"""Compile and run deterministic contract tests for Piscine Java Modules 00-04."""

from __future__ import annotations

import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA_ROOT = ROOT / "java"
PROBES = ROOT / "tests" / "java"

# run_all_test.sh uses LC_ALL=C for reproducibility, but the JVM uses its
# native locale to decode the current directory. Use UTF-8 for javac/java so
# checkouts under paths such as "Téléchargements" remain addressable.
JAVA_ENV = os.environ.copy()
JAVA_ENV["LC_ALL"] = "C.UTF-8"


def run_jvm(command, **kwargs):
    return subprocess.run(command, env=JAVA_ENV, **kwargs)


class JavaCourseTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.javac = shutil.which("javac")
        cls.java = shutil.which("java")
        if not cls.javac or not cls.java:
            raise unittest.SkipTest("A full JDK (javac and java) is required")
        cls.temp = tempfile.TemporaryDirectory(prefix="piscine-java-tests-")
        cls.build_root = Path(cls.temp.name) / "classes"
        cls.build_root.mkdir()
        cls.builds: dict[tuple[str, str], Path] = {}

    @classmethod
    def tearDownClass(cls) -> None:
        if hasattr(cls, "temp"):
            cls.temp.cleanup()

    def compile(self, module: str, exercise: str) -> Path:
        key = (module, exercise)
        if key in self.builds:
            return self.builds[key]
        source_dir = JAVA_ROOT / module / exercise
        output = self.build_root / module / exercise
        output.mkdir(parents=True)
        sources = sorted(source_dir.rglob("*.java"))
        self.assertTrue(sources, f"No Java sources in {source_dir}")
        command = [self.javac, "-encoding", "UTF-8", "-Xlint:all", "-d", str(output)]
        # Relative source arguments avoid passing a possibly non-ASCII checkout
        # path to javac when the parent runner forces LC_ALL=C.
        command.extend(source.relative_to(ROOT).as_posix() for source in sources)
        result = run_jvm(command, text=True, capture_output=True, cwd=ROOT,
                          timeout=60)
        self.assertEqual(result.returncode, 0,
                         f"javac failed for {module}/{exercise}:\n{result.stderr}")
        self.builds[key] = output
        return output

    def run_class(self, module: str, exercise: str, class_name: str, *args: str,
                  stdin: str = "", cwd: Path | None = None,
                  timeout: int = 20) -> subprocess.CompletedProcess[str]:
        classes = self.compile(module, exercise)
        return run_jvm([self.java, "-cp", str(classes), class_name, *args],
                       input=stdin, text=True, capture_output=True,
                       cwd=cwd, timeout=timeout)

    def run_program(self, module: str, exercise: str, *args: str,
                    stdin: str = "", cwd: Path | None = None,
                    timeout: int = 20) -> subprocess.CompletedProcess[str]:
        return self.run_class(module, exercise, "Program", *args,
                              stdin=stdin, cwd=cwd, timeout=timeout)

    def run_probe(self, module: str, exercise: str, probe_name: str) -> str:
        classes = self.compile(module, exercise)
        source = PROBES / probe_name
        result = run_jvm([self.javac, "-encoding", "UTF-8", "-Xlint:all",
                          "-cp", str(classes), "-d", str(classes),
                          source.relative_to(ROOT).as_posix()],
                         text=True, capture_output=True, cwd=ROOT, timeout=60)
        self.assertEqual(result.returncode, 0, result.stderr)
        run = run_jvm([self.java, "-cp", str(classes), Path(probe_name).stem],
                      text=True, capture_output=True, timeout=20)
        self.assertEqual(run.returncode, 0, run.stderr)
        return run.stdout.strip()

    def test_module00_ex00_digit_sum(self) -> None:
        result = self.run_program("Module00", "ex00")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout, "42\n")

    def test_module00_ex01_prime_and_iteration_count(self) -> None:
        for value, expected in [("169", "false 12\n"), ("113", "true 10\n"),
                                ("42", "false 1\n"), ("2", "true 1\n")]:
            with self.subTest(value=value):
                result = self.run_program("Module00", "ex01", stdin=value + "\n")
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual(result.stdout, expected)
        for value in ("-100", "0", "1", "not-an-int"):
            with self.subTest(invalid=value):
                result = self.run_program("Module00", "ex01", stdin=value + "\n")
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("IllegalArgument", result.stderr)

    def test_module00_ex02_coffee_stream(self) -> None:
        result = self.run_program("Module00", "ex02",
                                  stdin="198131\n12901212\n11122\n42\n")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout, "Count of coffee-request : 2\n")

    def test_module00_ex03_order_and_statistics(self) -> None:
        data = ("Week 1\n4 5 2 4 2\nWeek 2\n7 7 7 7 6\n"
                "Week 3\n4 3 4 9 8\nWeek 4\n9 9 4 6 7\n42\n")
        result = self.run_program("Module00", "ex03", stdin=data)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout,
                         "Week 1 ==>\nWeek 2 ======>\nWeek 3 ===>\nWeek 4 ====>\n")
        invalid = self.run_program("Module00", "ex03",
                                   stdin="Week 2\n4 4 4 4 4\n42\n")
        self.assertNotEqual(invalid.returncode, 0)
        self.assertIn("IllegalArgument", invalid.stderr)

    def test_module00_ex04_frequency_ties_and_scaling(self) -> None:
        result = self.run_program("Module00", "ex04", stdin="aaabbc\n")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout.splitlines()[-1], "a b c")
        tied = self.run_program("Module00", "ex04", stdin="ba\n")
        self.assertEqual(tied.stdout.splitlines()[-1], "a b")
        many = self.run_program("Module00", "ex04", stdin="A" * 36 + "B" * 35 + "C" * 27 + "\n")
        self.assertEqual(many.stdout.splitlines()[-1], "A B C")
        self.assertEqual(many.stdout.splitlines()[0].strip(), "36")
        self.assertIn("35", many.stdout.splitlines()[1])

    def test_module00_ex05_four_week_schedule_and_attendance(self) -> None:
        data = ("John\nMike\n.\n2 MO\n4 WE\n.\n"
                "Mike 2 28 NOT_HERE\nJohn 4 9 HERE\nMike 4 9 HERE\n.\n")
        result = self.run_program("Module00", "ex05", stdin=data)
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = result.stdout.splitlines()
        self.assertEqual(lines[0],
                         "4:00 WE 2| 2:00 MO 7| 4:00 WE 9| 2:00 MO 14| "
                         "4:00 WE 16| 2:00 MO 21| 4:00 WE 23| 2:00 MO 28|")
        self.assertTrue(lines[1].startswith("John | | 1|"))
        self.assertTrue(lines[2].endswith("-1|"))
        self.assertIn("1|", lines[2])

    def test_module01_ex02_array_growth_and_bounds(self) -> None:
        self.assertEqual(self.run_probe("Module01", "ex02",
                                        "Module01Ex02Contract.java"),
                         "Module01 ex02 OK")

    def test_module01_ex03_linked_list_edges(self) -> None:
        self.assertEqual(self.run_probe("Module01", "ex03",
                                        "Module01Ex03Contract.java"),
                         "Module01 ex03 OK")

    def test_module01_ex04_transfer_integrity_and_failure_atomicity(self) -> None:
        self.assertEqual(self.run_probe("Module01", "ex04",
                                        "Module01Ex04Contract.java"),
                         "Module01 ex04 OK")

    def test_module02_ex00_signatures_and_unknown_file(self) -> None:
        build = self.compile("Module02", "ex00")
        work = Path(self.temp.name) / "signatures-work"
        work.mkdir()
        shutil.copy(JAVA_ROOT / "Module02" / "ex00" / "signatures.txt", work)
        png = work / "renamed.data"
        png.write_bytes(bytes.fromhex("89 50 4E 47 0D 0A 1A 0A") + b"payload")
        unknown = work / "unknown.bin"
        unknown.write_bytes(b"no known magic")
        result = run_jvm([self.java, "-cp", str(build), "Program"],
                         input=f"{png}\n{unknown}\n42\n", text=True,
                         capture_output=True, cwd=work, timeout=20)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout, "PROCESSED\nUNDEFINED\n")
        self.assertEqual((work / "result.txt").read_text(), "PNG\n")

    def test_module02_ex01_cosine_and_dictionary(self) -> None:
        build = self.compile("Module02", "ex01")
        work = Path(self.temp.name) / "words-work"
        work.mkdir()
        first, second = work / "a.txt", work / "b.txt"
        first.write_text("aaa bba bba a ccc", encoding="utf-8")
        second.write_text("bba a a a bb xxx", encoding="utf-8")
        result = run_jvm([self.java, "-cp", str(build), "Program",
                          str(first), str(second)], text=True,
                         capture_output=True, cwd=work, timeout=20)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout, "Similarity = 0.55\n")
        self.assertEqual((work / "dictionary.txt").read_text().splitlines(),
                         ["a", "aaa", "bb", "bba", "ccc", "xxx"])

    def test_module02_ex02_file_manager_move_and_navigation(self) -> None:
        build = self.compile("Module02", "ex02")
        work = Path(self.temp.name) / "files-work"
        (work / "folder1").mkdir(parents=True)
        (work / "folder2").mkdir()
        (work / "folder1" / "a.txt").write_text("abc", encoding="utf-8")
        result = run_jvm([self.java, "-cp", str(build), "Program",
                          f"--current-folder={work}"],
                         input="ls\ncd folder1\nmv a.txt renamed.txt\n"
                               "mv renamed.txt ../folder2\ncd ../folder2\nls\nexit\n",
                         text=True, capture_output=True, timeout=20)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue((work / "folder2" / "renamed.txt").exists())
        self.assertIn("renamed.txt 1 KB", result.stdout)
        self.assertIn(str(work / "folder1"), result.stdout)
        self.assertIn(str(work / "folder2"), result.stdout)

    def test_module03_ex00_threads_finish_before_main(self) -> None:
        result = self.run_program("Module03", "ex00", "--count=7", timeout=20)
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = result.stdout.splitlines()
        self.assertEqual(lines.count("Egg"), 7)
        self.assertEqual(lines.count("Hen"), 7)
        self.assertEqual(lines[-7:], ["Human"] * 7)
        self.assertEqual(len(lines), 21)

    def test_module03_ex01_strict_alternation(self) -> None:
        result = self.run_program("Module03", "ex01", "--count=50", timeout=20)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout.splitlines(), ["Egg", "Hen"] * 50)

    def test_module03_ex02_partition_and_sum(self) -> None:
        result = self.run_program("Module03", "ex02", "--arraySize=103",
                                  "--threadsCount=8", timeout=20)
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = result.stdout.splitlines()
        expected = int(lines[0].split(": ", 1)[1])
        by_threads = int(lines[-1].split(": ", 1)[1])
        self.assertEqual(expected, by_threads)
        ranges: list[tuple[int, int]] = []
        for line in lines[1:-1]:
            match = re.fullmatch(r"Thread (\d+): from (\d+) to (\d+) sum is (\d+)", line)
            self.assertIsNotNone(match, line)
            _, start, end, _ = match.groups()
            ranges.append((int(start), int(end)))
        self.assertEqual(len(ranges), 8)
        covered = [index for start, end in ranges for index in range(start, end + 1)]
        self.assertEqual(sorted(covered), list(range(103)))

    def test_module03_ex03_worker_pool_downloads_each_local_url_once(self) -> None:
        work = Path(self.temp.name) / "download-work"
        work.mkdir()
        sources = []
        for index in range(6):
            source = work / f"source-{index}.txt"
            source.write_text(f"payload-{index}", encoding="utf-8")
            sources.append(source)
        (work / "files_urls.txt").write_text(
            "\n".join(source.as_uri() for source in sources) + "\n", encoding="utf-8")
        build = self.compile("Module03", "ex03")
        result = run_jvm([self.java, "-cp", str(build), "Program",
                          "--threadsCount=3"], text=True,
                         capture_output=True, cwd=work, timeout=30)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout.count("start download file number"), 6)
        self.assertEqual(result.stdout.count("finish download file number"), 6)
        downloaded = sorted((work / "downloads").iterdir())
        self.assertEqual(len(downloaded), 6)
        self.assertEqual(sorted(path.read_text(encoding="utf-8") for path in downloaded),
                         [f"payload-{index}" for index in range(6)])

    def test_module04_ex00_bmp_render_dimensions_and_input_validation(self) -> None:
        image = (JAVA_ROOT / "Module04" / "ex01" / "ImagesToChar"
                 / "src" / "resources" / "image.bmp")
        image_arg = image.relative_to(ROOT).as_posix()
        result = self.run_class("Module04", "ex00", "fr._42.printer.app.Main",
                                ".", "0", image_arg, cwd=ROOT)
        self.assertEqual(result.returncode, 0, result.stderr)
        rows = result.stdout.splitlines()
        self.assertEqual(len(rows), 16)
        self.assertTrue(all(len(row) == 16 for row in rows))
        self.assertTrue(set("".join(rows)).issubset({".", "0"}))
        invalid = self.run_class("Module04", "ex00", "fr._42.printer.app.Main",
                                 ".", "0", image_arg + ".missing", cwd=ROOT)
        self.assertNotEqual(invalid.returncode, 0)
        self.assertIn("Cannot render image", invalid.stderr)

    def test_module04_ex01_jar_app_loads_image_from_classpath(self) -> None:
        build = self.compile("Module04", "ex01")
        resources = (JAVA_ROOT / "Module04" / "ex01" / "ImagesToChar"
                     / "src" / "resources")
        shutil.copytree(resources, build / "resources")
        result = self.run_class("Module04", "ex01", "fr._42.printer.app.Main")
        self.assertEqual(result.returncode, 0, result.stderr)
        rows = result.stdout.splitlines()
        self.assertEqual(len(rows), 16)
        self.assertTrue(all(len(row) == 16 for row in rows))


if __name__ == "__main__":
    unittest.main(verbosity=2)
