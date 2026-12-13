import { createHash, randomUUID } from 'node:crypto';
import { mkdir, readFile, writeFile, link, unlink } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const [target] = JSON.parse(await readFile(resolve(root, 'targets.json'), 'utf8'));
const output = resolve(process.argv[2] ?? resolve(root, 'inputs', 'rustore-1.apk'));
const headers = { ruStoreVerCode: '247' };

async function get(url, options) {
    const response = await fetch(url, { signal: AbortSignal.timeout(90_000), ...options });
    if (!response.ok) throw new Error(`RuStore HTTP ${response.status}`);
    return response;
}

const metadata = await (await get(
    `https://backapi.rustore.ru/applicationData/overallInfo/${target.package}`, { headers },
)).json();
const app = metadata.body;
if (metadata.code !== 'OK' || app?.versionName !== target.version ||
    String(app.versionCode) !== target.code || app.signature !== target.certificate) {
    throw new Error('RuStore catalog does not match the recorded version and signing certificate.');
}
const download = await (await get('https://backapi.rustore.ru/applicationData/v2/download-link', {
    method: 'POST',
    headers: { ...headers, 'Content-Type': 'application/json; charset=utf-8' },
    body: JSON.stringify({
        appId: app.appId, firstInstall: true, screenDensity: 440, sdkVersion: 37,
        withoutSplits: false, supportedAbis: ['arm64-v8a', 'armeabi-v7a'],
    }),
})).json();
const links = download.body?.downloadUrls;
if (download.code !== 'OK' || String(download.body?.versionCode) !== target.code || links?.length !== 1) {
    throw new Error('Expected exactly one RuStore APK for the recorded version.');
}
const url = new URL(links[0].url);
if (url.protocol !== 'https:' || url.hostname !== 'static.rustore.ru') {
    throw new Error('Unexpected RuStore APK origin.');
}
const payload = Buffer.from(await (await get(url, { redirect: 'error' })).arrayBuffer());
const hash = createHash('sha256').update(payload).digest('hex');
if (payload.length !== links[0].size || hash !== target.sha256) {
    throw new Error('RuStore APK does not match the recorded length and SHA-256.');
}
await mkdir(dirname(output), { recursive: true });
const staging = `${output}.${randomUUID()}.tmp`;
await writeFile(staging, payload, { flag: 'wx' });
try {
    await link(staging, output);
} finally {
    await unlink(staging);
}
console.log(output);
