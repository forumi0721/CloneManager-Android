# Optional per-profile launcher badges

Goal: retain all root features without Xposed, while allowing ZUI launcher clone badges to be colored per profile when an optional LSPosed module is enabled.

1. Store palette choices bound to profile ID and serial, test stale/reused identities and defaults.
2. Expose read-only color lookup to the verified ZUI launcher UID; return no setting on invalid identity. Keep changes in app storage and invalidate on profile changes.
3. Add an optional libxposed entrypoint scoped only to com.zui.launcher. Hook the ZUI ItemInfoWithIcon icon creation point, preserve original behavior for all other profiles and on error, apply the configured clone badge color only.
4. Add profile color controls and module activation / launcher refresh guidance. Retain normal operation when inactive.
5. Run debug and public builds, lint and unit tests; test on connected device only if LSPosed activation is available. Document device and launcher-version limitations.
