#!/bin/sh
set -eu

play_services_version() {
  adb shell pm list packages --show-versioncode com.google.android.gms | grep '^package:com.google.android.gms ' | tr -d '\r'
}

version_at_boot=$(play_services_version)
deadline=$(($(date +%s) + 600))
while [ "$(play_services_version)" = "$version_at_boot" ]; do
  if [ "$(date +%s)" -ge "$deadline" ]; then
    echo "::warning::The Play Store did not update Google Play services within 10 minutes, so an update may still kill the app during the tests."
    exit 0
  fi
  sleep 10
done
echo "The Play Store updated Google Play services: $version_at_boot -> $(play_services_version)"
sleep 30
