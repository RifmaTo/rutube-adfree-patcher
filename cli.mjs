import { spawnSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, renameSync, rmSync } from 'node:fs';
import { delimiter, dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = dirname(fileURLToPath(import.meta.url));
const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
const tools = process.env.ANDROID_BUILD_TOOLS;
const morphe = process.env.MORPHE_JAR ?? join(root, 'tools', 'morphe.jar');
const bundle = process.env.MORPHE_BUNDLE ?? join(root, 'build', 'libs', 'rutube-adfree-0.1.0.mpp');
const targets = JSON.parse(readFileSync(join(root, 'targets.json'), 'utf8'));

function run(command, args) {
    const result = spawnSync(command, args, { encoding: 'utf8', maxBuffer: 8 * 1024 * 1024 });
    if (result.error) throw result.error;
    if (result.status !== 0) throw new Error([command, result.stderr, result.stdout].filter(Boolean).join('\n'));
    return result.stdout;
}

function sdk(name) {
    if (!tools) throw new Error('Set ANDROID_BUILD_TOOLS to the Android SDK build-tools directory.');
    return join(tools, name + (process.platform === 'win32' ? '.exe' : ''));
}

function apksigner(...args) {
    return run(java, ['-jar', join(tools, 'lib', 'apksigner.jar'), ...args]);
}

export function parseBadging(text) {
    const row = text.split(/\r?\n/).find(line => line.startsWith('package:'));
    const attributes = Object.fromEntries([...String(row).matchAll(/(\w+)='([^']*)'/g)]
        .map(([, key, value]) => [key, value]));
    if (!attributes.name || !attributes.versionName || !attributes.versionCode) {
        throw new Error('APK manifest lacks package, versionName or versionCode.');
    }
    const abiLine = text.split(/\r?\n/).find(line => line.startsWith('native-code:')) ?? '';
    return {
        package: attributes.name, version: attributes.versionName, code: attributes.versionCode,
        split: attributes.split ?? null,
        abis: [...abiLine.matchAll(/'([^']+)'/g)].map(([, abi]) => abi),
        permissions: [...text.matchAll(/^uses-permission: name='([^']+)'/gm)].map(([, permission]) => permission),
    };
}

function inspect(apk) {
    const metadata = parseBadging(run(sdk('aapt2'), ['dump', 'badging', apk]));
    const verification = apksigner('verify', '--print-certs', apk);
    return {
        ...metadata,
        sha256: createHash('sha256').update(readFileSync(apk)).digest('hex'),
        certificates: [...verification.matchAll(/^Signer #\d+ certificate SHA-256 digest: ([a-f\d]{64})/gim)]
            .map(([, certificate]) => certificate.toLowerCase()),
    };
}

export function compatible(info) {
    return !info.split && info.certificates.length === 1 && targets.some(target =>
        target.package === info.package && target.version === info.version &&
        target.code === info.code && target.sha256 === info.sha256 &&
        target.certificate === info.certificates[0]);
}

function sign(input, output) {
    const keystore = process.env.RUTUBE_KEYSTORE;
    if (!keystore || !process.env.RUTUBE_STORE_PASS) {
        throw new Error('Set RUTUBE_KEYSTORE and RUTUBE_STORE_PASS before signing.');
    }
    const aligned = output + '.aligned.apk';
    try {
        run(sdk('zipalign'), ['-P', '16', '-f', '4', input, aligned]);
        apksigner('sign', '--ks', keystore, '--ks-key-alias', process.env.RUTUBE_KEY_ALIAS ?? 'rutube',
            '--ks-pass', 'env:RUTUBE_STORE_PASS',
            '--key-pass', 'env:RUTUBE_KEY_PASS', '--v4-signing-enabled', 'false', '--out', output, aligned);
        apksigner('verify', '--verbose', '--print-certs', output);
        run(sdk('zipalign'), ['-c', '-P', '16', '4', output]);
    } finally {
        rmSync(aligned, { force: true });
    }
}

function main([command, first, second, ...flags]) {
    if (!first || !['inspect', 'check', 'compare', 'patch', 'sign'].includes(command)) {
        throw new Error('Usage: node cli.mjs inspect|check APK; compare OLD.apk NEW.apk; patch INPUT.apk OUTPUT.apk [--ad-id]; sign INPUT.apk OUTPUT.apk');
    }
    const input = resolve(first);
    if (command === 'inspect' || command === 'check') {
        const info = inspect(input);
        console.log(JSON.stringify({ ...info, compatible: compatible(info) }, null, 2));
        if (command === 'check' && !compatible(info)) process.exitCode = 2;
        return;
    }
    if (!second) throw new Error('A second file is required.');
    const output = resolve(second);
    if (command === 'compare') {
        const probe = apk => {
            const result = spawnSync(java, ['-cp', [bundle, morphe].join(delimiter),
                'app.rutube.adfree.ProbeKt', apk], { encoding: 'utf8' });
            if (result.error) throw result.error;
            return { status: result.status, details: result.stdout.trim(), error: result.stderr.trim() };
        };
        console.log(JSON.stringify({
            baseline: { ...inspect(input), fingerprint: probe(input) },
            candidate: { ...inspect(output), fingerprint: probe(output) },
        }, null, 2));
        return;
    }
    if (flags.some(flag => command !== 'patch' || flag !== '--ad-id')) throw new Error('Unknown option.');
    if (existsSync(output)) throw new Error('Output already exists.');
    process.env.RUTUBE_KEY_PASS ??= process.env.RUTUBE_STORE_PASS;
    mkdirSync(dirname(output), { recursive: true });
    const staging = join(dirname(output), `.${randomUUID()}`);
    const unsigned = staging + '.unsigned.apk';
    const signed = staging + '.signed.apk';
    try {
        if (command === 'patch') {
            const info = inspect(input);
            if (!compatible(info)) {
                throw new Error(`Unsupported verified input: ${info.package} ${info.version} (${info.code}), SHA-256 ${info.sha256}.`);
            }
            const patches = ['Disable client video ad scheduling', 'Disable banner ad surfaces'];
            if (flags.includes('--ad-id')) patches.push('Remove advertising ID permissions');
            console.log(run(java, ['-jar', morphe, 'patch', '-p', bundle,
                ...patches.flatMap(name => ['-e', name]), '--exclusive', '--validate',
                '--unsigned', '--save-original', 'OFF', '-o', unsigned, input]));
        }
        sign(command === 'patch' ? unsigned : input, signed);
        renameSync(signed, output);
        console.log(output);
    } finally {
        rmSync(unsigned, { force: true });
        rmSync(signed, { force: true });
    }
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
    try { main(process.argv.slice(2)); }
    catch (error) {
        console.error(error.message);
        process.exitCode = 1;
    }
}

