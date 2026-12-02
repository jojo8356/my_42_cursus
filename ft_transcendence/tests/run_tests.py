#!/usr/bin/env python3
"""Comprehensive test runner for ft_transcendence - 'grandes entreprises' quality."""
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
os.chdir(ROOT)
sys.path.insert(0, ROOT)
os.environ.setdefault("DJANGO_SETTINGS_MODULE", "config.settings")

import django  # noqa: E402

django.setup()

from django.test.utils import get_runner  # noqa: E402
from django.conf import settings  # noqa: E402

# Django's test runner turns DEBUG off by default, but this suite doesn't run
# collectstatic. Keep WhiteNoise in development lookup mode so its missing
# STATIC_ROOT isn't reported as a warning on the first client request.
settings.WHITENOISE_AUTOREFRESH = True


class ProgressTextTestResult(unittest.TextTestResult):
    total_tests = 0
    completed_tests = 0
    last_percentage = 0

    def stopTest(self, test):
        super().stopTest(test)
        cls = type(self)
        cls.completed_tests += 1
        if cls.total_tests <= 0:
            return
        percentage = cls.completed_tests * 100 // cls.total_tests
        if (
            percentage >= cls.last_percentage + 5
            or cls.completed_tests == cls.total_tests
        ):
            test_name = test.id().rsplit(".", 1)[-1]
            print(
                f"FTTRANSCENDENCE_PROGRESS: {percentage}% "
                f"({cls.completed_tests}/{cls.total_tests}) — {test_name}",
                flush=True,
            )
            cls.last_percentage = percentage


class ProgressTestRunner(get_runner(settings)):
    def get_resultclass(self):
        if self.debug_sql or self.pdb:
            return super().get_resultclass()
        return ProgressTextTestResult

    def run_suite(self, suite, **kwargs):
        ProgressTextTestResult.total_tests = suite.countTestCases()
        ProgressTextTestResult.completed_tests = 0
        ProgressTextTestResult.last_percentage = 0
        print(
            f"FTTRANSCENDENCE_PROGRESS: 0% "
            f"(0/{ProgressTextTestResult.total_tests}) — début des tests",
            flush=True,
        )
        return super().run_suite(suite, **kwargs)


def main():
    print("=" * 60)
    print("ft_transcendence test suite")
    print("=" * 60)
    runner = ProgressTestRunner(verbosity=2, interactive=False)
    labels = [
        "tests.test_engine",
        "tests.test_ai",
        "tests.test_connect4",
        "tests.test_bracket",
        "tests.test_accounts",
        "tests.test_games",
        "tests.test_tournaments",
        "tests.test_chat",
        "tests.test_security",
        "tests.test_student_patterns",
    ]
    failures = runner.run_tests(labels)
    print("\n" + "=" * 60)
    if failures:
        print(f"RESULT: {failures} test(s) failed")
    else:
        print("RESULT: all tests passed")
    print("=" * 60)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
