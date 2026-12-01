#!/bin/bash
# Exercice 01 : Pip
# Dossier : ex01/ - Fichiers : my_script.sh, my_program.py
# Installe une version reproductible de path.py dans local_lib puis
# execute my_program.py. Le commit GitHub courant a un pyproject.toml
# incompatible avec les versions recentes de setuptools.

echo "pip version:"
pip --version

# Si la librairie a deja ete installee, l'installation doit l'ecraser.
rm -rf local_lib

pip install --no-build-isolation --target local_lib "path==17.1.1" > install.log 2>&1

if [ -d local_lib ]; then
    python3 my_program.py
else
    echo "path.py installation failed, see install.log"
    exit 1
fi
