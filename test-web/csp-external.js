// External same-origin script allowed by script-src 'self'.
// It proves whether the page can run scripts while the guard is absent.
window.__cspExternal = 1;
window.__cspExternalGuard = !!window.__sbGuard;
document.title = 'csp-ext-' + window.__cspExternal + '-guard-' + window.__cspExternalGuard;
