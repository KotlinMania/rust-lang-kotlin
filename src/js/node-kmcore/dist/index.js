const platformMap = { darwin: 'macos', linux: 'linux', win32: 'windows' };
const archMap = { arm64: 'aarch64', x64: 'x86_64' };
const hostSlug =
    platformMap[process.platform] && archMap[process.arch]
        ? `${platformMap[process.platform]}-${archMap[process.arch]}`
        : null;

const preferDebug =
    process.env.KOTLINMANIA_FFI_DEBUG === '1' ||
    String(process.env.KOTLINMANIA_FFI_DEBUG || '').toLowerCase() === 'true';

const candidates = [];
if (hostSlug) {
    if (preferDebug) {
        candidates.push(`./prebuilds/${hostSlug}/debug/kmcore_native.node`);
        candidates.push(`./prebuilds/${hostSlug}/kmcore_native.node`);
    } else {
        candidates.push(`./prebuilds/${hostSlug}/kmcore_native.node`);
        candidates.push(`./prebuilds/${hostSlug}/debug/kmcore_native.node`);
    }
}
if (preferDebug) {
    candidates.push('./build/Debug/kmcore_native.node');
    candidates.push('./build/Release/kmcore_native.node');
} else {
    candidates.push('./build/Release/kmcore_native.node');
    candidates.push('./build/Debug/kmcore_native.node');
}

let loaded = null;
let lastErr = null;
for (const candidate of candidates) {
    try {
        loaded = require(candidate);
        break;
    } catch (err) {
        lastErr = err;
    }
}
if (!loaded) {
    throw new Error('Could not load kmcore_native addon: ' + (lastErr ? lastErr.message : 'not found'));
}
module.exports = loaded;
