#!/bin/sh
# Affiche les adresses MAC de la machine, une par ligne.
MAC_PATTERN='([0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}'

if command -v ip >/dev/null 2>&1; then
	# iproute2 is the modern replacement for net-tools/ifconfig.
	ip -o link show 2>/dev/null | awk '
		{
			for (i = 1; i < NF; i++)
				if ($i == "link/ether")
					print $(i + 1)
		}'
elif command -v ifconfig >/dev/null 2>&1; then
	# Compatibility path for older systems that only provide net-tools.
	ifconfig 2>/dev/null | grep -o -E "$MAC_PATTERN"
else
	# Last resort on Linux: sysfs exposes interface addresses without packages.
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
