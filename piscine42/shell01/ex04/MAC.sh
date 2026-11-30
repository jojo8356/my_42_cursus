#!/bin/sh
# Affiche les adresses MAC de la machine, une par ligne.
MAC_PATTERN='([0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}'

if command -v ifconfig >/dev/null 2>&1; then
	ifconfig 2>/dev/null | grep -o -E "$MAC_PATTERN"
else
	# net-tools n'est pas toujours installé (et ne peut pas toujours l'être).
	# Sous Linux, les adresses sont également exposées par sysfs.
	for address_file in /sys/class/net/*/address; do
		[ -r "$address_file" ] || continue
		interface=${address_file%/address}
		[ "${interface##*/}" = "lo" ] && continue
		mac=
		IFS= read -r mac < "$address_file" || :
		[ -n "$mac" ] || continue
		printf '%s\n' "$mac" | grep -o -E "^$MAC_PATTERN$"
	done
fi
