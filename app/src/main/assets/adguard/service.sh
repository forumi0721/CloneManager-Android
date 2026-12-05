#!/system/bin/sh
MODDIR=${0%/*}
TAG=clonemanager-adguard-bypass
IPTABLES=/system/bin/iptables

cleanup() {
  while "$IPTABLES" -w -t nat -D OUTPUT -m owner ! --uid-owner 0-99999 -m comment --comment "$TAG" -j RETURN 2>/dev/null; do :; done
}

case "$1" in --cleanup) cleanup; exit 0 ;; esac

reconcile() {
  if [ -e "$MODDIR/disable" ] || [ -e "$MODDIR/remove" ] || [ ! -f "$MODDIR/module.prop" ]; then
    cleanup
    return 2
  fi
  packages=$(pm list packages --user 0 com.adguard.android 2>/dev/null) || return 1
  if ! printf '%s\n' "$packages" | grep -Fxq 'package:com.adguard.android'; then
    cleanup
    return 2
  fi
  rules=$("$IPTABLES" -w -t nat -S OUTPUT 2>/dev/null) || return 1
  if ! printf '%s\n' "$rules" | grep -qE '^-A OUTPUT( .*)? -j ADGUARD_OUTPUT( |$)'; then
    cleanup
    return 0
  fi
  first=$(printf '%s\n' "$rules" | grep '^-A OUTPUT ' | head -n 1)
  case "$first" in
    *"! --uid-owner 0-99999"*"$TAG"*"-j RETURN"*) ;;
    *)
      cleanup
      "$IPTABLES" -w -t nat -I OUTPUT 1 -m owner ! --uid-owner 0-99999 -m comment --comment "$TAG" -j RETURN || return 1
      ;;
  esac
  if [ -e "$MODDIR/disable" ] || [ -e "$MODDIR/remove" ] || [ ! -f "$MODDIR/module.prop" ]; then
    cleanup
    return 2
  fi
  return 0
}

if [ "$1" = "--once" ]; then
  reconcile
  exit $?
fi

trap 'cleanup; exit 0' TERM INT
while [ "$(getprop sys.boot_completed)" != 1 ]; do
  if [ -e "$MODDIR/disable" ] || [ -e "$MODDIR/remove" ] || [ ! -f "$MODDIR/module.prop" ]; then cleanup; exit 0; fi
  sleep 5
done
while :; do
  reconcile
  result=$?
  [ "$result" -eq 2 ] && exit 0
  sleep 5
done
