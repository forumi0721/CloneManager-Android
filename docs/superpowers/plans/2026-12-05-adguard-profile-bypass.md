# Optional AdGuard profile bypass

Goal: expose an optional, independent KernelSU/Magisk module only when AdGuard is installed. Do not modify existing user-limit RRO or pre-existing firewall rules.

1. Package a distinct boot service and uninstall script. Use an identifiable OUTPUT rule for UID >=100000, only ahead of an active AdGuard jump; clean up on disable, removal, and AdGuard uninstall. Wait for Android package manager at boot. Ignore IPv6 and other firewall tables.
2. Test the service against a fake iptables and package manager: insertion, idempotence, placement, no-AdGuard cleanup, absence of jump, disabled marker, uninstall, preservation of unrelated rules, and installation archive contents. Verify with shell syntax checks.
3. Add independent module install, status and removal commands via the existing validated cache workspace and supported root manager. Do not automatically install or delete modules.
4. Detect AdGuard for the current owner and present an optional card under limits only when installed. Explain all secondary users, all subsequent IPv4 NAT OUTPUT rules, reboot and temporary protections, and show pending/installed/rule status.
5. Run private/public build, lint and unit tests; only modify/test an actual device if the device is explicitly the intended target. Record device-specific gaps.
