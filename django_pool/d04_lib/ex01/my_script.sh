#!/bin/bash
# Exercice 01 : Pip
# Dossier : ex01/ - Fichiers : my_script.sh, my_program.py
# Installe une version reproductible de path.py dans local_lib puis
# execute my_program.py. Le commit GitHub courant a un pyproject.toml
# incompatible avec les versions recentes de setuptools.

echo "pip version:"
python3 -m pip --version

# Si la librairie a deja ete installee, l'installation doit l'ecraser.
rm -rf local_lib

if ! python3 -m pip install --disable-pip-version-check --target local_lib \
    "path==17.1.1" > install.log 2>&1; then
    echo "path.py installation failed, see install.log"
    cat install.log
    exit 1
fi
python3 my_program.py
