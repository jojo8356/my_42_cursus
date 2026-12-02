# Bundled reference checker (modules 00–08)

This directory vendors the checker from
[`Vince-42/42---python-modules-tester`](https://github.com/Vince-42/42---python-modules-tester),
commit `cd1166f052979c2899eaed1aa4e1862d7cc17926`. The upstream MIT license is
included in [`LICENSE`](LICENSE).

The repository's `run_all_test.sh` uses this copy by default, so no separate
checker download or `PISCINE_PYTHON_TESTER` setting is needed. Set
`PISCINE_PYTHON_TESTER` to a checker file or its containing directory to use an
override instead.

Run an individual module directly from the repository root:

```bash
python3 piscine_python/reference_checker/checker.py \
  --student-dir piscine_python/module00 \
  --module 0 \
  --trace-dir /tmp/piscine-python-traces/module00
```

The vendored copy has small integration fixes: it returns a non-zero exit
status when any exercise fails or when no exercises are run, and accepts the
`--module 0 --ex ...` form. Flake8/mypy findings remain advisory, as described
upstream, so optional lint tools do not change the exercise pass/fail result.
This exit-status handling lets the repository runner report actual failures
instead of mistaking printed failures for a successful process exit.
