#!/bin/sh
# Prints the UDID of the simulator the iOS tests run on, booted.
#
# A simulator of this repository's own, `glass-tint-test`, on the newest iOS runtime installed: the
# real-setting test writes UIKit's tint and restores it, and should do that to nobody else's device.
# Created on first use; GLASSTINT_SIMULATOR=<name or UDID> picks another.
set -eu
name="${GLASSTINT_SIMULATOR:-glass-tint-test}"

udid=$(xcrun simctl list devices available -j | python3 -c '
import json, sys
name = sys.argv[1]
for runtime, devices in json.load(sys.stdin)["devices"].items():
    for d in devices:
        if name in (d["name"], d["udid"]):
            print(d["udid"]); sys.exit()
' "$name")

if [ -z "$udid" ]; then
  runtime=$(xcrun simctl list runtimes available -j | python3 -c '
import json, sys
ios = [r for r in json.load(sys.stdin)["runtimes"] if r["platform"] == "iOS"]
ios.sort(key=lambda r: [int(x) for x in r["version"].split(".")])
print(ios[-1]["identifier"] if ios else "")
')
  [ -n "$runtime" ] || { echo "no iOS simulator runtime installed" >&2; exit 1; }
  devicetype=$(xcrun simctl list runtimes available -j | python3 -c '
import json, sys
rt = next(r for r in json.load(sys.stdin)["runtimes"] if r["identifier"] == sys.argv[1])
phones = [d["identifier"] for d in rt.get("supportedDeviceTypes", []) if d.get("productFamily") == "iPhone"]
print(phones[-1] if phones else "")
' "$runtime")
  [ -n "$devicetype" ] || { echo "no iPhone device type for $runtime" >&2; exit 1; }
  udid=$(xcrun simctl create "$name" "$devicetype" "$runtime")
fi

# Which runtime the tests ran on, in the build log: the real-setting test can only check anything on
# iOS 27 or later, and passes without checking on an older one.
xcrun simctl list devices -j | python3 -c '
import json, sys
for runtime, devices in json.load(sys.stdin)["devices"].items():
    for d in devices:
        if d["udid"] == sys.argv[1]:
            print("test simulator:", d["name"], d["udid"], runtime.rsplit(".", 1)[-1], file=sys.stderr)
' "$udid"

xcrun simctl bootstatus "$udid" -b >&2
echo "$udid"
